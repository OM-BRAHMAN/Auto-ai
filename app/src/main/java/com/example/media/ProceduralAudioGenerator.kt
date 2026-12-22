package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.AspectRatioTarget
import com.example.data.model.MusicMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

object ProceduralAudioGenerator {

    suspend fun getOrCreateLoopTrack(context: Context, mood: MusicMood): Uri? {
        if (mood == MusicMood.NONE) return null
        return withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "music").apply { mkdirs() }
            val wavFile = File(dir, "bgm_${mood.name.lowercase()}.wav")
            if (!wavFile.exists() || wavFile.length() < 1024L) {
                writeAmbientLoopWav(wavFile, mood)
            }
            Uri.fromFile(wavFile)
        }
    }

    private fun writeAmbientLoopWav(file: File, mood: MusicMood) {
        val sampleRate = 44100
        val durationSec = 8
        val numSamples = sampleRate * durationSec
        val pcm = ShortArray(numSamples * 2) // Stereo 16-bit

        val rootFreqs = when (mood) {
            MusicMood.SYNTH_PULSE -> doubleArrayOf(110.0, 130.81, 146.83, 164.81) // A minor pulse
            MusicMood.AMBIENT_TECH -> doubleArrayOf(130.81, 164.81, 196.0, 246.94) // Cmaj7 pad
            MusicMood.CHILL_LOFI -> doubleArrayOf(146.83, 174.61, 220.0, 261.63) // Dm7 warm
            MusicMood.NONE -> doubleArrayOf(0.0)
        }

        val pulseRateHz = when (mood) {
            MusicMood.SYNTH_PULSE -> 2.0
            MusicMood.AMBIENT_TECH -> 0.5
            MusicMood.CHILL_LOFI -> 1.0
            MusicMood.NONE -> 0.0
        }

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val chordIdx = ((t / 2.0).toInt()) % rootFreqs.size
            val f1 = rootFreqs[chordIdx]
            val f2 = f1 * 1.5
            val f3 = f1 * 2.0

            val envelope = 0.65 + 0.35 * sin(2.0 * PI * pulseRateHz * t)
            // Soft loop crossfade at edges so looping is click-free
            val fadeEdge = when {
                t < 0.08 -> t / 0.08
                t > durationSec - 0.08 -> (durationSec - t) / 0.08
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val pad = (
                0.50 * sin(2.0 * PI * f1 * t) +
                    0.30 * sin(2.0 * PI * f2 * t) +
                    0.20 * sin(2.0 * PI * f3 * t)
                ) * envelope * fadeEdge

            // Subtle background level (around -18dB) so creator voice stays dominant
            val sampleL = (pad * 3200.0).toInt().coerceIn(-32767, 32767).toShort()
            val sampleR = (pad * 0.96 * 3200.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2] = sampleL
            pcm[i * 2 + 1] = sampleR
        }

        FileOutputStream(file).use { fos ->
            val dataSize = pcm.size * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1) // AudioFormat PCM
                putShort(2) // Channels
                putInt(sampleRate)
                putInt(sampleRate * 4) // ByteRate
                putShort(4) // BlockAlign
                putShort(16) // BitsPerSample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            fos.write(header.array())
            val byteBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { byteBuf.putShort(it) }
            fos.write(byteBuf.array())
        }
    }

    /**
     * Creates clean, watermark-free intro/outro title cards using ONLY the creator's own text.
     */
    suspend fun createCleanTitleCardImage(
        context: Context,
        fileName: String,
        headline: String,
        subline: String,
        aspect: AspectRatioTarget,
        isOutro: Boolean
    ): Uri = withContext(Dispatchers.IO) {
        val w = aspect.width
        val h = aspect.height
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                if (isOutro) intArrayOf(Color.rgb(6, 12, 22), Color.rgb(12, 34, 48))
                else intArrayOf(Color.rgb(5, 7, 11), Color.rgb(8, 28, 42)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle cyan accent rule (purely geometric, zero branding/watermark)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 229, 255)
            strokeWidth = (h * 0.005f).coerceAtLeast(4f)
        }
        val barWidth = w * 0.24f
        canvas.drawLine(
            (w - barWidth) / 2f,
            h * 0.36f,
            (w + barWidth) / 2f,
            h * 0.36f,
            accentPaint
        )

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (w * 0.058f).coerceIn(38f, 88f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val layoutWidth = (w * 0.80f).toInt()
        val layout = StaticLayout.Builder.obtain(
            headline.ifBlank { if (isOutro) "Thanks for Watching" else "Highlights" },
            0,
            headline.ifBlank { if (isOutro) "Thanks for Watching" else "Highlights" }.length,
            titlePaint,
            layoutWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .build()

        canvas.save()
        canvas.translate((w - layoutWidth) / 2f, h * 0.42f)
        layout.draw(canvas)
        canvas.restore()

        if (subline.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 224, 242)
                textSize = (w * 0.028f).coerceIn(24f, 44f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(subline.take(64), w / 2f, h * 0.72f, subPaint)
        }

        val dir = File(context.cacheDir, "cards").apply { mkdirs() }
        val file = File(dir, "$fileName.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        Uri.fromFile(file)
    }

    fun getShareUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
