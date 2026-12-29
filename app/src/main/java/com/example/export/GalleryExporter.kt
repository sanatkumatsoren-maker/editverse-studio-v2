package com.example.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.AspectRatioPreset
import com.example.data.CanvasElementKind
import com.example.data.CanvasProjectState
import com.example.data.CanvasShapeKind
import com.example.data.StudioCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

object GalleryExporter {
    suspend fun exportCanvasProject(
        context: Context,
        title: String,
        state: CanvasProjectState,
        widthPx: Int = 1080,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val ratio = AspectRatioPreset.fromLabel(state.ratioLabel).ratio
            val heightPx = (widthPx / ratio).toInt().coerceIn(540, 1920)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Draw gradient background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                    state.bgStartHex.toInt(),
                    state.bgEndHex.toInt(),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), bgPaint)

            if (state.useArtworkBg) {
                val resId = StudioCatalog.drawableResByName(state.bgDrawableName)
                val bgBmp = BitmapFactory.decodeResource(context.resources, resId)
                if (bgBmp != null) {
                    drawCenterCrop(canvas, bgBmp, widthPx, heightPx)
                    bgBmp.recycle()
                }
            }

            // Soft vignette overlay for legibility
            val overlay = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26000000 }
            canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), overlay)

            // Draw elements
            state.elements.forEach { el ->
                canvas.save()
                val cx = el.xFraction * widthPx
                val cy = el.yFraction * heightPx
                canvas.translate(cx, cy)
                canvas.rotate(el.rotationDeg)
                canvas.scale(el.scale, el.scale)

                when (el.kind) {
                    CanvasElementKind.SHAPE -> drawShape(canvas, el.shapeKind, el.colorHex.toInt(), widthPx * 0.22f)
                    CanvasElementKind.IMAGE -> {
                        val bmp = el.imageUri?.let { loadUriBitmap(context, Uri.parse(it)) }
                            ?: el.drawableName?.let { BitmapFactory.decodeResource(context.resources, StudioCatalog.drawableResByName(it)) }
                        if (bmp != null) {
                            val half = widthPx * 0.2f
                            canvas.drawBitmap(bmp, null, RectF(-half, -half, half, half), Paint(Paint.ANTI_ALIAS_FLAG))
                            bmp.recycle()
                        }
                    }
                    CanvasElementKind.TEXT -> {
                        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = el.colorHex.toInt()
                            textSize = el.fontSizeSp * (widthPx / 340f)
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(
                                Typeface.SANS_SERIF,
                                if (el.bold) Typeface.BOLD else Typeface.NORMAL,
                            )
                        }
                        val lines = el.text.split("\n")
                        val lineHeight = textPaint.fontSpacing
                        val totalH = lineHeight * lines.size
                        var maxW = 0f
                        lines.forEach { line -> maxW = maxOf(maxW, textPaint.measureText(line)) }

                        if (el.bgHex != 0L) {
                            val padX = textPaint.textSize * 0.7f
                            val padY = textPaint.textSize * 0.38f
                            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = el.bgHex.toInt() }
                            val rect = RectF(
                                -maxW / 2f - padX,
                                -totalH / 2f - padY,
                                maxW / 2f + padX,
                                totalH / 2f + padY * 0.85f,
                            )
                            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, pillPaint)
                        }

                        var y = -totalH / 2f - textPaint.ascent()
                        lines.forEach { line ->
                            canvas.drawText(line, 0f, y, textPaint)
                            y += lineHeight
                        }
                    }
                }
                canvas.restore()
            }

            val saved = saveBitmapToGallery(context, bitmap, title)
            bitmap.recycle()
            saved
        }.getOrDefault(false)
    }

    suspend fun exportPosterSnapshot(
        context: Context,
        title: String,
        subtitle: String,
        drawableName: String,
        accentHex: Long,
        ratioLabel: String = "9:16",
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val widthPx = 1080
            val ratio = AspectRatioPreset.fromLabel(ratioLabel).ratio
            val heightPx = (widthPx / ratio).toInt().coerceIn(608, 1920)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val resId = StudioCatalog.drawableResByName(drawableName)
            val bgBmp = BitmapFactory.decodeResource(context.resources, resId)
            if (bgBmp != null) {
                drawCenterCrop(canvas, bgBmp, widthPx, heightPx)
                bgBmp.recycle()
            } else {
                canvas.drawColor(0xFF0B0D12.toInt())
            }

            val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, heightPx.toFloat(),
                    0x220B0D12,
                    0xC80B0D12.toInt(),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), dim)

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentHex.toInt() }
            canvas.drawRoundRect(
                RectF(72f, heightPx - 250f, 260f, heightPx - 238f),
                6f, 6f, accentPaint,
            )

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 72f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD0DAE8.toInt()
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(title.take(28), 72f, heightPx - 145f, titlePaint)
            canvas.drawText(subtitle.take(40), 72f, heightPx - 86f, subPaint)

            val saved = saveBitmapToGallery(context, bitmap, title)
            bitmap.recycle()
            saved
        }.getOrDefault(false)
    }

    private fun drawShape(canvas: Canvas, kind: CanvasShapeKind, color: Int, size: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        when (kind) {
            CanvasShapeKind.CIRCLE -> canvas.drawCircle(0f, 0f, size * 0.48f, paint)
            CanvasShapeKind.ROUND_RECT -> canvas.drawRoundRect(
                RectF(-size * 0.7f, -size * 0.34f, size * 0.7f, size * 0.34f),
                size * 0.34f, size * 0.34f, paint,
            )
            CanvasShapeKind.BADGE -> {
                val p = Path()
                val pts = 10
                for (i in 0 until pts * 2) {
                    val r = if (i % 2 == 0) size * 0.52f else size * 0.36f
                    val angle = i * Math.PI / pts - Math.PI / 2
                    val x = (cos(angle) * r).toFloat()
                    val y = (sin(angle) * r).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, paint)
            }
            CanvasShapeKind.STAR -> {
                val p = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) size * 0.55f else size * 0.24f
                    val angle = i * Math.PI / 5 - Math.PI / 2
                    val x = (cos(angle) * r).toFloat()
                    val y = (sin(angle) * r).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, paint)
            }
            CanvasShapeKind.LINE -> canvas.drawRoundRect(
                RectF(-size * 0.85f, -size * 0.05f, size * 0.85f, size * 0.05f),
                size * 0.05f, size * 0.05f, paint,
            )
            CanvasShapeKind.FRAME -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = size * 0.08f
                canvas.drawRoundRect(
                    RectF(-size * 0.65f, -size * 0.65f, size * 0.65f, size * 0.65f),
                    size * 0.12f, size * 0.12f, paint,
                )
            }
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dstW: Int, dstH: Int) {
        val scale = maxOf(dstW.toFloat() / bmp.width, dstH.toFloat() / bmp.height)
        val scaledW = bmp.width * scale
        val scaledH = bmp.height * scale
        val left = (dstW - scaledW) / 2f
        val top = (dstH - scaledH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + scaledW, top + scaledH), Paint(Paint.ANTI_ALIAS_FLAG))
    }

    private fun loadUriBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String): Boolean {
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "editverse" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EditVerse Studio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            true
        }.getOrElse {
            resolver.delete(uri, null, null)
            false
        }
    }
}
