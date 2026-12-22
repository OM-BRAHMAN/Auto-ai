package com.example.social

import com.example.data.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LinkInspectionResult(
    val normalizedUrl: String,
    val sourceType: SourceType,
    val mediaId: String,
    val detectedTitle: String,
    val authorName: String,
    val directMediaDownloadAllowed: Boolean,
    val policyNotice: String
)

object SocialLinkAnalyzer {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val youtubeIdRegex = Regex(
        """(?:youtube\.com/(?:watch\?v=|shorts/|embed/)|youtu\.be/)([a-zA-Z0-9_\-]{11})"""
    )
    private val instagramCodeRegex = Regex(
        """instagram\.com/(?:reel|reels|p|tv)/([a-zA-Z0-9_\-]+)"""
    )

    suspend fun inspectAuthorizedLink(rawUrl: String): Result<LinkInspectionResult> =
        withContext(Dispatchers.IO) {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter a YouTube or Instagram link."))
            }

            val ytMatch = youtubeIdRegex.find(trimmed)
            if (ytMatch != null) {
                val videoId = ytMatch.groupValues[1]
                val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
                val oembed = fetchYouTubeOEmbed(canonicalUrl)
                return@withContext Result.success(
                    LinkInspectionResult(
                        normalizedUrl = canonicalUrl,
                        sourceType = SourceType.YOUTUBE_LINK,
                        mediaId = videoId,
                        detectedTitle = oembed.first.ifBlank { "YouTube Video ($videoId)" },
                        authorName = oembed.second,
                        directMediaDownloadAllowed = false,
                        policyNotice = "Authorized metadata imported. Direct stream downloading is blocked by YouTube terms and DRM protection—attach your original video file to render clean zero-watermark edits."
                    )
                )
            }

            val igMatch = instagramCodeRegex.find(trimmed)
            if (igMatch != null) {
                val shortcode = igMatch.groupValues[1]
                val canonicalUrl = "https://www.instagram.com/reel/$shortcode/"
                return@withContext Result.success(
                    LinkInspectionResult(
                        normalizedUrl = canonicalUrl,
                        sourceType = SourceType.INSTAGRAM_LINK,
                        mediaId = shortcode,
                        detectedTitle = "Instagram Reel ($shortcode)",
                        authorName = "",
                        directMediaDownloadAllowed = false,
                        policyNotice = "Instagram Reel reference detected. Direct media scraping or login-bypass downloading is prohibited—connect a Professional Instagram account via Meta OAuth or upload your original source file to edit."
                    )
                )
            }

            Result.failure(
                IllegalArgumentException("Unrecognized link. Provide a valid YouTube (watch/shorts/youtu.be) or Instagram (reel/p) URL.")
            )
        }

    private fun fetchYouTubeOEmbed(canonicalUrl: String): Pair<String, String> {
        return try {
            val encoded = URLEncoder.encode(canonicalUrl, "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return "" to ""
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return "" to ""
                val json = JSONObject(body)
                json.optString("title", "") to json.optString("author_name", "")
            }
        } catch (_: Exception) {
            "" to ""
        }
    }
}
