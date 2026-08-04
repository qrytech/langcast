package com.langcast.android.data.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.langcast.android.data.settings.dataStore
import kotlinx.coroutines.flow.first

/**
 * Spotify access/refresh tokens + the in-flight PKCE verifier. Plain
 * (unencrypted) DataStore Preferences, deliberately — see the plan doc:
 * androidx.security's EncryptedSharedPreferences is deprecated, and these
 * are narrowly-scoped (read-only playback state, no control), short-lived,
 * dev-device-only tokens. Revisit only if this app is ever distributed.
 */
class SpotifyTokenStore(private val context: Context) {
    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val EXPIRES_AT = longPreferencesKey("spotify_expires_at")
        val PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
    }

    data class Tokens(val accessToken: String, val refreshToken: String?, val expiresAtMillis: Long)

    suspend fun savePkceVerifier(verifier: String) {
        context.dataStore.edit { it[Keys.PKCE_VERIFIER] = verifier }
    }

    suspend fun loadPkceVerifier(): String? =
        context.dataStore.data.first()[Keys.PKCE_VERIFIER]

    suspend fun saveTokens(accessToken: String, refreshToken: String?, expiresInSeconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (refreshToken != null) prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.EXPIRES_AT] = System.currentTimeMillis() + expiresInSeconds * 1000L
        }
    }

    suspend fun loadTokens(): Tokens? {
        val prefs = context.dataStore.data.first()
        val accessToken = prefs[Keys.ACCESS_TOKEN] ?: return null
        val expiresAt = prefs[Keys.EXPIRES_AT] ?: return null
        return Tokens(accessToken, prefs[Keys.REFRESH_TOKEN], expiresAt)
    }

    suspend fun clear() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.PKCE_VERIFIER)
        }
    }
}
