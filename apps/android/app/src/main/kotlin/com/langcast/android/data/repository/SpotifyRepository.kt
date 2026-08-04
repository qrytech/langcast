package com.langcast.android.data.repository

import android.net.Uri
import com.langcast.android.data.auth.Pkce
import com.langcast.android.data.auth.SpotifyTokenStore
import com.langcast.android.data.remote.SpotifyApi
import com.langcast.android.data.remote.SpotifyAuthApi

data class CurrentlyPlaying(
    val isPlaying: Boolean,
    val progressMs: Long,
    val itemName: String?,
    val showName: String?,
    val type: String?,
)

/** Direct port of apps/web/src/spotify.ts's flow — see that file for the reference behavior. */
class SpotifyRepository(
    private val authApi: SpotifyAuthApi,
    private val api: SpotifyApi,
    private val tokenStore: SpotifyTokenStore,
    private val clientId: String,
    private val redirectUri: String,
) {
    suspend fun beginAuth(): String {
        val verifier = Pkce.generateCodeVerifier()
        tokenStore.savePkceVerifier(verifier)
        val challenge = Pkce.codeChallenge(verifier)
        return Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("scope", "user-read-currently-playing user-read-playback-state")
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .build()
            .toString()
    }

    suspend fun exchangeCode(code: String) {
        val verifier = tokenStore.loadPkceVerifier()
            ?: throw IllegalStateException("Missing PKCE verifier — restart the Spotify login flow.")
        val response = authApi.exchangeCode(
            clientId = clientId,
            code = code,
            redirectUri = redirectUri,
            codeVerifier = verifier,
        )
        tokenStore.saveTokens(response.access_token, response.refresh_token, response.expires_in)
    }

    suspend fun getValidAccessToken(): String? {
        val tokens = tokenStore.loadTokens() ?: return null
        if (System.currentTimeMillis() <= tokens.expiresAtMillis - 30_000) {
            return tokens.accessToken
        }
        val refreshToken = tokens.refreshToken ?: return null
        val response = authApi.refreshToken(clientId = clientId, refreshToken = refreshToken)
        tokenStore.saveTokens(response.access_token, response.refresh_token ?: refreshToken, response.expires_in)
        return response.access_token
    }

    suspend fun clearTokens() = tokenStore.clear()

    suspend fun fetchCurrentlyPlaying(accessToken: String): CurrentlyPlaying? {
        val response = api.currentlyPlaying("Bearer $accessToken")
        if (response.code() == 204) return null // nothing currently playing
        if (!response.isSuccessful) {
            throw IllegalStateException("Spotify currently-playing request failed: ${response.code()}")
        }
        val body = response.body() ?: return null
        return CurrentlyPlaying(
            isPlaying = body.is_playing,
            progressMs = body.progress_ms ?: 0,
            itemName = body.item?.name,
            showName = body.item?.show?.name,
            type = body.currently_playing_type,
        )
    }
}
