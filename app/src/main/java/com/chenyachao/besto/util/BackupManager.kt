package com.chenyachao.besto.util

import android.content.Context
import androidx.room.withTransaction
import com.chenyachao.besto.data.BestoDao
import com.chenyachao.besto.data.BestoDatabase
import com.chenyachao.besto.data.CATEGORY_OTHER
import com.chenyachao.besto.data.CategoryStore
import com.chenyachao.besto.data.CookStep
import com.chenyachao.besto.data.Dish
import com.chenyachao.besto.data.DishCategory
import com.chenyachao.besto.data.DishPhoto
import com.chenyachao.besto.data.GROUP_MAIN
import com.chenyachao.besto.data.Ingredient
import com.chenyachao.besto.data.StepIngredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 备份文件（.bestobak，本质是 zip）：
 *   manifest.json  应用标识、格式版本、导出时间、设置（分类清单 + 排序方式）
 *   data.json      五张表全量数据
 *   photos 目录下是成品照原文件
 *
 * 分类清单只存在 SharedPreferences 里，不跟着数据库走，所以单独塞进 manifest 的 config 里；
 * 老备份没有 config 字段，导入时保持当前设置不动。
 */
object BackupManager {

    const val EXT = "bestobak"
    const val MIME = "application/zip"

    private const val APP_TAG = "besto"
    private const val FORMAT_VERSION = 1
    private const val PHOTO_DIR = "dish_photos"

    /** 备份里带的应用设置 */
    data class Config(
        /** 分类清单（顺序即首页筛选条顺序），空表示备份里没带 */
        val categories: List<DishCategory> = emptyList(),
        /** 排序方式 key，null 表示备份里没带 */
        val sortMode: String? = null
    ) {
        val isEmpty: Boolean get() = categories.isEmpty() && sortMode == null
    }

    data class Summary(
        val dishes: Int = 0,
        val steps: Int = 0,
        val photos: Int = 0,
        val exportedAt: Long = 0L,
        val config: Config = Config()
    )

    /* ---------------- 导出 ---------------- */

    suspend fun export(
        context: Context,
        dao: BestoDao,
        config: Config,
        target: OutputStream
    ): Summary = withContext(Dispatchers.IO) {
        val dishes = dao.allDishes()
        val ingredients = dao.allIngredients()
        val steps = dao.allSteps()
        val links = dao.allStepLinks()
        val photos = dao.allPhotos()
        val now = System.currentTimeMillis()

        val manifest = JSONObject().apply {
            put("app", APP_TAG)
            put("formatVersion", FORMAT_VERSION)
            put("exportedAt", now)
            put("counts", JSONObject().apply {
                put("dishes", dishes.size)
                put("steps", steps.size)
                put("photos", photos.size)
                put("categories", config.categories.size)
            })
            put("config", config.toJson())
        }

        val data = JSONObject().apply {
            put("dishes", JSONArray().apply {
                dishes.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("category", d.category)
                        put("description", d.description)
                        put("note", d.note)
                        put("baseServings", d.baseServings)
                        put("favorite", d.favorite)
                        put("totalSeconds", d.totalSeconds)
                        put("ingredientCount", d.ingredientCount)
                        put("coverPath", d.coverPath ?: JSONObject.NULL)
                        put("searchText", d.searchText)
                        put("createdAt", d.createdAt)
                        put("updatedAt", d.updatedAt)
                    })
                }
            })
            put("ingredients", JSONArray().apply {
                ingredients.forEach { i ->
                    put(JSONObject().apply {
                        put("id", i.id)
                        put("dishId", i.dishId)
                        put("groupName", i.groupName)
                        put("name", i.name)
                        put("quantityText", i.quantityText)
                        put("note", i.note)
                        put("sortIndex", i.sortIndex)
                    })
                }
            })
            put("steps", JSONArray().apply {
                steps.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("dishId", s.dishId)
                        put("stepNo", s.stepNo)
                        put("instruction", s.instruction)
                        put("durationSec", s.durationSec ?: JSONObject.NULL)
                        put("note", s.note)
                        put("stepPhotoPath", s.stepPhotoPath ?: JSONObject.NULL)
                    })
                }
            })
            put("stepIngredients", JSONArray().apply {
                links.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("stepId", l.stepId)
                        put("ingredientId", l.ingredientId)
                        put("quantityText", l.quantityText)
                    })
                }
            })
            put("photos", JSONArray().apply {
                photos.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("dishId", p.dishId)
                        put("path", p.path)
                        put("isCover", p.isCover)
                        put("sortIndex", p.sortIndex)
                        put("createdAt", p.createdAt)
                    })
                }
            })
        }

        var photoCount = 0
        ZipOutputStream(BufferedOutputStream(target)).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(data.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // 成品照原图 + 步骤示意图，两类都在 filesDir 下，按文件名打进 zip
            val photoPaths = (photos.map { it.path } + steps.mapNotNull { it.stepPhotoPath })
                .filter { it.isNotBlank() }
                .distinct()
            photoPaths.forEach { rel ->
                val file = File(context.filesDir, rel)
                if (!file.isFile) return@forEach
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                photoCount++
            }
        }

        Summary(dishes.size, steps.size, photoCount, now, config)
    }

    /* ---------------- 导入（会覆盖当前全部数据） ---------------- */

    suspend fun import(
        context: Context,
        db: BestoDatabase,
        dao: BestoDao,
        source: InputStream
    ): Summary = withContext(Dispatchers.IO) {
        var manifest: JSONObject? = null
        var data: JSONObject? = null
        var photoCount = 0
        val photoDir = File(context.filesDir, PHOTO_DIR).apply { mkdirs() }

        ZipInputStream(BufferedInputStream(source)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "manifest.json" ->
                        manifest = JSONObject(zip.readBytes().toString(Charsets.UTF_8))

                    entry.name == "data.json" ->
                        data = JSONObject(zip.readBytes().toString(Charsets.UTF_8))

                    entry.name.startsWith("photos/") && !entry.isDirectory -> {
                        // 只取文件名，防止 zip 内的路径穿越
                        val fileName = entry.name.substringAfterLast('/')
                        if (fileName.isNotBlank()) {
                            File(photoDir, fileName).outputStream().use { out -> zip.copyTo(out) }
                            photoCount++
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val mf = manifest ?: throw IllegalArgumentException("不是有效的备份文件")
        if (mf.optString("app") != APP_TAG) throw IllegalArgumentException("这不是「小趴菜」的备份文件")
        if (mf.optInt("formatVersion", 0) > FORMAT_VERSION) {
            throw IllegalArgumentException("备份来自更新版本的应用，请先升级再导入")
        }
        val root = data ?: throw IllegalArgumentException("备份文件内容缺失")

        val dishes = root.array("dishes").map { o ->
            Dish(
                id = o.getLong("id"),
                name = o.optString("name"),
                category = o.optString("category", CATEGORY_OTHER),
                description = o.optString("description"),
                note = o.optString("note"),
                baseServings = o.optInt("baseServings", 2),
                favorite = o.optBoolean("favorite"),
                totalSeconds = o.optInt("totalSeconds"),
                ingredientCount = o.optInt("ingredientCount"),
                coverPath = o.stringOrNull("coverPath"),
                searchText = o.optString("searchText"),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt")
            )
        }
        val ingredients = root.array("ingredients").map { o ->
            Ingredient(
                id = o.getLong("id"),
                dishId = o.getLong("dishId"),
                groupName = o.optString("groupName", GROUP_MAIN),
                name = o.optString("name"),
                quantityText = o.optString("quantityText"),
                note = o.optString("note"),
                sortIndex = o.optInt("sortIndex")
            )
        }
        val steps = root.array("steps").map { o ->
            CookStep(
                id = o.getLong("id"),
                dishId = o.getLong("dishId"),
                stepNo = o.optInt("stepNo", 1),
                instruction = o.optString("instruction"),
                durationSec = o.longOrNull("durationSec")?.toInt(),
                note = o.optString("note"),
                stepPhotoPath = o.stringOrNull("stepPhotoPath")
            )
        }
        val links = root.array("stepIngredients").map { o ->
            StepIngredient(
                id = o.getLong("id"),
                stepId = o.getLong("stepId"),
                ingredientId = o.getLong("ingredientId"),
                quantityText = o.optString("quantityText")
            )
        }
        val photos = root.array("photos").map { o ->
            DishPhoto(
                id = o.getLong("id"),
                dishId = o.getLong("dishId"),
                path = o.optString("path"),
                isCover = o.optBoolean("isCover"),
                sortIndex = o.optInt("sortIndex"),
                createdAt = o.optLong("createdAt")
            )
        }

        db.withTransaction {
            dao.wipeStepLinks()
            dao.wipeSteps()
            dao.wipeIngredients()
            dao.wipePhotos()
            dao.wipeDishes()

            dishes.forEach { dao.insertDish(it) }
            if (ingredients.isNotEmpty()) dao.insertIngredients(ingredients)
            if (steps.isNotEmpty()) dao.insertSteps(steps)
            if (links.isNotEmpty()) dao.insertStepLinks(links)
            if (photos.isNotEmpty()) dao.insertPhotos(photos)
        }

        // 清掉本次没被引用的旧照片（成品照 + 步骤图）
        val keep = (photos.map { it.path } + steps.mapNotNull { it.stepPhotoPath })
            .map { it.substringAfterLast('/') }
            .toSet()
        photoDir.listFiles()?.forEach { f -> if (f.name !in keep) f.delete() }

        Summary(dishes.size, steps.size, photoCount, mf.optLong("exportedAt"), parseConfig(mf))
    }

    /** manifest 里的设置；老备份没有这一步就返回空 Config，导入时不动当前设置 */
    private fun parseConfig(manifest: JSONObject): Config {
        val config = manifest.optJSONObject("config") ?: return Config()
        val categories = config.optJSONArray("categories")
            ?.let { CategoryStore.parseArray(it) }
            .orEmpty()
        val sortMode = config.optString("sortMode").trim().ifBlank { null }
        return Config(categories = categories, sortMode = sortMode)
    }

    private fun Config.toJson(): JSONObject = JSONObject().apply {
        put("categories", CategoryStore.toJson(categories))
        if (sortMode != null) put("sortMode", sortMode)
    }

    /* ---------------- JSON 小工具 ---------------- */

    private fun JSONObject.array(key: String): List<JSONObject> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private fun JSONObject.stringOrNull(key: String): String? {
        if (isNull(key)) return null
        return optString(key).ifBlank { null }
    }

    private fun JSONObject.longOrNull(key: String): Long? {
        if (isNull(key)) return null
        return optLong(key)
    }
}
