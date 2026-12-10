package com.chenyachao.besto.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/* ---------------- 分类常量 ---------------- */

const val CATEGORY_MEAT = "荤菜"
const val CATEGORY_VEG = "素菜"
const val CATEGORY_SOUP = "汤羹"
const val CATEGORY_STAPLE = "主食"
const val CATEGORY_COLD = "凉菜"
const val CATEGORY_BAKE = "烘焙"
const val CATEGORY_BREAKFAST = "早餐"
const val CATEGORY_LUNCH = "午餐"
const val CATEGORY_DINNER = "晚餐"
const val CATEGORY_OTHER = "其他"

/** 默认分类，实际以 [DishCategory] 列表为准（设置页可改） */
val ALL_CATEGORIES = listOf(
    CATEGORY_MEAT, CATEGORY_VEG, CATEGORY_SOUP,
    CATEGORY_STAPLE, CATEGORY_COLD, CATEGORY_BAKE,
    CATEGORY_BREAKFAST, CATEGORY_LUNCH, CATEGORY_DINNER, CATEGORY_OTHER
)

/* ---------------- 食材分组常量 ---------------- */

const val GROUP_MAIN = "主料"
const val GROUP_SIDE = "配料"
const val GROUP_SEASONING = "调料"
const val GROUP_MARINADE = "腌料"

val ALL_GROUPS = listOf(GROUP_MAIN, GROUP_SIDE, GROUP_SEASONING, GROUP_MARINADE)

/* ---------------- 实体 ---------------- */

/** 一道菜。封面路径在这里冗余一份，列表页不用为每张卡片去连表查照片。 */
@Entity(tableName = "dishes")
data class Dish(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val category: String = CATEGORY_OTHER,
    val description: String = "",
    /** 整道菜的补充说明：心得、易错点、下次改进 */
    val note: String = "",
    val baseServings: Int = 2,
    val favorite: Boolean = false,
    /** 步骤耗时之和，列表页直接用，省一次连表 */
    val totalSeconds: Int = 0,
    /** 食材条数，列表页直接用 */
    val ingredientCount: Int = 0,
    val coverPath: String? = null,
    /** 归一化后的搜索语料：菜名 + 食材 + 步骤 + 分类 + 备注 */
    val searchText: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = Dish::class,
            parentColumns = ["id"],
            childColumns = ["dishId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dishId"])]
)
data class Ingredient(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dishId: Long = 0,
    val groupName: String = GROUP_MAIN,
    val name: String = "",
    /** 用量保留原文："200g"、"2 个"、"适量" */
    val quantityText: String = "",
    /** 处理方式："切滚刀块"、"提前泡 30 分钟" */
    val note: String = "",
    val sortIndex: Int = 0
)

@Entity(
    tableName = "cook_steps",
    foreignKeys = [
        ForeignKey(
            entity = Dish::class,
            parentColumns = ["id"],
            childColumns = ["dishId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dishId"])]
)
data class CookStep(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dishId: Long = 0,
    val stepNo: Int = 1,
    val instruction: String = "",
    /** 录入时的预计耗时，null 表示不限时 */
    val durationSec: Int? = null,
    /** 本步小贴士：火候、翻面时机 */
    val note: String = "",
    /** 这一步的示意图（filesDir 内相对路径），每步最多一张 */
    val stepPhotoPath: String? = null
)

/** 某一步放入了哪个食材，以及该步自己的用量 */
@Entity(
    tableName = "step_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = CookStep::class,
            parentColumns = ["id"],
            childColumns = ["stepId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Ingredient::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["stepId"]), Index(value = ["ingredientId"])]
)
data class StepIngredient(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stepId: Long = 0,
    val ingredientId: Long = 0,
    val quantityText: String = ""
)

/** 成品照，一张菜谱可多张，其中 isCover 的那张作封面 */
@Entity(
    tableName = "dish_photos",
    foreignKeys = [
        ForeignKey(
            entity = Dish::class,
            parentColumns = ["id"],
            childColumns = ["dishId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dishId"])]
)
data class DishPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dishId: Long = 0,
    /** filesDir 内的相对路径 */
    val path: String = "",
    val isCover: Boolean = false,
    val sortIndex: Int = 0,
    val createdAt: Long = 0L
)

/* ---------------- 聚合模型 ---------------- */

data class DishDetail(
    val dish: Dish,
    val ingredients: List<Ingredient>,
    val steps: List<CookStep>,
    val links: List<StepIngredient>,
    val photos: List<DishPhoto>
) {
    val totalSeconds: Int get() = steps.sumOf { it.durationSec ?: 0 }

    val coverPhoto: DishPhoto?
        get() = photos.firstOrNull { it.isCover } ?: photos.firstOrNull()

    /** 按分组整理食材，保持录入顺序 */
    val groupedIngredients: List<Pair<String, List<Ingredient>>>
        get() = ingredients.groupBy { it.groupName }
            .map { (group, items) -> group to items }
            .sortedBy { (group, _) -> ALL_GROUPS.indexOf(group).let { if (it < 0) 99 else it } }

    fun ingredientsOfStep(stepId: Long): List<Ingredient> {
        val ids = links.filter { it.stepId == stepId }.map { it.ingredientId }.toSet()
        return ingredients.filter { it.id in ids }
    }

    fun linkQuantity(stepId: Long, ingredientId: Long): String =
        links.firstOrNull { it.stepId == stepId && it.ingredientId == ingredientId }?.quantityText.orEmpty()
}
