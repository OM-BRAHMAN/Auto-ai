package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AspectRatioTarget
import com.example.data.model.ColorPreset
import com.example.data.model.MusicMood
import com.example.data.model.SubtitleCue
import com.example.data.model.TrimSegment
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiFullStudioPlan(
    val editSummary: String,
    val colorPreset: ColorPreset,
    val musicMood: MusicMood,
    val introTitle: String,
    val outroCallToAction: String,
    val trimSegments: List<TrimSegment>,
    val subtitles: List<SubtitleCue>,
    val ytTitle: String,
    val ytDescription: String,
    val ytTags: List<String>,
    val ytHashtags: List<String>,
    val ytChapters: String,
    val ytPinnedComment: String,
    val igCaption: String,
    val igHashtags: List<String>,
    val igShortDesc: String,
    val igCoverText: String,
    val igEngagementCaption: String
)

enum class StoryDurationPreset(val label: String, val shortLabel: String, val totalSeconds: Int) {
    SEC_10("10 sec", "10s", 10),
    MIN_1("1 min", "1m", 60),
    MIN_2("2 min", "2m", 120),
    MIN_5("5 min", "5m", 300),
    MIN_10("10 min (Max)", "10m", 600);

    val clipCount: Int get() = (totalSeconds / 10).coerceAtLeast(1)
}

data class StorySceneClipPlan(
    val partIndex: Int,
    val durationSec: Int = 10,
    val visualPrompt: String,
    val narrationSubtitle: String,
    val cameraMotion: String
)

data class AiStoryProductionPlan(
    val title: String,
    val characterName: String,
    val characterSheetPrompt: String,
    val characterSummary: String,
    val colorPreset: ColorPreset,
    val musicMood: MusicMood,
    val ytTitle: String,
    val ytDescription: String,
    val ytTags: List<String>,
    val ytHashtags: List<String>,
    val ytChapters: String,
    val igCaption: String,
    val igHashtags: List<String>,
    val thumbnailHeadline: String,
    val thumbnailPrompt: String,
    val scenes: List<StorySceneClipPlan>
)

class GeminiStudioService {

    companion object {
        private const val TAG = "GeminiStudioService"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_TIMEOUT_MS = 60_000L

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val studioPlanSchema = Schema.obj(
        properties = mapOf(
            "editSummary" to Schema.string(description = "Concise summary of scenes, cuts, and enhancements"),
            "colorPreset" to Schema.enumeration(
                values = listOf("CINEMATIC_CYAN", "VIBRANT_CREATOR", "STUDIO_CLEAN"),
                description = "Recommended color grade preset"
            ),
            "musicMood" to Schema.enumeration(
                values = listOf("SYNTH_PULSE", "AMBIENT_TECH", "CHILL_LOFI", "NONE"),
                description = "Recommended copyright-safe background music mood"
            ),
            "introTitle" to Schema.string(description = "Short punchy opening card headline (3-7 words)"),
            "outroCallToAction" to Schema.string(description = "Short closing CTA card text (3-8 words)"),
            "trimSegments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Segment start in milliseconds"),
                        "endMs" to Schema.integer(description = "Segment end in milliseconds"),
                        "label" to Schema.string(description = "Scene highlight label")
                    )
                ),
                description = "Keep-segments with dead pauses removed"
            ),
            "subtitles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Cue start ms"),
                        "endMs" to Schema.integer(description = "Cue end ms"),
                        "text" to Schema.string(description = "Short synced subtitle line")
                    )
                ),
                description = "Synchronized subtitle cues across the video"
            ),
            "ytTitle" to Schema.string(description = "SEO-optimized YouTube title under 90 chars"),
            "ytDescription" to Schema.string(description = "Truthful YouTube description with value hook"),
            "ytTags" to Schema.array(items = Schema.string(), description = "10-15 YouTube SEO tags"),
            "ytHashtags" to Schema.array(items = Schema.string(), description = "3-6 YouTube hashtags starting with #"),
            "ytChapters" to Schema.string(description = "Timestamped YouTube chapters e.g. 00:00 Intro"),
            "ytPinnedComment" to Schema.string(description = "Engaging pinned comment question"),
            "igCaption" to Schema.string(description = "Engaging Instagram Reel caption"),
            "igHashtags" to Schema.array(items = Schema.string(), description = "8-15 relevant Instagram hashtags starting with #"),
            "igShortDesc" to Schema.string(description = "Short Instagram Reel summary"),
            "igCoverText" to Schema.string(description = "Bold 2-5 word Reel cover overlay text"),
            "igEngagementCaption" to Schema.string(description = "Follow-up engagement hook CTA")
        )
    )

    private fun planConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = studioPlanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = planConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = planConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val storyMasterSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short compelling story title"),
            "characterName" to Schema.string(description = "Main character name"),
            "characterSheetPrompt" to Schema.string(description = "Detailed visual character reference prompt: face, age, outfit, lighting, cinematic style, no text"),
            "characterSummary" to Schema.string(description = "1-2 sentence character arc description"),
            "colorPreset" to Schema.enumeration(
                values = listOf("CINEMATIC_CYAN", "VIBRANT_CREATOR", "STUDIO_CLEAN")
            ),
            "musicMood" to Schema.enumeration(
                values = listOf("SYNTH_PULSE", "AMBIENT_TECH", "CHILL_LOFI")
            ),
            "ytTitle" to Schema.string(description = "SEO YouTube title under 90 chars"),
            "ytDescription" to Schema.string(description = "Engaging YouTube story description"),
            "ytTags" to Schema.array(items = Schema.string(), description = "10 YouTube tags"),
            "ytHashtags" to Schema.array(items = Schema.string(), description = "4 YouTube hashtags starting with #"),
            "igCaption" to Schema.string(description = "Emotional Instagram Reel caption"),
            "igHashtags" to Schema.array(items = Schema.string(), description = "8 Instagram hashtags starting with #"),
            "thumbnailHeadline" to Schema.string(description = "Bold 2-4 word thumbnail hook text"),
            "thumbnailPrompt" to Schema.string(description = "Dramatic thumbnail artwork prompt featuring the character, no text"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "partIndex" to Schema.integer(description = "1-based 10-second scene index"),
                        "visualPrompt" to Schema.string(description = "Detailed visual shot prompt referencing the main character, no text or watermarks"),
                        "narrationSubtitle" to Schema.string(description = "Short emotional dialogue or narration line for this 10s part (<= 14 words)"),
                        "cameraMotion" to Schema.enumeration(values = listOf("ZOOM_IN", "ZOOM_OUT", "PAN_LEFT", "PAN_RIGHT"))
                    )
                ),
                description = "Sequential 10-second story scenes"
            )
        )
    )

    private fun storyMasterConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyMasterSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryStoryMasterModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = storyMasterConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStoryMasterModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = storyMasterConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val sceneBatchSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "partIndex" to Schema.integer(),
                        "visualPrompt" to Schema.string(),
                        "narrationSubtitle" to Schema.string(),
                        "cameraMotion" to Schema.enumeration(values = listOf("ZOOM_IN", "ZOOM_OUT", "PAN_LEFT", "PAN_RIGHT"))
                    )
                )
            )
        )
    )

    private fun sceneBatchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = sceneBatchSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySceneBatchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = sceneBatchConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSceneBatchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = sceneBatchConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val thumbnail16x9Model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val reelCover9x16Model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.PORTRAIT_9x16)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    suspend fun analyzeVideoAndGeneratePlan(
        projectTitle: String,
        sourceTypeLabel: String,
        durationMs: Long,
        width: Long,
        height: Long,
        sampledFrames: List<Pair<Long, Bitmap>>,
        creatorGoalNote: String = ""
    ): Result<AiFullStudioPlan> {
        val safeDuration = durationMs.coerceAtLeast(4000L)
        val promptContent = content {
            sampledFrames.take(6).forEach { (timeMs, bitmap) ->
                text("Frame at ${timeMs}ms:")
                image(bitmap)
            }
            text(
                """
                You are an autonomous AI video editor, SEO copywriter, and social media strategist.
                Analyze these sampled frames and metadata for a creator's video:
                - Project Title: $projectTitle
                - Source: $sourceTypeLabel
                - Duration: ${safeDuration}ms (${safeDuration / 1000}s)
                - Resolution: ${width}x${height}
                - Extra Goal: ${creatorGoalNote.ifBlank { "Maximize retention for YouTube & Instagram Reels" }}

                Produce a complete, truthful, non-clickbait edit and publishing plan:
                1. trimSegments: 1 to 4 continuous highlight windows inside 0..${safeDuration}ms that remove dead pauses while preserving core action.
                2. subtitles: 3 to 8 concise synced caption cues matching the visual progression inside 0..${safeDuration}ms.
                3. Recommend colorPreset, musicMood, introTitle, outroCallToAction.
                4. Write full YouTube metadata (ytTitle, ytDescription, ytTags, ytHashtags, ytChapters, ytPinnedComment).
                5. Write full Instagram Reel metadata (igCaption, igHashtags, igShortDesc, igCoverText, igEngagementCaption).
                """.trimIndent()
            )
        }

        return try {
            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) {
                        buffer.append(text)
                    }
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty editing plan."))
            }
            Result.success(parsePlanJson(rawJson, safeDuration, projectTitle))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analysis timed out after failover", e)
            Result.failure(Exception("AI video analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI video analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateCoverArtwork(
        prompt: String,
        targetAspect: AspectRatioTarget,
        referenceFrame: Bitmap? = null
    ): Result<Bitmap> {
        val model = when (targetAspect) {
            AspectRatioTarget.REELS_9_16 -> reelCover9x16Model
            else -> thumbnail16x9Model
        }
        val fullPrompt = "$prompt. High-contrast professional creator thumbnail composition, clean focal subject, dramatic studio lighting, NO text, NO watermarks, NO logos."
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = if (referenceFrame != null) {
                    model.generateContent(
                        content {
                            image(referenceFrame)
                            text("Reimagine this scene as a studio thumbnail background: $fullPrompt")
                        }
                    )
                } else {
                    model.generateContent(fullPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("No image was returned by Nano Banana model."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cover generation timed out after 60s", e)
            Result.failure(Exception("Thumbnail generation timed out after 60 seconds."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Cover generation quota exceeded", e)
            Result.failure(Exception("Rate limit or Blaze quota exceeded for image generation."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cover generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateStoryProductionPlan(
        userPrompt: String,
        duration: StoryDurationPreset,
        aspectRatio: AspectRatioTarget
    ): Result<AiStoryProductionPlan> {
        val totalClips = duration.clipCount
        val initialBatchCount = totalClips.coerceAtMost(12)
        val masterPrompt = """
            You are an autonomous film director and YouTube/Instagram story producer.
            Creator Request: "$userPrompt"
            Target Format: ${aspectRatio.ratioLabel} (${aspectRatio.width}x${aspectRatio.height})
            Total Video Duration: ${duration.totalSeconds} seconds ($totalClips sequential 10-second clips).

            Step 1: Design a consistent protagonist character (characterName, characterSheetPrompt, characterSummary).
            Step 2: Write compelling YouTube & Instagram SEO metadata and thumbnail prompt (matching the language/mood of the request, e.g. Hindi/Hinglish or English).
            Step 3: Write the first $initialBatchCount sequential 10-second scenes (partIndex 1 to $initialBatchCount) that tell the opening/full arc cleanly. Keep narrationSubtitle emotional, concise (<= 14 words), and directly matched to the 10-second beat. Never include watermarks or text in visualPrompt.
        """.trimIndent()

        return try {
            val rawMaster = runWithFallback(primaryStoryMasterModel, fallbackStoryMasterModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(masterPrompt).collect { chunk ->
                    chunk.text?.let { buf.append(it) }
                }
                buf.toString()
            }
            if (rawMaster.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty story plan."))
            }

            val json = JSONObject(rawMaster)
            val characterName = json.optString("characterName", "Aarav").ifBlank { "Aarav" }
            val characterSheetPrompt = json.optString("characterSheetPrompt", userPrompt)
            val collectedScenes = parseSceneList(json.optJSONArray("scenes"), startOffset = 1, maxCount = initialBatchCount)
                .toMutableList()

            // Expand remaining 10-second parts in clean batches of 12 for 2m / 5m / 10m videos
            while (collectedScenes.size < totalClips) {
                val startPart = collectedScenes.size + 1
                val endPart = (startPart + 11).coerceAtMost(totalClips)
                val lastContext = collectedScenes.lastOrNull()?.narrationSubtitle.orEmpty()
                val batchPrompt = """
                    Continue the story "$userPrompt" featuring character $characterName ($characterSheetPrompt).
                    Previous beat ended with: "$lastContext"
                    Generate parts $startPart through $endPart (each exactly 10 seconds) out of $totalClips total parts.
                    Make part $totalClips a powerful emotional climax/ending if endPart == $totalClips.
                """.trimIndent()
                val rawBatch = runWithFallback(primarySceneBatchModel, fallbackSceneBatchModel) { model ->
                    val buf = StringBuilder()
                    model.generateContentStream(batchPrompt).collect { chunk ->
                        chunk.text?.let { buf.append(it) }
                    }
                    buf.toString()
                }
                val batchJson = JSONObject(rawBatch)
                val more = parseSceneList(batchJson.optJSONArray("scenes"), startOffset = startPart, maxCount = (endPart - startPart + 1))
                if (more.isEmpty()) break
                collectedScenes.addAll(more)
            }

            // Guarantee exact clip count = totalClips
            while (collectedScenes.size < totalClips) {
                val idx = collectedScenes.size + 1
                val template = collectedScenes.lastOrNull()
                collectedScenes.add(
                    StorySceneClipPlan(
                        partIndex = idx,
                        durationSec = 10,
                        visualPrompt = template?.visualPrompt ?: characterSheetPrompt,
                        narrationSubtitle = template?.narrationSubtitle ?: "...",
                        cameraMotion = listOf("ZOOM_IN", "PAN_LEFT", "ZOOM_OUT", "PAN_RIGHT")[idx % 4]
                    )
                )
            }

            val finalScenes = collectedScenes.take(totalClips).mapIndexed { i, scene ->
                scene.copy(partIndex = i + 1)
            }

            val chapters = buildString {
                finalScenes.filterIndexed { i, _ -> i == 0 || i % 3 == 0 }.forEach { sc ->
                    val sec = (sc.partIndex - 1) * 10
                    append(String.format("%02d:%02d Part %d - %s\n", sec / 60, sec % 60, sc.partIndex, sc.narrationSubtitle.take(32)))
                }
            }.trim()

            fun extractStrings(key: String, max: Int): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }.take(max)
            }

            Result.success(
                AiStoryProductionPlan(
                    title = json.optString("title", userPrompt.take(50)).ifBlank { "AI Story" }.take(100),
                    characterName = characterName,
                    characterSheetPrompt = characterSheetPrompt,
                    characterSummary = json.optString("characterSummary", ""),
                    colorPreset = ColorPreset.fromRaw(json.optString("colorPreset", "CINEMATIC_CYAN")),
                    musicMood = MusicMood.fromRaw(json.optString("musicMood", "CHILL_LOFI")),
                    ytTitle = json.optString("ytTitle", userPrompt.take(80)).take(100),
                    ytDescription = json.optString("ytDescription", userPrompt).take(5000),
                    ytTags = extractStrings("ytTags", 20),
                    ytHashtags = extractStrings("ytHashtags", 10),
                    ytChapters = chapters,
                    igCaption = json.optString("igCaption", userPrompt).take(2200),
                    igHashtags = extractStrings("igHashtags", 20),
                    thumbnailHeadline = json.optString("thumbnailHeadline", "MUST WATCH").take(40),
                    thumbnailPrompt = json.optString("thumbnailPrompt", characterSheetPrompt),
                    scenes = finalScenes
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Story planning timed out", e)
            Result.failure(Exception("Story planning timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Story planning failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateCharacterSheet(
        characterPrompt: String,
        aspect: AspectRatioTarget
    ): Result<Bitmap> {
        return generateCoverArtwork(
            prompt = "Character design reference sheet, clear front-3/4 cinematic portrait, consistent face and outfit: $characterPrompt",
            targetAspect = aspect,
            referenceFrame = null
        )
    }

    suspend fun generateSceneKeyframe(
        scenePrompt: String,
        characterReference: Bitmap?,
        aspect: AspectRatioTarget
    ): Result<Bitmap> {
        val model = when (aspect) {
            AspectRatioTarget.REELS_9_16 -> reelCover9x16Model
            else -> thumbnail16x9Model
        }
        val cleanPrompt = "Cinematic film still preserving the exact character appearance from reference image. $scenePrompt. High production film lighting, NO text, NO captions, NO watermarks, NO logos."
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = if (characterReference != null) {
                    model.generateContent(
                        content {
                            image(characterReference)
                            text(cleanPrompt)
                        }
                    )
                } else {
                    model.generateContent(cleanPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("Nano Banana returned no frame for scene."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scene frame generation failed", e)
            Result.failure(e)
        }
    }

    private fun parseSceneList(
        arr: org.json.JSONArray?,
        startOffset: Int,
        maxCount: Int
    ): List<StorySceneClipPlan> {
        if (arr == null) return emptyList()
        val list = mutableListOf<StorySceneClipPlan>()
        for (i in 0 until arr.length().coerceAtMost(maxCount)) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                StorySceneClipPlan(
                    partIndex = obj.optInt("partIndex", startOffset + i),
                    durationSec = 10,
                    visualPrompt = obj.optString("visualPrompt", "Emotional cinematic scene"),
                    narrationSubtitle = obj.optString("narrationSubtitle", "").take(140),
                    cameraMotion = obj.optString("cameraMotion", "ZOOM_IN")
                )
            )
        }
        return list
    }

    private fun parsePlanJson(rawJson: String, durationMs: Long, fallbackTitle: String): AiFullStudioPlan {
        val json = JSONObject(rawJson)

        val trimArray = json.optJSONArray("trimSegments")
        val trims = mutableListOf<TrimSegment>()
        if (trimArray != null) {
            for (i in 0 until trimArray.length()) {
                val obj = trimArray.optJSONObject(i) ?: continue
                val start = obj.optLong("startMs", 0L).coerceIn(0L, durationMs - 500L)
                val end = obj.optLong("endMs", durationMs).coerceIn(start + 400L, durationMs)
                trims.add(
                    TrimSegment(
                        startMs = start,
                        endMs = end,
                        label = obj.optString("label", "Scene ${i + 1}").take(60)
                    )
                )
            }
        }
        if (trims.isEmpty()) {
            trims.add(TrimSegment(0L, durationMs, "Main Highlight"))
        }

        val subArray = json.optJSONArray("subtitles")
        val cues = mutableListOf<SubtitleCue>()
        if (subArray != null) {
            for (i in 0 until subArray.length()) {
                val obj = subArray.optJSONObject(i) ?: continue
                val start = obj.optLong("startMs", 0L).coerceIn(0L, durationMs)
                val end = obj.optLong("endMs", (start + 2200L).coerceAtMost(durationMs))
                    .coerceAtLeast(start + 400L)
                val text = obj.optString("text", "").trim().take(120)
                if (text.isNotBlank()) {
                    cues.add(SubtitleCue(start, end, text))
                }
            }
        }

        fun extractList(key: String, max: Int): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length())
                .mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
                .take(max)
        }

        return AiFullStudioPlan(
            editSummary = json.optString("editSummary", "AI analyzed keyframes and prepared clean cuts.")
                .take(2000),
            colorPreset = ColorPreset.fromRaw(json.optString("colorPreset", "CINEMATIC_CYAN")),
            musicMood = MusicMood.fromRaw(json.optString("musicMood", "AMBIENT_TECH")),
            introTitle = json.optString("introTitle", fallbackTitle).take(120),
            outroCallToAction = json.optString("outroCallToAction", "Subscribe for More").take(120),
            trimSegments = trims,
            subtitles = cues,
            ytTitle = json.optString("ytTitle", fallbackTitle).take(120),
            ytDescription = json.optString("ytDescription", "").take(5000),
            ytTags = extractList("ytTags", 25),
            ytHashtags = extractList("ytHashtags", 20),
            ytChapters = json.optString("ytChapters", "00:00 Highlights").take(3000),
            ytPinnedComment = json.optString("ytPinnedComment", "What part stood out most to you?").take(1000),
            igCaption = json.optString("igCaption", "").take(2200),
            igHashtags = extractList("igHashtags", 30),
            igShortDesc = json.optString("igShortDesc", "").take(500),
            igCoverText = json.optString("igCoverText", fallbackTitle.take(24)).take(100),
            igEngagementCaption = json.optString("igEngagementCaption", "Save this for later!").take(500)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T =
        runWithFallback(primaryPlanModel, fallbackPlanModel, block)

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
