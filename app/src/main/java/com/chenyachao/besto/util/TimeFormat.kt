package com.chenyachao.besto.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormat {

    /** 单个步骤的耗时展示 */
    fun duration(sec: Int?): String {
        if (sec == null || sec <= 0) return "不限时"
        return when {
            sec < 60 -> "$sec 秒"
            sec % 60 == 0 -> "${sec / 60} 分钟"
            else -> "${sec / 60} 分 ${sec % 60} 秒"
        }
    }

    /** 整道菜的总耗时 */
    fun total(sec: Int): String {
        if (sec <= 0) return "未记录耗时"
        val minutes = sec / 60
        val rest = sec % 60
        return when {
            minutes == 0 -> "$sec 秒"
            minutes < 60 && rest == 0 -> "$minutes 分钟"
            minutes < 60 -> "${minutes} 分 ${rest} 秒"
            else -> {
                val hours = minutes / 60
                val mins = minutes % 60
                if (mins == 0) "${hours} 小时" else "${hours} 小时 ${mins} 分"
            }
        }
    }

    fun dateTime(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))

    fun date(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ms))

    fun timestampForFileName(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())

    fun backupFileName(): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        return "小趴菜备份_$ts.bestobak"
    }
}
