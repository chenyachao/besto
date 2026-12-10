package com.chenyachao.besto.data

import androidx.room.withTransaction
import com.chenyachao.besto.util.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class BestoRepository(
    private val db: BestoDatabase,
    private val dao: BestoDao
) {

    fun observeDishes(): Flow<List<Dish>> = dao.observeDishes()

    fun observeDish(id: Long): Flow<Dish?> = dao.observeDish(id)

    suspend fun loadDetail(id: Long): DishDetail? = withContext(Dispatchers.IO) {
        val dish = dao.dish(id) ?: return@withContext null
        DishDetail(
            dish = dish,
            ingredients = dao.ingredients(id),
            steps = dao.steps(id),
            links = dao.stepLinks(id),
            photos = dao.photos(id)
        )
    }

    suspend fun dishCount(): Int = withContext(Dispatchers.IO) { dao.dishCount() }

    suspend fun photoCount(): Int = withContext(Dispatchers.IO) { dao.photoCount() }

    /**
     * 保存整道菜：更新基本信息 → 清空旧食材/步骤/投放/照片 → 按顺序重写 → 重算搜索语料。
     * 整个流程在一个事务里，中途失败不会留下半条菜谱。
     */
    suspend fun saveDraft(draft: DishDraft): Long = withContext(Dispatchers.IO) {
        val name = draft.name.trim()
        val clean = draft.copy(name = name)
        val now = System.currentTimeMillis()

        db.withTransaction {
            val dishId: Long = if (draft.id == 0L) {
                dao.insertDish(
                    Dish(
                        name = name,
                        category = draft.category,
                        description = draft.description.trim(),
                        note = draft.note.trim(),
                        baseServings = draft.baseServings,
                        favorite = draft.favorite,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                val existing = dao.dish(draft.id)
                    ?: throw IllegalStateException("菜谱已被删除，无法保存")
                dao.updateDish(
                    existing.copy(
                        name = name,
                        category = draft.category,
                        description = draft.description.trim(),
                        note = draft.note.trim(),
                        baseServings = draft.baseServings,
                        favorite = draft.favorite,
                        updatedAt = now
                    )
                )
                draft.id
            }

            // 先删关系，再删步骤，最后删食材，避免外键悬挂
            dao.clearStepLinks(dishId)
            dao.clearSteps(dishId)
            dao.clearIngredients(dishId)
            dao.clearPhotos(dishId)

            // 食材
            val validIngredients = draft.ingredients.filter { it.name.isNotBlank() }
            val ingredientIds = if (validIngredients.isEmpty()) {
                emptyList()
            } else {
                dao.insertIngredients(
                    validIngredients.mapIndexed { index, item ->
                        Ingredient(
                            dishId = dishId,
                            groupName = item.groupName,
                            name = item.name.trim(),
                            quantityText = item.quantity.trim(),
                            note = item.note.trim(),
                            sortIndex = index
                        )
                    }
                )
            }
            val keyToIngredientId = validIngredients
                .mapIndexed { index, item -> item.key to ingredientIds[index] }
                .toMap()

            // 步骤
            val validSteps = draft.steps.filter { it.instruction.isNotBlank() }
            val stepIds = if (validSteps.isEmpty()) {
                emptyList()
            } else {
                dao.insertSteps(
                    validSteps.mapIndexed { index, step ->
                        CookStep(
                            dishId = dishId,
                            stepNo = index + 1,
                            instruction = step.instruction.trim(),
                            durationSec = step.durationSec?.takeIf { it > 0 },
                            note = step.note.trim(),
                            stepPhotoPath = step.photoPath?.takeIf { it.isNotBlank() }
                        )
                    }
                )
            }

            // 每步投放的食材
            val links = buildList {
                validSteps.forEachIndexed { index, step ->
                    step.ingredientKeys.distinct().forEach { key ->
                        val ingredientId = keyToIngredientId[key] ?: return@forEach
                        add(
                            StepIngredient(
                                stepId = stepIds[index],
                                ingredientId = ingredientId,
                                quantityText = step.stepQuantities[key].orEmpty().trim()
                            )
                        )
                    }
                }
            }
            if (links.isNotEmpty()) dao.insertStepLinks(links)

            // 成品照，封面唯一
            val photos = draft.photos.filter { it.path.isNotBlank() }.distinctBy { it.path }
            val coverIndex = photos.indexOfFirst { it.isCover }.let { if (it < 0) 0 else it }
            if (photos.isNotEmpty()) {
                dao.insertPhotos(
                    photos.mapIndexed { index, photo ->
                        DishPhoto(
                            dishId = dishId,
                            path = photo.path,
                            isCover = index == coverIndex,
                            sortIndex = index,
                            createdAt = now
                        )
                    }
                )
            }

            dao.updateMeta(
                id = dishId,
                path = photos.getOrNull(coverIndex)?.path,
                searchText = TextNormalizer.searchTextOf(clean),
                totalSeconds = validSteps.sumOf { it.durationSec ?: 0 },
                ingredientCount = validIngredients.size,
                now = now
            )

            dishId
        }
    }

    /**
     * 分类改名：把这个分类下的菜谱都改成新名字，并替换搜索语料里的旧分类词，
     * 保证改名后搜新名字能搜到。返回受影响的菜谱数量。
     */
    suspend fun renameCategory(oldName: String, newName: String): Int = withContext(Dispatchers.IO) {
        val oldToken = TextNormalizer.normalize(oldName)
        val newToken = TextNormalizer.normalize(newName)
        db.withTransaction {
            val affected = dao.dishesInCategory(oldName)
            affected.forEach { dish ->
                val text = dish.searchText
                    .split(' ')
                    .joinToString(" ") { if (it == oldToken) newToken else it }
                dao.renameCategoryOf(dish.id, newName, text)
            }
            affected.size
        }
    }

    /** 删除整道菜，返回被删掉的照片相对路径（成品照 + 步骤图），交给调用方在事务提交后清理文件 */
    suspend fun deleteDish(id: Long): List<String> = withContext(Dispatchers.IO) {
        val photoPaths = dao.photos(id).map { it.path } + dao.steps(id).mapNotNull { it.stepPhotoPath }
        db.withTransaction {
            dao.clearStepLinks(id)
            dao.clearSteps(id)
            dao.clearIngredients(id)
            dao.clearPhotos(id)
            dao.deleteDishRow(id)
        }
        photoPaths
    }

    /** 首次安装的两道示例菜，方便上来就有东西可看 */
    suspend fun seedSamplesIfEmpty(): Boolean = withContext(Dispatchers.IO) {
        if (dao.dishCount() > 0) return@withContext false

        // ---- 番茄炒蛋 ----
        val tomato = IngredientDraft(groupName = GROUP_MAIN, name = "番茄", quantity = "2 个", note = "切滚刀块")
        val egg = IngredientDraft(groupName = GROUP_MAIN, name = "鸡蛋", quantity = "3 个", note = "打散，加一小撮盐")
        val scallion = IngredientDraft(groupName = GROUP_SIDE, name = "小葱", quantity = "1 根", note = "切葱花")
        val salt = IngredientDraft(groupName = GROUP_SEASONING, name = "盐", quantity = "适量")
        val sugar = IngredientDraft(groupName = GROUP_SEASONING, name = "白糖", quantity = "1 小勺")
        val oil = IngredientDraft(groupName = GROUP_SEASONING, name = "食用油", quantity = "2 勺")

        saveDraft(
            DishDraft(
                name = "番茄炒蛋",
                category = CATEGORY_MEAT,
                description = "十分钟搞定的下饭王",
                baseServings = 2,
                ingredients = listOf(tomato, egg, scallion, salt, sugar, oil),
                steps = listOf(
                    StepDraft(
                        instruction = "鸡蛋打散加一小撮盐；番茄切滚刀块；小葱切葱花。",
                        durationSec = 300,
                        note = "番茄先用开水烫一下更容易去皮"
                    ),
                    StepDraft(
                        instruction = "热锅倒油，油温六成热下蛋液，边缘凝固后划散盛出。",
                        durationSec = 120,
                        note = "鸡蛋炒到七成熟就盛出，回锅还会继续熟",
                        ingredientKeys = listOf(egg.key, oil.key)
                    ),
                    StepDraft(
                        instruction = "锅里补一点油，下番茄中火翻炒出汁，加糖和盐调味。",
                        durationSec = 240,
                        ingredientKeys = listOf(tomato.key, sugar.key, salt.key)
                    ),
                    StepDraft(
                        instruction = "倒回鸡蛋翻匀，撒葱花，出锅。",
                        durationSec = 60,
                        note = "喜欢汤汁多的可以在这一步加两勺热水",
                        ingredientKeys = listOf(scallion.key)
                    )
                ),
                note = "糖别省，能压住番茄的酸。番茄选软一点的，出汁更好。"
            )
        )

        // ---- 冬瓜排骨汤 ----
        val ribs = IngredientDraft(groupName = GROUP_MAIN, name = "排骨", quantity = "500g", note = "冷水下锅焯水")
        val winterMelon = IngredientDraft(groupName = GROUP_MAIN, name = "冬瓜", quantity = "400g", note = "去皮切厚片")
        val ginger = IngredientDraft(groupName = GROUP_SIDE, name = "姜", quantity = "3 片")
        val wine = IngredientDraft(groupName = GROUP_SEASONING, name = "料酒", quantity = "1 勺")
        val salt2 = IngredientDraft(groupName = GROUP_SEASONING, name = "盐", quantity = "适量")
        val pepper = IngredientDraft(groupName = GROUP_SEASONING, name = "白胡椒粉", quantity = "少许")

        saveDraft(
            DishDraft(
                name = "冬瓜排骨汤",
                category = CATEGORY_SOUP,
                description = "清淡不油腻，夏天也能喝两碗",
                baseServings = 3,
                ingredients = listOf(ribs, winterMelon, ginger, wine, salt2, pepper),
                steps = listOf(
                    StepDraft(
                        instruction = "排骨冷水下锅，加姜片和料酒焯水，撇净浮沫后捞出冲洗干净。",
                        durationSec = 300,
                        note = "一定要冷水下锅，血水才出得来",
                        ingredientKeys = listOf(ribs.key, ginger.key, wine.key)
                    ),
                    StepDraft(
                        instruction = "排骨放回锅里，加热水和姜片，大火烧开转小火炖 40 分钟。",
                        durationSec = 2400,
                        note = "水一次加够，中途加水汤会腥"
                    ),
                    StepDraft(
                        instruction = "下冬瓜块，继续小火煮 15 分钟到冬瓜变透明。",
                        durationSec = 900,
                        ingredientKeys = listOf(winterMelon.key)
                    ),
                    StepDraft(
                        instruction = "加盐和白胡椒粉调味，关火焖 5 分钟再盛。",
                        durationSec = 300,
                        ingredientKeys = listOf(salt2.key, pepper.key)
                    )
                ),
                note = "冬瓜皮别削太深，靠近皮的那层最清甜。喝之前撒点葱花更香。"
            )
        )
        true
    }
}
