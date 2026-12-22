package com.example.social

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import com.example.R
import com.example.data.model.PublishPrivacy
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class YouTubeChannelInfo(
    val channelId: String,
    val title: String,
    val customHandle: String,
    val subscriberCount: Long,
    val viewCount: Long,
    val videoCount: Long
)

data class YouTubeUploadResult(
    val videoId: String,
    val watchUrl: String,
    val thumbnailUploaded: Boolean
)

sealed interface YouTubeAuthStepResult {
    data class Connected(val channel: YouTubeChannelInfo) : YouTubeAuthStepResult
    data class NeedsUserConsent(val intentSender: IntentSender) : YouTubeAuthStepResult
    data class Error(val message: String, val cancelled: Boolean = false) : YouTubeAuthStepResult
}

class YouTubePublisher(
    private val context: Context,
    private val tokenStore: OAuthTokenStore
) {
    companion object {
        const val REDIRECT_URI = "omvideomanager://oauth2redirect"
        private const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
        private const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
        private const val CHANNELS_ENDPOINT = "https://www.googleapis.com/youtube/v3/channels"
        private const val UPLOAD_VIDEO_ENDPOINT = "https://www.googleapis.com/upload/youtube/v3/videos"
        private const val UPLOAD_THUMB_ENDPOINT = "https://www.googleapis.com/upload/youtube/v3/thumbnails/set"

        private val YOUTUBE_SCOPES = listOf(
            Scope("https://www.googleapis.com/auth/youtube.upload"),
            Scope("https://www.googleapis.com/auth/youtube.readonly")
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun isCustomWebOAuthConfigured(): Boolean {
        val cid = BuildConfig.YOUTUBE_OAUTH_CLIENT_ID
        return cid.isNotBlank() && !cid.startsWith("YOUR_")
    }

    fun isGoogleAccountAuthAvailable(): Boolean {
        val webClientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            ""
        }
        return webClientId.isNotBlank() || isCustomWebOAuthConfigured()
    }

    fun isOAuthConfigured(): Boolean = isGoogleAccountAuthAvailable()

    suspend fun authorizeWithGoogleAccount(activity: Activity): YouTubeAuthStepResult {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(YOUTUBE_SCOPES)
                .build()
            val result = Identity.getAuthorizationClient(activity)
                .authorize(request)
                .await()

            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    YouTubeAuthStepResult.NeedsUserConsent(pendingIntent.intentSender)
                } else {
                    YouTubeAuthStepResult.Error("Google authorization prompt was unavailable.")
                }
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    YouTubeAuthStepResult.Error("Google did not return a YouTube access token.")
                } else {
                    tokenStore.saveYouTubeTokens(token, null, 3500L)
                    val channelRes = fetchMyChannel()
                    channelRes.fold(
                        onSuccess = { YouTubeAuthStepResult.Connected(it) },
                        onFailure = { err ->
                            if ((err.message ?: "").contains("401")) {
                                tokenStore.clearYouTube()
                            }
                            YouTubeAuthStepResult.Error(
                                err.localizedMessage ?: "Failed to read YouTube channel for this Google account."
                            )
                        }
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            val cancelled = e.statusCode == CommonStatusCodes.CANCELED
            YouTubeAuthStepResult.Error(
                message = if (cancelled) {
                    "YouTube permission cancelled."
                } else {
                    e.localizedMessage ?: "Google YouTube authorization failed (${e.statusCode})."
                },
                cancelled = cancelled
            )
        } catch (e: Exception) {
            YouTubeAuthStepResult.Error(e.localizedMessage ?: "Google YouTube authorization failed.")
        }
    }

    suspend fun handleGoogleAuthorizationResult(activity: Activity, data: Intent?): YouTubeAuthStepResult {
        return try {
            val result = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                return YouTubeAuthStepResult.Error("YouTube access permission was not granted.")
            }
            tokenStore.saveYouTubeTokens(token, null, 3500L)
            fetchMyChannel().fold(
                onSuccess = { YouTubeAuthStepResult.Connected(it) },
                onFailure = { err ->
                    YouTubeAuthStepResult.Error(
                        err.localizedMessage ?: "Authorized, but no YouTube channel was returned."
                    )
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            val cancelled = e.statusCode == CommonStatusCodes.CANCELED
            YouTubeAuthStepResult.Error(
                message = if (cancelled) {
                    "YouTube permission was cancelled."
                } else {
                    e.localizedMessage ?: "YouTube authorization failed (${e.statusCode})."
                },
                cancelled = cancelled
            )
        } catch (e: Exception) {
            YouTubeAuthStepResult.Error(e.localizedMessage ?: "Failed to process YouTube authorization.")
        }
    }

    suspend fun ensureFreshAccessToken(activity: Activity?): Result<String> {
        val current = tokenStore.current()
        if (current.youtubeAccessToken.isNotBlank() &&
            System.currentTimeMillis() < (current.youtubeExpiresAtMs - 60_000L)
        ) {
            return Result.success(current.youtubeAccessToken)
        }
        if (activity != null) {
            when (val step = authorizeWithGoogleAccount(activity)) {
                is YouTubeAuthStepResult.Connected -> {
                    val refreshed = tokenStore.current().youtubeAccessToken
                    if (refreshed.isNotBlank()) return Result.success(refreshed)
                }
                is YouTubeAuthStepResult.NeedsUserConsent -> {
                    return Result.failure(
                        IllegalStateException("YouTube permission expired. Tap Connect YouTube with Google to re-authorize.")
                    )
                }
                is YouTubeAuthStepResult.Error -> {
                    return Result.failure(IllegalStateException(step.message))
                }
            }
        }
        return if (current.youtubeAccessToken.isNotBlank()) {
            Result.success(current.youtubeAccessToken)
        } else {
            Result.failure(IllegalStateException("YouTube account not connected."))
        }
    }

    suspend fun revokeGoogleYouTubeAccess(activity: Activity?) {
        tokenStore.clearYouTube()
    }

    suspend fun launchOAuthFlow(): Result<Unit> {
        if (!isCustomWebOAuthConfigured()) {
            return Result.failure(
                IllegalStateException("Use Google Sign-In YouTube authorization instead.")
            )
        }
        val verifierBytes = ByteArray(32).apply { SecureRandom().nextBytes(this) }
        val verifier = Base64.encodeToString(verifierBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

        tokenStore.saveYouTubePkceVerifier(verifier)

        val authUri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.YOUTUBE_OAUTH_CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter(
                "scope",
                "https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.readonly"
            )
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("state", "yt_oauth")
            .build()

        val customTabs = CustomTabsIntent.Builder().build()
        customTabs.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        customTabs.launchUrl(context, authUri)
        return Result.success(Unit)
    }

    suspend fun handleAuthRedirect(code: String): Result<YouTubeChannelInfo> = withContext(Dispatchers.IO) {
        if (!isCustomWebOAuthConfigured()) {
            return@withContext Result.failure(IllegalStateException("YouTube OAuth Client ID is not configured."))
        }
        val verifier = tokenStore.current().youtubePkceVerifier
        val form = FormBody.Builder()
            .add("client_id", BuildConfig.YOUTUBE_OAUTH_CLIENT_ID)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", REDIRECT_URI)
            .build()

        val req = Request.Builder().url(TOKEN_ENDPOINT).post(form).build()
        val bodyStr = client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("YouTube token exchange failed (${resp.code}): $raw"))
            }
            raw
        }
        val json = JSONObject(bodyStr)
        val accessToken = json.optString("access_token")
        val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
        val expiresIn = json.optLong("expires_in", 3600L)
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("YouTube OAuth did not return an access token."))
        }
        tokenStore.saveYouTubeTokens(accessToken, refreshToken, expiresIn)
        fetchMyChannel()
    }

    suspend fun fetchMyChannel(): Result<YouTubeChannelInfo> = withContext(Dispatchers.IO) {
        val token = tokenStore.current().youtubeAccessToken
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("YouTube account not connected."))
        }
        val req = Request.Builder()
            .url("$CHANNELS_ENDPOINT?part=snippet,statistics&mine=true")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("YouTube API error (${resp.code}): $raw"))
            }
            val items = JSONObject(raw).optJSONArray("items")
            val first = items?.optJSONObject(0)
                ?: return@withContext Result.failure(IllegalStateException("No YouTube channel found on this Google account."))
            val snippet = first.optJSONObject("snippet")
            val stats = first.optJSONObject("statistics")
            Result.success(
                YouTubeChannelInfo(
                    channelId = first.optString("id"),
                    title = snippet?.optString("title", "YouTube Channel") ?: "YouTube Channel",
                    customHandle = snippet?.optString("customUrl", "@channel").orEmpty(),
                    subscriberCount = stats?.optString("subscriberCount")?.toLongOrNull() ?: 0L,
                    viewCount = stats?.optString("viewCount")?.toLongOrNull() ?: 0L,
                    videoCount = stats?.optString("videoCount")?.toLongOrNull() ?: 0L
                )
            )
        }
    }

    suspend fun uploadVideo(
        videoFile: File,
        thumbnailFile: File?,
        title: String,
        description: String,
        tags: List<String>,
        privacy: PublishPrivacy,
        scheduledEpochMs: Long?,
        onProgress: (Int) -> Unit
    ): Result<YouTubeUploadResult> = withContext(Dispatchers.IO) {
        val token = tokenStore.current().youtubeAccessToken
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("YouTube OAuth token missing. Connect your YouTube channel first."))
        }
        if (!videoFile.exists() || videoFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Rendered MP4 file not found."))
        }

        val ytPrivacy = when {
            scheduledEpochMs != null && scheduledEpochMs > System.currentTimeMillis() + 60_000L -> "private"
            privacy == PublishPrivacy.UNLISTED -> "unlisted"
            privacy == PublishPrivacy.PRIVATE -> "private"
            else -> "public"
        }

        val snippetJson = JSONObject().apply {
            put("title", title.take(100))
            put("description", description.take(5000))
            put("tags", JSONArray(tags.take(25)))
            put("categoryId", "22")
        }
        val statusJson = JSONObject().apply {
            put("privacyStatus", ytPrivacy)
            if (scheduledEpochMs != null && scheduledEpochMs > System.currentTimeMillis() + 60_000L) {
                val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                put("publishAt", isoFormat.format(Date(scheduledEpochMs)))
            }
        }
        val metadataBody = JSONObject().apply {
            put("snippet", snippetJson)
            put("status", statusJson)
        }.toString().toRequestBody("application/json; charset=UTF-8".toMediaType())

        val initReq = Request.Builder()
            .url("$UPLOAD_VIDEO_ENDPOINT?uploadType=resumable&part=snippet,status")
            .header("Authorization", "Bearer $token")
            .header("X-Upload-Content-Length", videoFile.length().toString())
            .header("X-Upload-Content-Type", "video/mp4")
            .post(metadataBody)
            .build()

        val uploadSessionUrl = client.newCall(initReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                val err = resp.body?.string().orEmpty()
                return@withContext Result.failure(IllegalStateException("YouTube resumable init failed (${resp.code}): $err"))
            }
            resp.header("Location")
                ?: return@withContext Result.failure(IllegalStateException("YouTube API did not return upload session Location header."))
        }

        val totalBytes = videoFile.length()
        val streamingBody = object : RequestBody() {
            override fun contentType() = "video/mp4".toMediaType()
            override fun contentLength() = totalBytes
            override fun writeTo(sink: BufferedSink) {
                val buffer = ByteArray(64 * 1024)
                var uploaded = 0L
                videoFile.inputStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        sink.write(buffer, 0, read)
                        uploaded += read
                        val pct = ((uploaded * 95L) / totalBytes.coerceAtLeast(1L)).toInt()
                        onProgress(pct.coerceIn(1, 95))
                    }
                }
            }
        }

        val putReq = Request.Builder()
            .url(uploadSessionUrl)
            .put(streamingBody)
            .build()

        val videoId = client.newCall(putReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("YouTube video upload failed (${resp.code}): $raw"))
            }
            JSONObject(raw).optString("id")
        }

        var thumbSuccess = false
        if (videoId.isNotBlank() && thumbnailFile != null && thumbnailFile.exists()) {
            val thumbReq = Request.Builder()
                .url("$UPLOAD_THUMB_ENDPOINT?videoId=$videoId")
                .header("Authorization", "Bearer $token")
                .post(thumbnailFile.asRequestBody("image/png".toMediaType()))
                .build()
            client.newCall(thumbReq).execute().use { thumbResp ->
                thumbSuccess = thumbResp.isSuccessful
            }
        }
        onProgress(100)

        Result.success(
            YouTubeUploadResult(
                videoId = videoId,
                watchUrl = "https://youtube.com/watch?v=$videoId",
                thumbnailUploaded = thumbSuccess
            )
        )
    }
}
