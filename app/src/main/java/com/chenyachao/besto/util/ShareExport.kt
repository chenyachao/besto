package com.chenyachao.besto.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * 菜谱卡片的落地：保存到相册、写进缓存并生成分享用的 content:// 地址。
 *
 * - Android 10 及以上走 MediaStore，不需要存储权限；
 * - Android 8/9 直接写 Pictures 目录，需要 WRITE_EXTERNAL_STORAGE（由界面层申请）。
 */
object ShareExport {

    private const val GALLERY_FOLDER = "小趴菜"
    private const val CACHE_FOLDER = "share"

    /** 文件名去掉不能用的字符，避免相册里出现怪名字 */
    fun baseNameFor(dishName: String): String {
        val safe = dishName
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_")
            .trim()
            .take(24)
            .ifBlank { "菜谱" }
        return "小趴菜_${safe}_${TimeFormat.timestampForFileName()}"
    }

    /** 保存到系统相册，返回给用户看的路径描述 */
    fun saveToGallery(context: Context, bitmap: Bitmap, baseName: String): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, bitmap, baseName)
        } else {
            saveViaPublicFolder(context, bitmap, baseName)
        }

    private fun saveViaMediaStore(context: Context, bitmap: Bitmap, baseName: String): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$baseName.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("相册里建不了文件")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IllegalStateException("图片写入失败")
                }
            } ?: throw IllegalStateException("没法写入相册")
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
        resolver.update(
            uri,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null
        )
        return "$GALLERY_FOLDER/$baseName.png"
    }

    private fun saveViaPublicFolder(context: Context, bitmap: Bitmap, baseName: String): String {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val folder = File(dir, GALLERY_FOLDER)
        if (!folder.exists() && !folder.mkdirs()) {
            throw IllegalStateException("建不了相册目录")
        }
        val file = File(folder, "$baseName.png")
        val ok = file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        if (!ok || file.length() == 0L) {
            file.delete()
            throw IllegalStateException("图片写入失败")
        }
        MediaScannerConnection.scanFile(
            context, arrayOf(file.absolutePath), arrayOf("image/png"), null
        )
        return "$GALLERY_FOLDER/${file.name}"
    }

    /** 写进 cacheDir/share，返回 FileProvider 地址，供系统分享面板读取 */
    fun cacheForShare(context: Context, bitmap: Bitmap, baseName: String): Uri {
        val folder = File(context.cacheDir, CACHE_FOLDER)
        if (!folder.exists() && !folder.mkdirs()) {
            throw IllegalStateException("建不了分享缓存目录")
        }
        // 只留这一次的图，避免缓存目录越攒越大
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, "$baseName.png")
        val ok = file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        if (!ok || file.length() == 0L) {
            file.delete()
            throw IllegalStateException("图片写入失败")
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareIntent(uri: Uri, dishName: String): Intent {
        val label = if (dishName.isBlank()) "小趴菜菜谱" else "小趴菜 · $dishName"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, label)
            putExtra(Intent.EXTRA_TITLE, label)
            // 有的接收方（微信等）要 clipData 才认这个 uri
            clipData = ClipData.newRawUri(label, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "分享到").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
