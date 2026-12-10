package com.chenyachao.besto.util

import com.chenyachao.besto.data.DishDraft

/**
 * 归一化：全角转半角、转小写、空白压成单个空格。
 * 搜索语料和查询都走这一套，保证"土豆"和"土豆 "能对上。
 */
object TextNormalizer {

    fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        var lastSpace = true
        raw.forEach { c ->
            val ch = if (c.code in 0xFF01..0xFF5E) (c.code - 0xFEE0).toChar() else c
            if (ch.isWhitespace()) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch.lowercaseChar())
                lastSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun tokens(raw: String): List<String> =
        normalize(raw).split(' ').filter { it.isNotBlank() }

    /** 把菜谱的全部可见文字拼成搜索语料，各段用空格隔开 */
    fun searchTextOf(draft: DishDraft): String {
        val parts = buildList {
            add(draft.name)
            add(draft.category)
            add(draft.description)
            add(draft.note)
            draft.ingredients.forEach { ing ->
                add(ing.name)
                add(ing.groupName)
                add(ing.quantity)
                add(ing.note)
            }
            draft.steps.forEach { step ->
                add(step.instruction)
                add(step.note)
            }
        }
        return normalize(parts.joinToString(" "))
    }
}
