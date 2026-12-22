package com.example.social

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.oauthDataStore by preferencesDataStore(name = "om_oauth_tokens")

data class LocalOAuthTokens(
    val youtubeAccessToken: String = "",
    val youtubeRefreshToken: String = "",
    val youtubeExpiresAtMs: Long = 0L,
    val youtubePkceVerifier: String = "",
    val instagramAccessToken: String = "",
    val instagramUserId: String = "",
    val instagramUsername: String = ""
)

class OAuthTokenStore(private val context: Context) {

    private object Keys {
        val YT_ACCESS = stringPreferencesKey("yt_access_token")
        val YT_REFRESH = stringPreferencesKey("yt_refresh_token")
        val YT_EXPIRES = longPreferencesKey("yt_expires_at_ms")
        val YT_PKCE = stringPreferencesKey("yt_pkce_verifier")
        val IG_ACCESS = stringPreferencesKey("ig_access_token")
        val IG_USER_ID = stringPreferencesKey("ig_user_id")
        val IG_USERNAME = stringPreferencesKey("ig_username")
    }

    val tokensFlow: Flow<LocalOAuthTokens> = context.oauthDataStore.data.map { prefs ->
        LocalOAuthTokens(
            youtubeAccessToken = prefs[Keys.YT_ACCESS].orEmpty(),
            youtubeRefreshToken = prefs[Keys.YT_REFRESH].orEmpty(),
            youtubeExpiresAtMs = prefs[Keys.YT_EXPIRES] ?: 0L,
            youtubePkceVerifier = prefs[Keys.YT_PKCE].orEmpty(),
            instagramAccessToken = prefs[Keys.IG_ACCESS].orEmpty(),
            instagramUserId = prefs[Keys.IG_USER_ID].orEmpty(),
            instagramUsername = prefs[Keys.IG_USERNAME].orEmpty()
        )
    }

    suspend fun current(): LocalOAuthTokens = tokensFlow.first()

    suspend fun saveYouTubePkceVerifier(verifier: String) {
        context.oauthDataStore.edit { it[Keys.YT_PKCE] = verifier }
    }

    suspend fun saveYouTubeTokens(accessToken: String, refreshToken: String?, expiresInSec: Long) {
        val expiresAt = System.currentTimeMillis() + (expiresInSec * 1000L)
        context.oauthDataStore.edit { prefs ->
            prefs[Keys.YT_ACCESS] = accessToken
            if (!refreshToken.isNullOrBlank()) prefs[Keys.YT_REFRESH] = refreshToken
            prefs[Keys.YT_EXPIRES] = expiresAt
        }
    }

    suspend fun saveInstagramSession(accessToken: String, igUserId: String, username: String) {
        context.oauthDataStore.edit { prefs ->
            prefs[Keys.IG_ACCESS] = accessToken
            prefs[Keys.IG_USER_ID] = igUserId
            prefs[Keys.IG_USERNAME] = username
        }
    }

    suspend fun clearYouTube() {
        context.oauthDataStore.edit {
            it.remove(Keys.YT_ACCESS)
            it.remove(Keys.YT_REFRESH)
            it.remove(Keys.YT_EXPIRES)
            it.remove(Keys.YT_PKCE)
        }
    }

    suspend fun clearInstagram() {
        context.oauthDataStore.edit {
            it.remove(Keys.IG_ACCESS)
            it.remove(Keys.IG_USER_ID)
            it.remove(Keys.IG_USERNAME)
        }
    }
}
