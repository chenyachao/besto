package com.chenyachao.besto

import android.app.Application
import android.os.Build
import com.chenyachao.besto.data.BestoDatabase
import com.chenyachao.besto.data.BestoRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppContainer(app: Application) {
    val database by lazy { BestoDatabase.get(app) }

    val dao by lazy { database.dao() }

    val repository: BestoRepository by lazy { BestoRepository(database, dao) }
}

class BestoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        installCrashLogger()
    }

    /**
     * 崩溃时把堆栈写到私有目录 crash/last_crash.txt，方便在真机上抓现场。
     * 正式发版前可以去掉，或者只在 debug 构建里装。
     */
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { writeCrashLog(thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun writeCrashLog(thread: Thread, error: Throwable) {
        val dir = File(filesDir, "crash").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
        val text = buildString {
            appendLine("时间：$stamp")
            appendLine("线程：${thread.name}")
            appendLine("版本：${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("机型：${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("内存：max=${Runtime.getRuntime().maxMemory() / 1024 / 1024}MB used=${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024 / 1024}MB")
            appendLine()
            appendLine(error.stackTraceToString())
            error.cause?.let { cause ->
                appendLine()
                appendLine("Caused by: ${cause.stackTraceToString()}")
            }
        }
        File(dir, "last_crash.txt").writeText(text)
        // 保留最近 5 次，避免真机上只看到最后一次
        val old = dir.listFiles { file -> file.name.startsWith("crash_") }
            ?.sortedByDescending { it.lastModified() }
        runCatching {
            File(dir, "crash_${System.currentTimeMillis()}.txt").writeText(text)
            old?.drop(3)?.forEach { it.delete() }
        }
    }
}
