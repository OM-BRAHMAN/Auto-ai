package com.example.social

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class InstagramAccountInfo(
    val igUserId: String,
    val username: String,
    val accountType: String, // IG_BUSINESS, IG_CREATOR, or IG_PERSONAL_UNSUPPORTED
    val followersCount: Long,
    val mediaCount: Long,
    val isPublishingSupported: Boolean,
    val limitationReason: String
)

data class InstagramPublishResult(
    val mediaId: String,
    val statusCode: String
)

class InstagramPublisher(
    private val context: Context,
    private val tokenStore: OAuthTokenStore
) {
    companion object {
        const val REDIRECT_URI = "omvideomanager://oauth2redirect"
        private const val GRAPH_BASE = "https://graph.facebook.com/v21.0"
        private const val OAUTH_DIALOG = "https://www.facebook.com/v21.0/dialog/oauth"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun isOAuthConfigured(): Boolean {
        val appId = BuildConfig.META_APP_ID
        return appId.isNotBlank() && !appId.startsWith("YOUR_")
    }

    fun launchMetaOAuthFlow(): Result<Unit> {
        if (!isOAuthConfigured()) {
            return Result.failure(
                IllegalStateException("META_APP_ID is not configured in AI Studio Secrets.")
            )
        }
        val authUri = Uri.parse(OAUTH_DIALOG).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.META_APP_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter(
                "scope",
                "instagram_basic,instagram_content_publish,pages_show_list,pages_read_engagement"
            )
            .appendQueryParameter("state", "ig_oauth")
            .build()

        val customTabs = CustomTabsIntent.Builder().build()
        customTabs.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        customTabs.launchUrl(context, authUri)
        return Result.success(Unit)
    }

    suspend fun handleAccessTokenRedirect(accessToken: String): Result<InstagramAccountInfo> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Meta OAuth did not return an access token."))
            }
            val req = Request.Builder()
                .url("$GRAPH_BASE/me/accounts?fields=id,name,instagram_business_account{id,username,followers_count,media_count}&access_token=$accessToken")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Meta Graph API error (${resp.code}): $raw"))
                }
                val pages = JSONObject(raw).optJSONArray("data")
                if (pages != null) {
                    for (i in 0 until pages.length()) {
                        val page = pages.optJSONObject(i) ?: continue
                        val igAccount = page.optJSONObject("instagram_business_account")
                        if (igAccount != null) {
                            val igId = igAccount.optString("id")
                            val username = igAccount.optString("username", "creator")
                            val followers = igAccount.optLong("followers_count", 0L)
                            val mediaCount = igAccount.optLong("media_count", 0L)
                            tokenStore.saveInstagramSession(accessToken, igId, username)
                            return@withContext Result.success(
                                InstagramAccountInfo(
                                    igUserId = igId,
                                    username = "@$username",
                                    accountType = "IG_BUSINESS",
                                    followersCount = followers,
                                    mediaCount = mediaCount,
                                    isPublishingSupported = true,
                                    limitationReason = "Connected via Meta Graph API (Professional Reels publishing enabled)."
                                )
                            )
                        }
                    }
                }

                // Personal account or unlinked Facebook Page: explicitly explain limitation!
                Result.success(
                    InstagramAccountInfo(
                        igUserId = "",
                        username = "Personal / Unlinked",
                        accountType = "IG_PERSONAL_UNSUPPORTED",
                        followersCount = 0L,
                        mediaCount = 0L,
                        isPublishingSupported = false,
                        limitationReason = "Instagram Graph API only supports Professional (Business or Creator) accounts linked to a Facebook Page. Switch your account to Professional or use the System Share Sheet to post Reels."
                    )
                )
            }
        }

    suspend fun publishReel(
        videoFile: File,
        caption: String,
        onProgress: (Int) -> Unit
    ): Result<InstagramPublishResult> = withContext(Dispatchers.IO) {
        val tokens = tokenStore.current()
        if (tokens.instagramAccessToken.isBlank() || tokens.instagramUserId.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("No connected Professional Instagram account. Connect via Meta OAuth or use System Share fallback.")
            )
        }
        if (!videoFile.exists() || videoFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Rendered 9:16 Reel MP4 file not found."))
        }

        // 1. Initialize Resumable Reels Container
        val createBody = FormBody.Builder()
            .add("media_type", "REELS")
            .add("upload_type", "resumable")
            .add("caption", caption.take(2200))
            .add("access_token", tokens.instagramAccessToken)
            .build()

        val initReq = Request.Builder()
            .url("$GRAPH_BASE/${tokens.instagramUserId}/media")
            .post(createBody)
            .build()

        val (containerId, ruploadUri) = client.newCall(initReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("Instagram container creation failed (${resp.code}): $raw"))
            }
            val json = JSONObject(raw)
            json.optString("id") to json.optString("uri")
        }
        onProgress(20)

        if (containerId.isBlank() || ruploadUri.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Instagram Graph API did not return a resumable upload URI."))
        }

        // 2. Upload MP4 bytes to Meta rupload endpoint
        val uploadReq = Request.Builder()
            .url(ruploadUri)
            .header("Authorization", "OAuth ${tokens.instagramAccessToken}")
            .header("offset", "0")
            .header("file_size", videoFile.length().toString())
            .post(videoFile.asRequestBody("video/mp4".toMediaType()))
            .build()

        client.newCall(uploadReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("Instagram video binary upload failed (${resp.code}): $raw"))
            }
        }
        onProgress(65)

        // 3. Poll container status until FINISHED
        var statusCode = "IN_PROGRESS"
        for (attempt in 1..15) {
            delay(2500L)
            val statusReq = Request.Builder()
                .url("$GRAPH_BASE/$containerId?fields=status_code&access_token=${tokens.instagramAccessToken}")
                .get()
                .build()
            statusCode = client.newCall(statusReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                JSONObject(raw).optString("status_code", "IN_PROGRESS")
            }
            if (statusCode == "FINISHED" || statusCode == "ERROR") break
            onProgress((65 + attempt * 2).coerceAtMost(90))
        }

        if (statusCode != "FINISHED") {
            return@withContext Result.failure(
                IllegalStateException("Instagram media processing did not finish (status: $statusCode).")
            )
        }

        // 4. Publish container
        val publishBody = FormBody.Builder()
            .add("creation_id", containerId)
            .add("access_token", tokens.instagramAccessToken)
            .build()
        val publishReq = Request.Builder()
            .url("$GRAPH_BASE/${tokens.instagramUserId}/media_publish")
            .post(publishBody)
            .build()

        val mediaId = client.newCall(publishReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("Instagram media_publish failed (${resp.code}): $raw"))
            }
            JSONObject(raw).optString("id")
        }
        onProgress(100)

        Result.success(InstagramPublishResult(mediaId = mediaId, statusCode = statusCode))
    }
}
