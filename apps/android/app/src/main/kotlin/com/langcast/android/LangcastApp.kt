package com.langcast.android

import android.app.Application
import com.langcast.android.data.auth.SpotifyTokenStore
import java.security.Security
import com.langcast.android.data.remote.PipelineApi
import com.langcast.android.data.remote.SpotifyApi
import com.langcast.android.data.remote.SpotifyAuthApi
import com.langcast.android.data.repository.PipelineRepository
import com.langcast.android.data.repository.SpotifyRepository
import com.langcast.android.data.settings.AppSettings
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Manual DI container — this app is small enough (two modes, three small
 * repositories) that a DI framework would be pure ceremony; see the plan
 * doc for that reasoning.
 */
class LangcastApp : Application() {
    lateinit var settings: AppSettings
        private set

    lateinit var pipelineRepository: PipelineRepository
        private set

    lateinit var spotifyRepository: SpotifyRepository
        private set

    override fun onCreate() {
        super.onCreate()

        // The JVM caches *failed* DNS lookups too (networkaddress.cache.negative.ttl,
        // default 10s on most JVMs but effectively "forever" on some Android
        // builds). A single resolution failure during a brief connectivity
        // blip (e.g. right after a Doze-mode wake, observed during testing)
        // then permanently breaks that host for the rest of the process
        // lifetime even after the network recovers. Disable negative caching
        // so a transient failure doesn't outlive the network hiccup.
        Security.setProperty("networkaddress.cache.negative.ttl", "0")

        settings = AppSettings(this)

        val json = Json { ignoreUnknownKeys = true }
        val jsonConverterFactory = json.asConverterFactory("application/json".toMediaType())

        val okHttpClient = OkHttpClient.Builder()
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BODY))
                }
            }
            .build()

        // @Url-only interface — this baseUrl is never actually used, Retrofit
        // just requires one to be set at build time.
        val pipelineRetrofit = Retrofit.Builder()
            .baseUrl("http://localhost/")
            .client(okHttpClient)
            .addConverterFactory(jsonConverterFactory)
            .build()
        pipelineRepository = PipelineRepository(pipelineRetrofit.create(PipelineApi::class.java))

        val spotifyAuthApi = Retrofit.Builder()
            .baseUrl("https://accounts.spotify.com/")
            .client(okHttpClient)
            .addConverterFactory(jsonConverterFactory)
            .build()
            .create(SpotifyAuthApi::class.java)

        val spotifyApi = Retrofit.Builder()
            .baseUrl("https://api.spotify.com/")
            .client(okHttpClient)
            .addConverterFactory(jsonConverterFactory)
            .build()
            .create(SpotifyApi::class.java)

        spotifyRepository = SpotifyRepository(
            authApi = spotifyAuthApi,
            api = spotifyApi,
            tokenStore = SpotifyTokenStore(this),
            clientId = BuildConfig.SPOTIFY_CLIENT_ID,
            redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI,
        )
    }
}
