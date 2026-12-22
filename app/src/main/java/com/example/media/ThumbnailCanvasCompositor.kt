package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class CoverTextPalette(val label: String, val textColor: Int, val badgeColor: Int) {
    ELECTRIC_CYAN("Electric Cyan", Color.rgb(0, 229, 255), Color.rgb(7, 43, 54)),
    PURE_WHITE("Pure White", Color.WHITE, Color.rgb(18, 26, 38)),
    SOLAR_AMBER("Solar Amber", Color.rgb(255, 204, 0), Color.rgb(34, 24, 6))
}

data class CoverOverlayDesign(
    val headlineText: String = "",
    val badgeText: String = "",
    val palette: CoverTextPalette = CoverTextPalette.ELECTRIC_CYAN,
    val verticalBias: Float = 0.68f, // 0.15 (top) .. 0.85 (bottom)
    val fontScale: Float = 1.0f,
    val darkenScrimAlpha: Int = 120
)

object ThumbnailCanvasCompositor {

    /**
     * Composes a final 1280x720 YouTube thumbnail or 1080x1920 Instagram Reel cover
     * with user-customized overlays and zero application watermarks.
     */
    suspend fun renderFinalCoverToFile(
        context: Context,
        backgroundBitmap: Bitmap,
        design: CoverOverlayDesign,
        targetWidth: Int,
        targetHeight: Int,
        outputFileName: String
    ): File = withContext(Dispatchers.IO) {
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        // Center-crop scale background bitmap to exact target dimensions
        val scale = maxOf(
            targetWidth.toFloat() / backgroundBitmap.width,
            targetHeight.toFloat() / backgroundBitmap.height
        )
        val scaledW = (backgroundBitmap.width * scale)
        val scaledH = (backgroundBitmap.height * scale)
        val dx = (targetWidth - scaledW) / 2f
        val dy = (targetHeight - scaledH) / 2f
        val dst = RectF(dx, dy, dx + scaledW, dy + scaledH)
        canvas.drawBitmap(backgroundBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))

        // Gradient readability scrim
        if (design.darkenScrimAlpha > 0) {
            val scrimPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, targetHeight.toFloat(),
                    intArrayOf(
                        Color.argb((design.darkenScrimAlpha * 0.45f).toInt(), 5, 7, 11),
                        Color.argb((design.darkenScrimAlpha * 0.25f).toInt(), 5, 7, 11),
                        Color.argb(design.darkenScrimAlpha.coerceIn(0, 220), 5, 7, 11)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), scrimPaint)
        }

        val yCenter = targetHeight * design.verticalBias.coerceIn(0.18f, 0.85f)

        // Optional pill badge above headline
        if (design.badgeText.isNotBlank()) {
            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.palette.textColor
                textSize = (targetWidth * 0.026f * design.fontScale).coerceIn(22f, 46f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val badgeText = design.badgeText.trim().take(28)
            val textW = badgePaint.measureText(badgeText)
            val padX = 24f
            val padY = 12f
            val boxW = textW + padX * 2
            val boxH = badgePaint.textSize + padY * 2
            val boxLeft = (targetWidth - boxW) / 2f
            val boxTop = (yCenter - boxH - 22f).coerceAtLeast(24f)

            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.palette.badgeColor
            }
            canvas.drawRoundRect(
                RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH),
                16f, 16f, pillPaint
            )
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = design.palette.textColor
            }
            canvas.drawRoundRect(
                RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH),
                16f, 16f, strokePaint
            )
            canvas.drawText(
                badgeText,
                boxLeft + padX,
                boxTop + padY + badgePaint.textSize * 0.85f,
                badgePaint
            )
        }

        // Main headline overlay
        if (design.headlineText.isNotBlank()) {
            val maxW = (targetWidth * 0.86f).toInt()
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = design.palette.textColor
                textSize = (targetWidth * 0.068f * design.fontScale).coerceIn(42f, 112f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setShadowLayer(12f, 0f, 4f, Color.argb(230, 0, 0, 0))
            }
            val layout = StaticLayout.Builder.obtain(
                design.headlineText.trim().take(72),
                0,
                design.headlineText.trim().take(72).length,
                textPaint,
                maxW
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .build()

            val topY = (yCenter - layout.height / 2f).coerceIn(24f, targetHeight - layout.height - 24f)
            canvas.save()
            canvas.translate((targetWidth - maxW) / 2f, topY)
            layout.draw(canvas)
            canvas.restore()
        }

        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val outFile = File(dir, "$outputFileName.png")
        FileOutputStream(outFile).use { fos ->
            output.compress(Bitmap.CompressFormat.PNG, 96, fos)
        }
        output.recycle()
        outFile
    }
}
