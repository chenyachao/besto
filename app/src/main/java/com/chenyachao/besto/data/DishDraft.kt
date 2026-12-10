package com.chenyachao.besto.data

import java.util.UUID

/** 编辑态用的临时主键，保存时才换成数据库自增 id */
fun newDraftKey(): String = UUID.randomUUID().toString()

data class IngredientDraft(
    val key: String = newDraftKey(),
    val groupName: String = GROUP_MAIN,
    val name: String = "",
    val quantity: String = "",
    val note: String = ""
)

data class StepDraft(
    val key: String = newDraftKey(),
    val instruction: String = "",
    val durationSec: Int? = null,
    val note: String = "",
    /** 本步投放的食材，用 IngredientDraft 的 key 引用，避免编辑中途 id 变化 */
    val ingredientKeys: List<String> = emptyList(),
    /** 该步自己的用量：key -> "一半" */
    val stepQuantities: Map<String, String> = emptyMap(),
    /** 这一步的示意图，最多一张，存 filesDir 内相对路径 */
    val photoPath: String? = null
)

data class PhotoDraft(
    val path: String = "",
    val isCover: Boolean = false
)

/**
 * 一道菜的编辑态。UI 只改这个对象，保存时由 Repository 一次性落库。
 */
data class DishDraft(
    val id: Long = 0L,
    val name: String = "",
    val category: String = CATEGORY_OTHER,
    val description: String = "",
    val note: String = "",
    val baseServings: Int = 2,
    val favorite: Boolean = false,
    val photos: List<PhotoDraft> = emptyList(),
    val ingredients: List<IngredientDraft> = emptyList(),
    val steps: List<StepDraft> = emptyList()
) {
    fun validate(): String? = when {
        name.isBlank() -> "先给这道菜起个名字吧"
        ingredients.none { it.name.isNotBlank() } -> "食材清单不能为空，至少填一样"
        steps.none { it.instruction.isNotBlank() } -> "至少写一个做菜步骤"
        else -> null
    }

    val effectiveCoverPath: String?
        get() = (photos.firstOrNull { it.isCover } ?: photos.firstOrNull())?.path
}

fun DishDetail.toDraft(): DishDraft {
    val keyOfIngredient = ingredients.associate { it.id to newDraftKey() }
    return DishDraft(
        id = dish.id,
        name = dish.name,
        category = dish.category,
        description = dish.description,
        note = dish.note,
        baseServings = dish.baseServings,
        favorite = dish.favorite,
        photos = photos.map { PhotoDraft(it.path, it.isCover) }.ifEmpty {
            listOfNotNull(dish.coverPath?.takeIf { it.isNotBlank() }?.let { PhotoDraft(it, true) })
        },
        ingredients = ingredients.map { ing ->
            IngredientDraft(
                key = keyOfIngredient.getValue(ing.id),
                groupName = ing.groupName,
                name = ing.name,
                quantity = ing.quantityText,
                note = ing.note
            )
        },
        steps = steps.map { step ->
            val stepLinks = links.filter { it.stepId == step.id }
            StepDraft(
                instruction = step.instruction,
                durationSec = step.durationSec,
                note = step.note,
                ingredientKeys = stepLinks.mapNotNull { keyOfIngredient[it.ingredientId] },
                stepQuantities = stepLinks.mapNotNull { link ->
                    keyOfIngredient[link.ingredientId]?.let { key -> key to link.quantityText }
                }.toMap(),
                photoPath = step.stepPhotoPath
            )
        }
    )
}
