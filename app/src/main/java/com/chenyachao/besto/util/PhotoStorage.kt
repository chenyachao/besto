package com.chenyachao.besto.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 成品照统一存在应用私有目录，库里只记相对路径。
 * 相册给的 content:// 读权限是临时的，重启或相册变动就会失效，所以必须复制进来。
 */
object PhotoStorage {

    private const val DIR = "dish_photos"
    private const val MAX_EDGE = 1280
    private const val JPEG_QUALITY = 85

    /** 从相册选中的图复制 + 压缩到私有目录，返回相对路径；失败返回 null */
    fun importFromGallery(context: Context, uri: Uri): String? {
        val bitmap = decodeBitmap(context, uri) ?: return null
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val name = "dish_${TimeFormat.timestampForFileName()}_${System.nanoTime() % 1000}.jpg"
            val file = File(dir, name)
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (file.length() == 0L) {
                file.delete()
                null
            } else {
                "$DIR/$name"
            }
        } catch (t: Throwable) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    fun deleteImage(context: Context, relativePath: String?) {
        if (relativePath.isNullOrBlank()) return
        runCatching { File(context.filesDir, relativePath).delete() }
    }

    fun fileOf(context: Context, relativePath: String): File =
        File(context.filesDir, relativePath)

    fun exists(context: Context, relativePath: String?): Boolean =
        !relativePath.isNullOrBlank() && File(context.filesDir, relativePath).exists()

    /* ---------------- 解码：按长边压到 1280，控制内存与体积 ---------------- */

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(context, uri)
        } else {
            decodeWithFactory(context, uri)
        }
    } catch (t: Throwable) {
        null
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(context: Context, uri: Uri): Bitmap? {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // 软件解码保证输出可压缩的位图
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val longEdge = max(info.size.width, info.size.height)
            if (longEdge > MAX_EDGE) {
                val ratio = MAX_EDGE.toFloat() / longEdge
                val w = (info.size.width * ratio).roundToInt().coerceAtLeast(1)
                val h = (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                decoder.setTargetSize(w, h)
            }
        }
    }

    private fun decodeWithFactory(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val longEdge = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longEdge / (sample * 2) > MAX_EDGE) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        } ?: return null

        val edge = max(decoded.width, decoded.height)
        if (edge <= MAX_EDGE) return decoded
        val ratio = MAX_EDGE.toFloat() / edge
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * ratio).roundToInt().coerceAtLeast(1),
            (decoded.height * ratio).roundToInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
