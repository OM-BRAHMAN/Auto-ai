package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class SourceType {
    UPLOAD,
    YOUTUBE_LINK,
    INSTAGRAM_LINK;

    companion object {
        fun fromRaw(raw: String): SourceType =
            entries.firstOrNull { it.name == raw } ?: UPLOAD
    }
}

enum class ProjectStatus {
    IMPORTED,
    ANALYZING,
    EDITED,
    READY_TO_PUBLISH,
    PUBLISHED,
    FAILED;

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: IMPORTED
    }
}

enum class ColorPreset(val label: String) {
    CINEMATIC_CYAN("Cinematic Cyan"),
    VIBRANT_CREATOR("Vibrant Creator"),
    STUDIO_CLEAN("Studio Clean"),
    NONE("Original Grade");

    companion object {
        fun fromRaw(raw: String): ColorPreset =
            entries.firstOrNull { it.name == raw } ?: CINEMATIC_CYAN
    }
}

enum class MusicMood(val label: String) {
    SYNTH_PULSE("Synth Pulse"),
    AMBIENT_TECH("Ambient Tech"),
    CHILL_LOFI("Chill Lo-Fi"),
    NONE("No Music");

    companion object {
        fun fromRaw(raw: String): MusicMood =
            entries.firstOrNull { it.name == raw } ?: AMBIENT_TECH
    }
}

enum class AspectRatioTarget(val ratioLabel: String, val width: Int, val height: Int) {
    YOUTUBE_16_9("16:9", 1920, 1080),
    REELS_9_16("9:16", 1080, 1920),
    SQUARE_1_1("1:1", 1080, 1080)
}

enum class PublishPlatform {
    YOUTUBE,
    INSTAGRAM;

    companion object {
        fun fromRaw(raw: String): PublishPlatform =
            entries.firstOrNull { it.name == raw } ?: YOUTUBE
    }
}

enum class PublishPrivacy(val label: String) {
    PUBLIC("Public"),
    UNLISTED("Unlisted"),
    PRIVATE("Private"),
    REELS_FEED("Reels Feed");

    companion object {
        fun fromRaw(raw: String): PublishPrivacy =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

enum class PublishStatus {
    SCHEDULED,
    APPROVED,
    PUBLISHING,
    PUBLISHED,
    EXPORTED_FALLBACK,
    FAILED;

    companion object {
        fun fromRaw(raw: String): PublishStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AccountType {
    YOUTUBE_CHANNEL,
    IG_BUSINESS,
    IG_CREATOR,
    IG_PERSONAL_UNSUPPORTED;

    companion object {
        fun fromRaw(raw: String): AccountType =
            entries.firstOrNull { it.name == raw } ?: YOUTUBE_CHANNEL
    }
}

enum class ConnectionState {
    CONNECTED,
    OAUTH_UNCONFIGURED,
    UNSUPPORTED_ACCOUNT,
    DISCONNECTED;

    companion object {
        fun fromRaw(raw: String): ConnectionState =
            entries.firstOrNull { it.name == raw } ?: OAUTH_UNCONFIGURED
    }
}

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class TrimSegment(
    val startMs: Long,
    val endMs: Long,
    val label: String
)

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceType: String = SourceType.UPLOAD.name,
    val sourceUriOrUrl: String = "",
    val durationMs: Long = 0L,
    val sourceWidth: Long = 0L,
    val sourceHeight: Long = 0L,
    val status: String = ProjectStatus.IMPORTED.name,
    val editSummary: String = "",
    val colorPreset: String = ColorPreset.CINEMATIC_CYAN.name,
    val musicMood: String = MusicMood.AMBIENT_TECH.name,
    val removePauses: Boolean = true,
    val enableSubtitles: Boolean = true,
    val enableIntroOutro: Boolean = true,
    val enableAudioBoost: Boolean = true,
    val introTitle: String = "",
    val outroCallToAction: String = "",
    val export16x9Path: String = "",
    val export9x16Path: String = "",
    val export1x1Path: String = "",
    val thumbnailPath: String = "",
    val reelCoverPath: String = "",
    val ytTitle: String = "",
    val ytDescription: String = "",
    val ytTags: List<String> = emptyList(),
    val ytHashtags: List<String> = emptyList(),
    val ytChapters: String = "",
    val ytPinnedComment: String = "",
    val igCaption: String = "",
    val igHashtags: List<String> = emptyList(),
    val igShortDesc: String = "",
    val igCoverText: String = "",
    val igEngagementCaption: String = "",
    val subtitlesJson: String = "[]",
    val trimSegmentsJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSubtitles(): List<SubtitleCue> = parseSubtitlesJson(subtitlesJson)
    fun parsedTrimSegments(): List<TrimSegment> = parseTrimSegmentsJson(trimSegmentsJson)
}

@Keep
@IgnoreExtraProperties
data class ScheduledPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val platform: String = PublishPlatform.YOUTUBE.name,
    val privacyStatus: String = PublishPrivacy.PUBLIC.name,
    val scheduledForEpochMs: Long = 0L,
    val publishStatus: String = PublishStatus.SCHEDULED.name,
    val remoteMediaId: String = "",
    val remoteUrl: String = "",
    val statusDetail: String = "",
    val approvedByCreator: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConnectedAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = PublishPlatform.YOUTUBE.name,
    val handle: String = "",
    val accountType: String = AccountType.YOUTUBE_CHANNEL.name,
    val connectionState: String = ConnectionState.OAUTH_UNCONFIGURED.name,
    val capabilityNote: String = "",
    val subscribersOrFollowers: Long = 0L,
    val totalViews: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreatorPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val defaultExportResolution: String = "1080P",
    val defaultMusicMood: String = MusicMood.AMBIENT_TECH.name,
    val autoGenerateSubtitles: Boolean = true,
    val autoGenerateThumbnails: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun parseSubtitlesJson(raw: String): List<SubtitleCue> {
    if (raw.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            SubtitleCue(
                startMs = obj.optLong("startMs", 0L).coerceAtLeast(0L),
                endMs = obj.optLong("endMs", 1500L).coerceAtLeast(100L),
                text = obj.optString("text", "").trim()
            )
        }.filter { it.text.isNotBlank() }
    } catch (_: Exception) {
        emptyList()
    }
}

fun encodeSubtitlesJson(cues: List<SubtitleCue>): String {
    val arr = JSONArray()
    cues.forEach { cue ->
        arr.put(
            JSONObject().apply {
                put("startMs", cue.startMs)
                put("endMs", cue.endMs)
                put("text", cue.text.take(160))
            }
        )
    }
    return arr.toString().take(12000)
}

fun parseTrimSegmentsJson(raw: String): List<TrimSegment> {
    if (raw.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val start = obj.optLong("startMs", 0L).coerceAtLeast(0L)
            val end = obj.optLong("endMs", start + 1000L).coerceAtLeast(start + 100L)
            TrimSegment(
                startMs = start,
                endMs = end,
                label = obj.optString("label", "Highlight").take(60)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun encodeTrimSegmentsJson(segments: List<TrimSegment>): String {
    val arr = JSONArray()
    segments.forEach { seg ->
        arr.put(
            JSONObject().apply {
                put("startMs", seg.startMs)
                put("endMs", seg.endMs)
                put("label", seg.label.take(60))
            }
        )
    }
    return arr.toString().take(8000)
}
