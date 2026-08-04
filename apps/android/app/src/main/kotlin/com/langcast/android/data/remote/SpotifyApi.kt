package com.langcast.android.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * api.spotify.com — read-only playback state polling. Never touches
 * Spotify's audio; only "what episode, what position" (see
 * apps/web/src/spotify.ts for the reference implementation this mirrors).
 */
interface SpotifyApi {
    // additional_types=episode is a hardcoded default here, not left to call
    // sites — without it Spotify only ever returns track objects, and a
    // playing podcast episode comes back as item: null. (Real bug hit and
    // fixed on the web version — see SpotifySync.tsx.)
    //
    // Also: Spotify returns HTTP 204 when nothing is playing, hence the
    // Response<T> wrapper rather than a bare return type — a bare type
    // would throw on every "nothing playing" poll tick.
    @GET("v1/me/player/currently-playing")
    suspend fun currentlyPlaying(
        @Header("Authorization") bearerToken: String,
        @Query("additional_types") additionalTypes: String = "episode",
    ): Response<SpotifyCurrentlyPlayingResponse>
}

@Serializable
data class SpotifyCurrentlyPlayingResponse(
    val is_playing: Boolean = false,
    val progress_ms: Long? = null,
    val currently_playing_type: String? = null,
    val item: SpotifyItem? = null,
)

@Serializable
data class SpotifyItem(
    val name: String? = null,
    val show: SpotifyShow? = null,
)

@Serializable
data class SpotifyShow(
    val name: String? = null,
)
