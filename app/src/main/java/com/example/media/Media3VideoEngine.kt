package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.AspectRatioTarget
import com.example.data.model.ColorPreset
import com.example.data.model.MusicMood
import com.example.data.model.SubtitleCue
import com.example.data.model.TrimSegment
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

data class VideoEditConfig(
    val projectId: String,
    val sourceUri: Uri,
    val targetAspect: AspectRatioTarget,
    val resolutionLabel: String = "1080P",
    val colorPreset: ColorPreset = ColorPreset.CINEMATIC_CYAN,
    val musicMood: MusicMood = MusicMood.AMBIENT_TECH,
    val removePauses: Boolean = true,
    val enableSubtitles: Boolean = true,
    val enableIntroOutro: Boolean = true,
    val enableAudioBoost: Boolean = true,
    val introTitle: String = "",
    val outroCta: String = "",
    val trimSegments: List<TrimSegment> = emptyList(),
    val subtitles: List<SubtitleCue> = emptyList()
)

sealed interface Media3RenderResult {
    data class Success(val outputFile: File, val fileSizeBytes: Long) : Media3RenderResult
    data class Failure(val message: String) : Media3RenderResult
}

data class StoryPartSpec(
    val partIndex: Int,
    val imageFile: File,
    val durationMs: Long = 10_000L,
    val subtitleText: String,
    val cameraMotion: String
)

sealed interface StoryRenderResult {
    data class Success(
        val fullVideoFile: File,
        val partClipFiles: List<File>,
        val totalDurationMs: Long
    ) : StoryRenderResult

    data class Failure(val message: String) : StoryRenderResult
}

@OptIn(UnstableApi::class)
class Media3VideoEngine(private val context: Context) {

    suspend fun exportCleanVideo(
        config: VideoEditConfig,
        onProgress: (Int) -> Unit
    ): Media3RenderResult {
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val ratioTag = config.targetAspect.name.lowercase()
        val outputFile = File(exportDir, "${config.projectId}_${ratioTag}_clean.mp4")
        if (outputFile.exists()) outputFile.delete()

        val introUri = if (config.enableIntroOutro && config.introTitle.isNotBlank()) {
            ProceduralAudioGenerator.createCleanTitleCardImage(
                context = context,
                fileName = "${config.projectId}_${ratioTag}_intro",
                headline = config.introTitle,
                subline = "",
                aspect = config.targetAspect,
                isOutro = false
            )
        } else null

        val outroUri = if (config.enableIntroOutro && config.outroCta.isNotBlank()) {
            ProceduralAudioGenerator.createCleanTitleCardImage(
                context = context,
                fileName = "${config.projectId}_${ratioTag}_outro",
                headline = config.outroCta,
                subline = "",
                aspect = config.targetAspect,
                isOutro = true
            )
        } else null

        val bgmUri = ProceduralAudioGenerator.getOrCreateLoopTrack(context, config.musicMood)

        val targetScale = when (config.resolutionLabel) {
            "720P" -> 0.6667f
            "4K" -> 1.5f
            else -> 1.0f
        }
        val targetW = ((config.targetAspect.width * targetScale).toInt() / 2) * 2
        val targetH = ((config.targetAspect.height * targetScale).toInt() / 2) * 2

        val videoEffects = buildList<Effect> {
            add(
                Presentation.createForWidthAndHeight(
                    targetW,
                    targetH,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
            when (config.colorPreset) {
                ColorPreset.CINEMATIC_CYAN -> {
                    add(Contrast(0.14f))
                    add(
                        RgbAdjustment.Builder()
                            .setRedScale(0.95f)
                            .setGreenScale(1.03f)
                            .setBlueScale(1.10f)
                            .build()
                    )
                    add(
                        HslAdjustment.Builder()
                            .adjustSaturation(10f)
                            .build()
                    )
                }
                ColorPreset.VIBRANT_CREATOR -> {
                    add(Contrast(0.18f))
                    add(
                        HslAdjustment.Builder()
                            .adjustSaturation(22f)
                            .adjustLightness(4f)
                            .build()
                    )
                }
                ColorPreset.STUDIO_CLEAN -> {
                    add(Contrast(0.08f))
                    add(
                        HslAdjustment.Builder()
                            .adjustSaturation(6f)
                            .adjustLightness(5f)
                            .build()
                    )
                }
                ColorPreset.NONE -> Unit
            }

            if (config.enableSubtitles && config.subtitles.isNotEmpty()) {
                val subtitleOffsetMs = if (introUri != null) 1800L else 0L
                val shiftedCues = config.subtitles.map {
                    it.copy(
                        startMs = it.startMs + subtitleOffsetMs,
                        endMs = it.endMs + subtitleOffsetMs
                    )
                }
                add(OverlayEffect(listOf(SubtitleBitmapOverlay(shiftedCues))))
            }
        }

        val audioProcessors = buildList<AudioProcessor> {
            if (config.enableAudioBoost) {
                val boostProcessor = ChannelMixingAudioProcessor()
                boostProcessor.putChannelMixingMatrix(
                    ChannelMixingMatrix.createForConstantGain(2, 2).scaleBy(1.18f)
                )
                add(boostProcessor)
            }
        }

        val clipEffects = Effects(audioProcessors, videoEffects)

        val mainItems = mutableListOf<EditedMediaItem>()
        if (introUri != null) {
            val introItem = MediaItem.Builder()
                .setUri(introUri)
                .setImageDurationMs(1800L)
                .build()
            mainItems.add(
                EditedMediaItem.Builder(introItem)
                    .setFrameRate(30)
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf(
                                Presentation.createForWidthAndHeight(
                                    targetW,
                                    targetH,
                                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                                )
                            )
                        )
                    )
                    .build()
            )
        }

        val activeSegments = if (config.removePauses && config.trimSegments.isNotEmpty()) {
            config.trimSegments
        } else {
            emptyList()
        }

        if (activeSegments.isNotEmpty()) {
            activeSegments.forEach { seg ->
                if (seg.endMs > seg.startMs + 250L) {
                    val clipped = MediaItem.Builder()
                        .setUri(config.sourceUri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(seg.startMs)
                                .setEndPositionMs(seg.endMs)
                                .build()
                        )
                        .build()
                    mainItems.add(
                        EditedMediaItem.Builder(clipped)
                            .setEffects(clipEffects)
                            .build()
                    )
                }
            }
        }

        if (mainItems.isEmpty() || (activeSegments.isEmpty() && mainItems.size == (if (introUri != null) 1 else 0))) {
            val fullItem = MediaItem.Builder().setUri(config.sourceUri).build()
            mainItems.add(
                EditedMediaItem.Builder(fullItem)
                    .setEffects(clipEffects)
                    .build()
            )
        }

        if (outroUri != null) {
            val outroItem = MediaItem.Builder()
                .setUri(outroUri)
                .setImageDurationMs(1800L)
                .build()
            mainItems.add(
                EditedMediaItem.Builder(outroItem)
                    .setFrameRate(30)
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf(
                                Presentation.createForWidthAndHeight(
                                    targetW,
                                    targetH,
                                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                                )
                            )
                        )
                    )
                    .build()
            )
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence.withAudioAndVideoFrom(mainItems))

        if (bgmUri != null) {
            val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(bgmUri)).build()
            val bgmSequence = EditedMediaItemSequence.withAudioFrom(listOf(bgmItem))
                .buildUpon()
                .setIsLooping(true)
                .build()
            sequences.add(bgmSequence)
        }

        val composition = Composition.Builder(sequences)
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()

        return withContext(Dispatchers.Main) {
            runTransformerAsync(composition, outputFile, onProgress)
        }
    }

    suspend fun renderStoryClipsAndStitch(
        projectId: String,
        parts: List<StoryPartSpec>,
        targetAspect: AspectRatioTarget,
        resolutionLabel: String,
        colorPreset: ColorPreset,
        musicMood: MusicMood,
        onPartCompleted: (Int, File) -> Unit,
        onProgress: (String, Int) -> Unit
    ): StoryRenderResult {
        if (parts.isEmpty()) {
            return StoryRenderResult.Failure("No story scenes provided.")
        }
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val ratioTag = targetAspect.name.lowercase()
        val bgmUri = ProceduralAudioGenerator.getOrCreateLoopTrack(context, musicMood)

        val targetScale = when (resolutionLabel) {
            "720P" -> 0.6667f
            "4K" -> 1.25f
            else -> 1.0f
        }
        val targetW = ((targetAspect.width * targetScale).toInt() / 2) * 2
        val targetH = ((targetAspect.height * targetScale).toInt() / 2) * 2

        fun buildColorEffects(): List<Effect> = buildList {
            add(
                Presentation.createForWidthAndHeight(
                    targetW,
                    targetH,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
            when (colorPreset) {
                ColorPreset.CINEMATIC_CYAN -> {
                    add(Contrast(0.14f))
                    add(
                        RgbAdjustment.Builder()
                            .setRedScale(0.95f)
                            .setGreenScale(1.03f)
                            .setBlueScale(1.10f)
                            .build()
                    )
                    add(HslAdjustment.Builder().adjustSaturation(8f).build())
                }
                ColorPreset.VIBRANT_CREATOR -> {
                    add(Contrast(0.18f))
                    add(HslAdjustment.Builder().adjustSaturation(20f).adjustLightness(4f).build())
                }
                ColorPreset.STUDIO_CLEAN -> {
                    add(Contrast(0.08f))
                    add(HslAdjustment.Builder().adjustSaturation(6f).build())
                }
                ColorPreset.NONE -> Unit
            }
        }

        // Export individual 10-second clips (all clips when <= 6 parts like 10s/1m, or first 6 key clips for 2m-10m)
        val individualClipLimit = parts.size.coerceAtMost(6)
        val partFiles = mutableListOf<File>()
        for (i in 0 until individualClipLimit) {
            val part = parts[i]
            val partFile = File(exportDir, "${projectId}_part_${part.partIndex}_10s.mp4")
            if (partFile.exists()) partFile.delete()

            val motionScale = when (part.cameraMotion) {
                "ZOOM_IN" -> 1.06f
                "ZOOM_OUT" -> 1.03f
                else -> 1.04f
            }
            val partEffects = buildList<Effect> {
                addAll(buildColorEffects())
                add(ScaleAndRotateTransformation.Builder().setScale(motionScale, motionScale).build())
                if (part.subtitleText.isNotBlank()) {
                    add(
                        OverlayEffect(
                            listOf(
                                SubtitleBitmapOverlay(
                                    listOf(SubtitleCue(300L, part.durationMs - 300L, part.subtitleText))
                                )
                            )
                        )
                    )
                }
            }
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(part.imageFile))
                .setImageDurationMs(part.durationMs)
                .build()
            val editedItem = EditedMediaItem.Builder(mediaItem)
                .setFrameRate(24)
                .setEffects(Effects(emptyList(), partEffects))
                .build()

            val sequences = mutableListOf<EditedMediaItemSequence>()
            sequences.add(EditedMediaItemSequence.withVideoFrom(listOf(editedItem)))
            if (bgmUri != null) {
                val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(bgmUri)).build()
                sequences.add(
                    EditedMediaItemSequence.withAudioFrom(listOf(bgmItem))
                        .buildUpon()
                        .setIsLooping(true)
                        .build()
                )
            }
            val clipComp = Composition.Builder(sequences)
                .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                .build()

            onProgress("Rendering 10s Clip ${i + 1}/$individualClipLimit...", 40 + ((i * 30) / individualClipLimit.coerceAtLeast(1)))
            val clipRes = withContext(Dispatchers.Main) {
                runTransformerAsync(clipComp, partFile) { _ -> }
            }
            if (clipRes is Media3RenderResult.Success) {
                partFiles.add(clipRes.outputFile)
                onPartCompleted(part.partIndex, clipRes.outputFile)
            }
        }

        // Render full seamlessly stitched MP4 combining all N x 10s parts with synced timeline subtitles
        val fullOutputFile = File(exportDir, "${projectId}_${ratioTag}_full_story_clean.mp4")
        if (fullOutputFile.exists()) fullOutputFile.delete()

        var cursorMs = 0L
        val timelineItems = mutableListOf<EditedMediaItem>()
        parts.forEach { part ->
            val cuesForPart = if (part.subtitleText.isNotBlank()) {
                listOf(SubtitleCue(300L, part.durationMs - 300L, part.subtitleText))
            } else emptyList()
            val motionScale = when (part.cameraMotion) {
                "ZOOM_IN" -> 1.07f
                "ZOOM_OUT" -> 1.03f
                else -> 1.05f
            }
            val sceneEffects = buildList<Effect> {
                addAll(buildColorEffects())
                add(ScaleAndRotateTransformation.Builder().setScale(motionScale, motionScale).build())
                if (cuesForPart.isNotEmpty()) {
                    add(OverlayEffect(listOf(SubtitleBitmapOverlay(cuesForPart))))
                }
            }
            val item = MediaItem.Builder()
                .setUri(Uri.fromFile(part.imageFile))
                .setImageDurationMs(part.durationMs)
                .build()
            timelineItems.add(
                EditedMediaItem.Builder(item)
                    .setFrameRate(24)
                    .setEffects(Effects(emptyList(), sceneEffects))
                    .build()
            )
            cursorMs += part.durationMs
        }

        val stitchSequences = mutableListOf<EditedMediaItemSequence>()
        stitchSequences.add(EditedMediaItemSequence.withVideoFrom(timelineItems))
        if (bgmUri != null) {
            val bgmItem = EditedMediaItem.Builder(MediaItem.fromUri(bgmUri)).build()
            stitchSequences.add(
                EditedMediaItemSequence.withAudioFrom(listOf(bgmItem))
                    .buildUpon()
                    .setIsLooping(true)
                    .build()
            )
        }
        val stitchComposition = Composition.Builder(stitchSequences)
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()

        onProgress("Attaching ${parts.size} x 10s clips into full clean MP4...", 75)
        val stitchRes = withContext(Dispatchers.Main) {
            runTransformerAsync(stitchComposition, fullOutputFile) { pct ->
                onProgress("Stitching full ${cursorMs / 1000}s video (zero watermark)...", 75 + ((pct * 22) / 100))
            }
        }
        return when (stitchRes) {
            is Media3RenderResult.Success -> StoryRenderResult.Success(
                fullVideoFile = stitchRes.outputFile,
                partClipFiles = partFiles,
                totalDurationMs = cursorMs
            )
            is Media3RenderResult.Failure -> StoryRenderResult.Failure(stitchRes.message)
        }
    }

    suspend fun stitchVideoClips(
        projectId: String,
        clipUris: List<Uri>,
        targetAspect: AspectRatioTarget,
        resolutionLabel: String = "1080P",
        colorPreset: ColorPreset = ColorPreset.STUDIO_CLEAN,
        onProgress: (Int) -> Unit
    ): Media3RenderResult {
        if (clipUris.isEmpty()) {
            return Media3RenderResult.Failure("Select at least one video clip to stitch.")
        }
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val ratioTag = targetAspect.name.lowercase()
        val outputFile = File(exportDir, "${projectId}_${ratioTag}_flow_stitched.mp4")
        if (outputFile.exists()) outputFile.delete()

        val targetScale = when (resolutionLabel) {
            "720P" -> 0.6667f
            "4K" -> 1.25f
            else -> 1.0f
        }
        val targetW = ((targetAspect.width * targetScale).toInt() / 2) * 2
        val targetH = ((targetAspect.height * targetScale).toInt() / 2) * 2

        val videoEffects = buildList<Effect> {
            add(
                Presentation.createForWidthAndHeight(
                    targetW,
                    targetH,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
            if (colorPreset == ColorPreset.CINEMATIC_CYAN) {
                add(Contrast(0.10f))
            }
        }
        val effects = Effects(emptyList(), videoEffects)
        val editedItems = clipUris.map { uri ->
            EditedMediaItem.Builder(MediaItem.fromUri(uri))
                .setEffects(effects)
                .build()
        }
        val sequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
        val composition = Composition.Builder(listOf(sequence))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()

        return withContext(Dispatchers.Main) {
            runTransformerAsync(composition, outputFile, onProgress)
        }
    }

    private suspend fun runTransformerAsync(
        composition: Composition,
        outputFile: File,
        onProgress: (Int) -> Unit
    ): Media3RenderResult = suspendCancellableCoroutine { cont ->
        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var isFinished = false

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (isFinished) return
                isFinished = true
                onProgress(100)
                cont.safeResume(
                    Media3RenderResult.Success(
                        outputFile = outputFile,
                        fileSizeBytes = outputFile.length()
                    )
                )
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                if (isFinished) return
                isFinished = true
                cont.safeResume(
                    Media3RenderResult.Failure(
                        exportException.localizedMessage ?: "Media3 export failed (${exportException.errorCodeName})"
                    )
                )
            }
        }

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(listener)
            .build()

        val progressRunnable = object : Runnable {
            override fun run() {
                if (isFinished) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED && !isFinished) {
                    mainHandler.postDelayed(this, 300L)
                }
            }
        }

        cont.invokeOnCancellation {
            isFinished = true
            mainHandler.removeCallbacks(progressRunnable)
            mainHandler.post { transformer.cancel() }
        }

        try {
            transformer.start(composition, outputFile.absolutePath)
            mainHandler.post(progressRunnable)
        } catch (e: Exception) {
            isFinished = true
            cont.safeResume(Media3RenderResult.Failure(e.localizedMessage ?: "Unable to start Media3 Transformer"))
        }
    }

    private fun <T> CancellableContinuation<T>.safeResume(value: T) {
        if (isActive) resume(value)
    }
}

/**
 * Pure synchronized subtitle overlay with ZERO watermarks, logos, or application branding.
 */
@OptIn(UnstableApi::class)
private class SubtitleBitmapOverlay(
    private val cues: List<SubtitleCue>
) : BitmapOverlay() {

    private var videoWidth = 1080
    private var videoHeight = 1920
    private var lastCueText: String? = null
    private var cachedBitmap: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

    private val overlaySettings = StaticOverlaySettings.Builder()
        .setOverlayFrameAnchor(0f, 0f)
        .setBackgroundFrameAnchor(0f, -0.74f)
        .build()

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        videoWidth = videoSize.width.coerceAtLeast(360)
        videoHeight = videoSize.height.coerceAtLeast(360)
        lastCueText = null
    }

    override fun getOverlaySettings(presentationTimeUs: Long): StaticOverlaySettings = overlaySettings

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1000L
        val activeText = cues.firstOrNull { timeMs in it.startMs..it.endMs }?.text.orEmpty()
        if (activeText == lastCueText) {
            return cachedBitmap
        }
        lastCueText = activeText
        if (activeText.isBlank()) {
            cachedBitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            return cachedBitmap
        }

        val maxW = (videoWidth * 0.84f).toInt().coerceAtLeast(240)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (videoWidth * 0.040f).coerceIn(24f, 54f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(200, 0, 0, 0))
        }
        val layout = StaticLayout.Builder.obtain(activeText, 0, activeText.length, textPaint, maxW - 36)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()

        val bmpW = (layout.width + 40).coerceAtLeast(120)
        val bmpH = (layout.height + 28).coerceAtLeast(56)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 8, 12, 20)
        }
        canvas.drawRoundRect(RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat()), 18f, 18f, bgPaint)
        canvas.save()
        canvas.translate(20f, 14f)
        layout.draw(canvas)
        canvas.restore()

        cachedBitmap = bmp
        return cachedBitmap
    }
}
