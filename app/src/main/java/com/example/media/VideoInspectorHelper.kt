package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VideoMetadataSummary(
    val displayName: String,
    val durationMs: Long,
    val width: Long,
    val height: Long,
    val sampledFrames: List<Pair<Long, Bitmap>>
)

object VideoInspectorHelper {

    suspend fun inspectVideo(
        context: Context,
        uri: Uri,
        frameSampleCount: Int = 6
    ): VideoMetadataSummary = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 1920L
        var height = 1080L
        val frames = mutableListOf<Pair<Long, Bitmap>>()

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L) ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toLongOrNull()
                ?.coerceAtLeast(1L) ?: 1920L
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toLongOrNull()
                ?.coerceAtLeast(1L) ?: 1080L

            if (durationMs > 0L && frameSampleCount > 0) {
                val count = frameSampleCount.coerceIn(1, 8)
                for (i in 0 until count) {
                    val fraction = (i + 0.5) / count.toDouble()
                    val timeMs = (durationMs * fraction).toLong()
                    val rawFrame = retriever.getFrameAtTime(
                        timeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (rawFrame != null) {
                        val scaled = scaleBitmapDown(rawFrame, maxDim = 512)
                        if (scaled !== rawFrame) rawFrame.recycle()
                        frames.add(timeMs to scaled)
                    }
                }
            }
        } catch (_: Exception) {
            // Leave defaults; caller handles zero duration or empty frame samples gracefully
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        VideoMetadataSummary(
            displayName = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            sampledFrames = frames
        )
    }

    private fun scaleBitmapDown(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Creator Video" }
            ?: "Creator Video"
    }
}
