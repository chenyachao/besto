package com.chenyachao.besto.viewmodel

import com.chenyachao.besto.data.CATEGORY_MEAT
import com.chenyachao.besto.data.CATEGORY_OTHER
import com.chenyachao.besto.data.CATEGORY_SOUP
import com.chenyachao.besto.data.CATEGORY_VEG
import com.chenyachao.besto.data.Dish
import com.chenyachao.besto.data.DishDraft
import com.chenyachao.besto.data.IngredientDraft
import com.chenyachao.besto.data.StepDraft
import com.chenyachao.besto.util.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 搜索的核心行为：中文子串、多词 AND、菜名优先、筛选与排序。
 * 数据都由 DishDraft 生成搜索语料，和真实保存路径保持一致。
 */
class DishFilterTest {

    private fun dish(
        id: Long,
        name: String,
        ingredients: List<String> = emptyList(),
        steps: List<String> = emptyList(),
        note: String = "",
        category: String = CATEGORY_OTHER,
        favorite: Boolean = false,
        createdAt: Long = id,
        updatedAt: Long = id
    ): Dish {
        val draft = DishDraft(
            name = name,
            category = category,
            note = note,
            favorite = favorite,
            ingredients = ingredients.map { IngredientDraft(name = it) },
            steps = steps.map { StepDraft(instruction = it) }
        )
        return Dish(
            id = id,
            name = name,
            category = category,
            note = note,
            favorite = favorite,
            searchText = TextNormalizer.searchTextOf(draft),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private val recipes = listOf(
        dish(
            id = 1,
            name = "番茄炒蛋",
            ingredients = listOf("番茄", "鸡蛋", "小葱", "盐", "白糖", "食用油"),
            steps = listOf("鸡蛋打散加盐", "热锅倒油下蛋液", "下番茄翻炒出汁", "撒葱花出锅"),
            note = "糖别省，能压住番茄的酸",
            category = CATEGORY_MEAT,
            createdAt = 1,
            updatedAt = 5
        ),
        dish(
            id = 2,
            name = "冬瓜排骨汤",
            ingredients = listOf("排骨", "冬瓜", "姜", "料酒", "盐", "白胡椒粉"),
            steps = listOf("排骨冷水下锅焯水", "小火炖四十分钟", "下冬瓜煮十五分钟"),
            note = "水一次加够，中途加水会腥",
            category = CATEGORY_SOUP,
            createdAt = 2,
            updatedAt = 4
        ),
        dish(
            id = 3,
            name = "醋溜土豆丝",
            ingredients = listOf("土豆", "青椒", "醋"),
            steps = listOf("土豆切丝泡水", "大火快炒"),
            category = CATEGORY_VEG,
            favorite = true,
            createdAt = 3,
            updatedAt = 3
        )
    )

    @Test
    fun 搜食材名能命中() {
        val result = filterDishes(recipes, "土豆", null, false, SortMode.RECENT)
        assertEquals(listOf(3L), result.map { it.id })
    }

    @Test
    fun 搜菜名子串能命中() {
        val result = filterDishes(recipes, "排骨", null, false, SortMode.RECENT)
        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun 搜步骤和备注也能命中() {
        val byStep = filterDishes(recipes, "焯水", null, false, SortMode.RECENT)
        assertEquals(listOf(2L), byStep.map { it.id })

        val byNote = filterDishes(recipes, "压住", null, false, SortMode.RECENT)
        assertEquals(listOf(1L), byNote.map { it.id })
    }

    @Test
    fun 多个关键词是并且关系() {
        val hit = filterDishes(recipes, "番茄 鸡蛋", null, false, SortMode.RECENT)
        assertEquals(listOf(1L), hit.map { it.id })

        val miss = filterDishes(recipes, "番茄 排骨", null, false, SortMode.RECENT)
        assertTrue(miss.isEmpty())
    }

    @Test
    fun 菜名命中排在正文命中前面() {
        val list = listOf(
            dish(id = 10, name = "红烧排骨", updatedAt = 1),
            dish(id = 11, name = "土豆炖菜", ingredients = listOf("排骨"), updatedAt = 99)
        )
        val result = filterDishes(list, "排骨", null, false, SortMode.RECENT)
        assertEquals(listOf(10L, 11L), result.map { it.id })
    }

    @Test
    fun 分类与收藏筛选可以叠加() {
        val veg = filterDishes(recipes, "", CATEGORY_VEG, false, SortMode.RECENT)
        assertEquals(listOf(3L), veg.map { it.id })

        val favoriteOnly = filterDishes(recipes, "", null, true, SortMode.RECENT)
        assertEquals(listOf(3L), favoriteOnly.map { it.id })

        val both = filterDishes(recipes, "", CATEGORY_SOUP, true, SortMode.RECENT)
        assertTrue(both.isEmpty())
    }

    @Test
    fun 无关键词时按最近编辑排序() {
        val result = filterDishes(recipes, "", null, false, SortMode.RECENT)
        assertEquals(listOf(1L, 2L, 3L), result.map { it.id })
    }

    @Test
    fun 英文大小写与首尾空格不影响命中() {
        val list = listOf(dish(id = 20, name = "Potato Salad"))
        val result = filterDishes(list, "  POTATO  ", null, false, SortMode.RECENT)
        assertEquals(listOf(20L), result.map { it.id })
    }
}
