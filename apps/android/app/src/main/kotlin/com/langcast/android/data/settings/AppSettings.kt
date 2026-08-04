package com.langcast.android.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Internal, not private: SpotifyTokenStore shares this same DataStore file
// (one small settings file for the whole app is appropriate at this scale).
internal val Context.dataStore by preferencesDataStore(name = "langcast_settings")

/**
 * The pipeline backend's base URL is a LAN IP that changes across networks
 * (e.g. "http://10.174.104.136:8000") — it must never be hardcoded, so it's
 * stored here and edited via a first-run/settings screen.
 */
class AppSettings(private val context: Context) {
    private object Keys {
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
    }

    val backendBaseUrl: Flow<String?> = context.dataStore.data.map { it[Keys.BACKEND_BASE_URL] }

    suspend fun setBackendBaseUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_BASE_URL] = url.trimEnd('/') }
    }
}
