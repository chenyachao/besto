package com.chenyachao.besto.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 分类不再写死在代码里：设置页可以增删改、调顺序、控制首页是否显示。
 * 菜谱上的 category 仍然是这个名字字符串，分类被删掉也不会动菜谱数据。
 */
data class DishCategory(
    val name: String,
    /** 首页筛选条上是否显示这个分类 */
    val showOnHome: Boolean = true
)

object CategoryStore {

    const val KEY = "dish_categories"

    private const val FIELD_NAME = "name"
    private const val FIELD_HOME = "home"

    /**
     * 首次打开（或数据坏掉）时的默认分类：
     * 三餐排在最前面，且首页筛选条默认只显示这三类；
     * 其余分类默认收在设置里，录入时照样可选，想放上首页打开开关即可。
     */
    fun defaults(): List<DishCategory> = listOf(
        DishCategory(CATEGORY_BREAKFAST),
        DishCategory(CATEGORY_LUNCH),
        DishCategory(CATEGORY_DINNER),
        DishCategory(CATEGORY_MEAT, showOnHome = false),
        DishCategory(CATEGORY_VEG, showOnHome = false),
        DishCategory(CATEGORY_SOUP, showOnHome = false),
        DishCategory(CATEGORY_STAPLE, showOnHome = false),
        DishCategory(CATEGORY_COLD, showOnHome = false),
        DishCategory(CATEGORY_BAKE, showOnHome = false),
        DishCategory(CATEGORY_OTHER, showOnHome = false)
    )

    fun load(raw: String?): List<DishCategory> {
        if (raw.isNullOrBlank()) return defaults()
        val parsed = runCatching { parseArray(JSONArray(raw)) }.getOrNull()
        // 去重，防止手改文件后出现两个同名分类
        val distinct = parsed.orEmpty().distinctBy { it.name }
        return if (distinct.isEmpty()) defaults() else distinct
    }

    /** 从 JSON 数组解析，备份文件里的分类清单也走这里 */
    fun parseArray(array: JSONArray): List<DishCategory> = buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val name = item.optString(FIELD_NAME).trim()
            if (name.isBlank()) continue
            add(DishCategory(name = name, showOnHome = item.optBoolean(FIELD_HOME, true)))
        }
    }.distinctBy { it.name }

    fun toJson(list: List<DishCategory>): JSONArray {
        val array = JSONArray()
        list.forEach { category ->
            array.put(
                JSONObject()
                    .put(FIELD_NAME, category.name)
                    .put(FIELD_HOME, category.showOnHome)
            )
        }
        return array
    }

    fun save(list: List<DishCategory>): String = toJson(list).toString()
}
