package com.chenyachao.besto.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.chenyachao.besto.data.DishDetail
import java.io.File
import kotlin.math.max

/**
 * 把一道菜画成一张竖版长图（1080 宽，高度随内容变化），用于保存到相册或分享出去。
 *
 * 实现方式：纯 Canvas 手绘，先空跑一遍（canvas = null）量出总高度，再按这个高度建位图重画一遍。
 * 两遍的排版逻辑完全一致，所以不会出现文字压边、留白错位。
 */
object DishShareCard {

    private const val WIDTH = 1080
    private const val PAD = 56f
    private const val MIN_HEIGHT = 720

    // 跟应用主题同一套颜色
    private val BG = Color.rgb(255, 248, 245)
    private val INK = Color.rgb(36, 25, 18)
    private val INK_SUB = Color.rgb(83, 67, 60)
    private val PRIMARY = Color.rgb(178, 58, 42)
    private val PILL_BG = Color.rgb(244, 224, 214)
    private val NOTE_BG = Color.rgb(223, 234, 203)
    private val NOTE_INK = Color.rgb(26, 42, 18)

    fun render(context: Context, detail: DishDetail): Bitmap {
        val cover = loadCover(context, detail)
        val stepPhotos = loadStepPhotos(context, detail)
        val measure = Builder(detail, cover, stepPhotos, null).apply { run() }
        val height = max(measure.y.toInt(), MIN_HEIGHT)
        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)
        Builder(detail, cover, stepPhotos, canvas).run()
        stepPhotos.values.forEach { it.recycle() }
        return bitmap
    }

    /** 每一步的示意图，按相对路径索引；一张都没有就返回空 map */
    private fun loadStepPhotos(context: Context, detail: DishDetail): Map<String, Bitmap> {
        val paths = detail.steps.mapNotNull { it.stepPhotoPath }.filter { it.isNotBlank() }.distinct()
        if (paths.isEmpty()) return emptyMap()
        return paths.mapNotNull { path ->
            val file = File(context.filesDir, path)
            if (!file.exists()) return@mapNotNull null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) > 1200) sample *= 2
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )?.let { path to it }
            }.getOrNull()
        }.toMap()
    }

    private fun loadCover(context: Context, detail: DishDetail): Bitmap? {
        val path = detail.dish.coverPath ?: detail.coverPhoto?.path ?: return null
        val file = File(context.filesDir, path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) > 1440) sample *= 2
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }.getOrNull()
    }

    private class Builder(
        private val detail: DishDetail,
        private val cover: Bitmap?,
        private val stepPhotos: Map<String, Bitmap>,
        private val canvas: Canvas?
    ) {
        /** 当前绘制到哪个 y，绘制过程中一直往下推 */
        var y = 0f
            private set

        private val contentW = WIDTH - PAD * 2
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { isAntiAlias = true }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun run() {
            header()
            coverImage()
            title()
            pillRow()
            description()
            sectionTitle("食材准备")
            ingredients()
            sectionTitle("做菜步骤")
            steps()
            noteBlock()
            footer()
            y += 64f
        }

        /* ---------------- 基础工具 ---------------- */

        private fun paint(size: Float, color: Int, bold: Boolean = false): TextPaint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) {
                    Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                } else {
                    Typeface.SANS_SERIF
                }
                isSubpixelText = true
            }

        private fun TextPaint.lineBox(): Float {
            val fm = fontMetrics
            return fm.descent - fm.ascent
        }

        /** 以 top 为文字块上沿画单行文字 */
        private fun drawTextTop(text: String, p: TextPaint, x: Float, top: Float) {
            canvas?.drawText(text, x, top - p.fontMetrics.ascent, p)
        }

        private fun buildLayout(text: String, p: TextPaint, width: Float): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt().coerceAtLeast(1))
                .setIncludePad(false)
                .setLineSpacing(10f, 1f)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()

        private fun paragraph(
            text: String,
            p: TextPaint,
            x: Float = PAD,
            width: Float = contentW,
            after: Float = 12f,
            lineSpacing: Float = 10f
        ) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt().coerceAtLeast(1))
                .setIncludePad(false)
                .setLineSpacing(lineSpacing, 1f)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            canvas?.let { c ->
                c.save()
                c.translate(x, y)
                layout.draw(c)
                c.restore()
            }
            y += layout.height + after
        }

        /* ---------------- 各区块 ---------------- */

        private fun header() {
            y += 46f
            val brand = paint(30f, PRIMARY, bold = true)
            drawTextTop("小趴菜", brand, PAD, y)
            val tag = paint(25f, Color.rgb(150, 116, 104))
            val tagText = "私人菜谱"
            drawTextTop(tagText, tag, WIDTH - PAD - tag.measureText(tagText), y + 2f)
            y += brand.lineBox() + 24f
        }

        private fun coverImage() {
            val bitmap = cover ?: return
            val boxHeight = 520f
            val rect = RectF(PAD, y, WIDTH - PAD, y + boxHeight)
            canvas?.let { c ->
                val clip = Path().apply { addRoundRect(rect, 34f, 34f, Path.Direction.CW) }
                c.save()
                c.clipPath(clip)
                // center crop
                val scale = max(rect.width() / bitmap.width, rect.height() / bitmap.height)
                val drawW = bitmap.width * scale
                val drawH = bitmap.height * scale
                val left = rect.left + (rect.width() - drawW) / 2f
                val top = rect.top + (rect.height() - drawH) / 2f
                c.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
                c.restore()
            }
            y += boxHeight + 34f
        }

        private fun title() {
            val p = paint(58f, INK, bold = true)
            paragraph(detail.dish.name.ifBlank { "无名菜" }, p, after = 16f, lineSpacing = 12f)
        }

        private fun pillRow() {
            val items = buildList {
                add(detail.dish.category)
                add(TimeFormat.total(detail.totalSeconds))
                add("${detail.dish.baseServings} 人份")
                add("${detail.ingredients.size} 种食材")
            }
            val p = paint(25f, INK_SUB)
            val hPad = 24f
            val vPad = 13f
            val rowH = p.lineBox() + vPad * 2
            var x = PAD
            items.forEach { item ->
                val itemW = p.measureText(item) + hPad * 2
                if (x + itemW > WIDTH - PAD && x > PAD) {
                    x = PAD
                    y += rowH + 12f
                }
                canvas?.let { c ->
                    fillPaint.color = PILL_BG
                    c.drawRoundRect(RectF(x, y, x + itemW, y + rowH), rowH / 2f, rowH / 2f, fillPaint)
                    drawTextTop(item, p, x + hPad, y + vPad)
                }
                x += itemW + 12f
            }
            y += rowH + 26f
        }

        private fun description() {
            val text = detail.dish.description.trim()
            if (text.isEmpty()) return
            paragraph(text, paint(30f, INK_SUB), after = 10f)
        }

        private fun sectionTitle(text: String) {
            val p = paint(34f, PRIMARY, bold = true)
            y += 14f
            canvas?.let { c ->
                strokePaint.color = PRIMARY
                c.drawRoundRect(
                    RectF(PAD, y + 8f, PAD + 9f, y + p.lineBox() - 2f),
                    5f, 5f, strokePaint
                )
            }
            drawTextTop(text, p, PAD + 24f, y)
            y += p.lineBox() + 20f
        }

        private fun ingredients() {
            if (detail.ingredients.isEmpty()) {
                paragraph("还没录入食材", paint(28f, INK_SUB), after = 16f)
                return
            }
            val namePaint = paint(31f, INK)
            val qtyPaint = paint(27f, INK_SUB)
            val notePaint = paint(25f, INK_SUB)
            val groupPaint = paint(26f, PRIMARY, bold = true)

            detail.groupedIngredients.forEach { (group, items) ->
                drawTextTop(group, groupPaint, PAD + 2f, y)
                y += groupPaint.lineBox() + 10f
                items.forEach { ingredient ->
                    val qty = ingredient.quantityText.trim()
                    val qtyW = if (qty.isNotEmpty()) qtyPaint.measureText(qty) else 0f
                    val nameWidth = contentW - 8f - if (qtyW > 0f) qtyW + 16f else 0f
                    val nameLayout = buildLayout(
                        ingredient.name.ifBlank { "（未命名）" },
                        namePaint,
                        nameWidth
                    )
                    canvas?.let { c ->
                        c.save()
                        c.translate(PAD + 2f, y)
                        nameLayout.draw(c)
                        c.restore()
                        if (qty.isNotEmpty()) {
                            val baseline = y - namePaint.fontMetrics.ascent
                            c.drawText(qty, WIDTH - PAD - qtyW, baseline, qtyPaint)
                        }
                    }
                    y += nameLayout.height
                    if (ingredient.note.isNotBlank()) {
                        paragraph(ingredient.note, notePaint, x = PAD + 2f, width = contentW - 4f, after = 0f)
                    }
                    y += 14f
                }
                y += 10f
            }
            y += 4f
        }

        private fun steps() {
            if (detail.steps.isEmpty()) {
                paragraph("还没录入步骤", paint(28f, INK_SUB), after = 16f)
                return
            }
            val numberPaint = paint(26f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
            val instructionPaint = paint(31f, INK)
            val metaPaint = paint(26f, Color.rgb(150, 116, 104))
            val addPaint = paint(26f, PRIMARY)
            val notePaint = paint(25f, INK_SUB)
            val numberBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PRIMARY }
            val contentX = PAD + 62f
            val contentWidth = WIDTH - PAD - contentX

            detail.steps.forEachIndexed { index, step ->
                val startY = y
                val centerY = startY + 24f
                canvas?.let { c ->
                    c.drawCircle(PAD + 24f, centerY, 24f, numberBg)
                    val fm = numberPaint.fontMetrics
                    c.drawText(
                        "${index + 1}",
                        PAD + 24f,
                        centerY - (fm.ascent + fm.descent) / 2f,
                        numberPaint
                    )
                }
                paragraph(
                    step.instruction.ifBlank { "（这一步还没写）" },
                    instructionPaint,
                    x = contentX,
                    width = contentWidth,
                    after = 8f
                )

                // 这一步的示意图，宽度跟文字对齐，按 1.7:1 的比例铺开
                step.stepPhotoPath?.let { path -> stepPhotos[path] }?.let { bmp ->
                    val boxHeight = contentWidth / 1.7f
                    val rect = RectF(contentX, y, contentX + contentWidth, y + boxHeight)
                    canvas?.let { c ->
                        val radius = 18f
                        c.save()
                        c.clipPath(
                            Path().apply {
                                addRoundRect(rect, radius, radius, Path.Direction.CW)
                            }
                        )
                        val scale = max(rect.width() / bmp.width, rect.height() / bmp.height)
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val left = rect.left - (drawW - rect.width()) / 2f
                        val top = rect.top - (drawH - rect.height()) / 2f
                        c.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
                        c.restore()
                    }
                    y += boxHeight + 12f
                }

                val duration = step.durationSec
                val metaText = if (duration != null && duration > 0) "预计 ${TimeFormat.duration(duration)}" else "不限时"
                drawTextTop(metaText, metaPaint, contentX, y)
                y += metaPaint.lineBox() + 8f

                val addedNames = detail.links
                    .filter { it.stepId == step.id }
                    .mapNotNull { link ->
                        detail.ingredients.firstOrNull { it.id == link.ingredientId }?.let { ing ->
                            if (link.quantityText.isBlank()) ing.name else "${ing.name}（${link.quantityText}）"
                        }
                    }
                if (addedNames.isNotEmpty()) {
                    paragraph(
                        "本步放入：${addedNames.joinToString("、")}",
                        addPaint,
                        x = contentX,
                        width = contentWidth,
                        after = 6f
                    )
                }

                if (step.note.isNotBlank()) {
                    paragraph(step.note, notePaint, x = contentX, width = contentWidth, after = 8f)
                }

                if (y < startY + 60f) y = startY + 60f
                y += 18f
            }
            y += 2f
        }

        private fun noteBlock() {
            val text = detail.dish.note.trim()
            if (text.isEmpty()) return
            val bodyPaint = paint(29f, NOTE_INK)
            val titlePaint = paint(26f, NOTE_INK, bold = true)
            val bodyLayout = buildLayout(text, bodyPaint, contentW - 56f)
            val titleBox = titlePaint.lineBox()
            val boxHeight = 26f + titleBox + 10f + bodyLayout.height + 26f
            canvas?.let { c ->
                fillPaint.color = NOTE_BG
                c.drawRoundRect(RectF(PAD, y, WIDTH - PAD, y + boxHeight), 28f, 28f, fillPaint)
                drawTextTop("补充说明", titlePaint, PAD + 28f, y + 26f)
                c.save()
                c.translate(PAD + 28f, y + 26f + titleBox + 10f)
                bodyLayout.draw(c)
                c.restore()
            }
            y += boxHeight + 8f
        }

        private fun footer() {
            val p = paint(25f, Color.rgb(150, 116, 104))
            y += 28f
            canvas?.let { c ->
                strokePaint.color = Color.argb(70, 138, 114, 104)
                c.drawRect(RectF(PAD, y, WIDTH - PAD, y + 2f), strokePaint)
            }
            y += 26f
            drawTextTop("小趴菜 · 把一道菜的完整工序记下来", p, PAD, y)
            val right = "更新于 ${TimeFormat.date(detail.dish.updatedAt)}"
            drawTextTop(right, p, WIDTH - PAD - p.measureText(right), y)
            y += p.lineBox()
        }
    }
}
