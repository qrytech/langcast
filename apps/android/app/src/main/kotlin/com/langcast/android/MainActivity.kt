package com.langcast.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.langcast.android.ui.AppRoot
import com.langcast.android.ui.spotify.SpotifyViewModel
import com.langcast.android.ui.spotify.SpotifyViewModelFactory

class MainActivity : ComponentActivity() {
    private val app get() = application as LangcastApp

    // Requested here (not just inside the Composable) so onNewIntent/onCreate
    // can call it directly — Compose's viewModel() call for the same class
    // resolves to this identical instance (same ViewModelStoreOwner: this
    // Activity).
    private val spotifyViewModel: SpotifyViewModel by viewModels {
        SpotifyViewModelFactory(app.spotifyRepository, app.pipelineRepository, app.settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleSpotifyRedirect(intent)
        setContent {
            AppRoot(app)
        }
    }

    // Spotify's OAuth redirect lands here — onCreate covers the case where
    // the process was killed during the Custom Tabs round-trip, onNewIntent
    // covers the case where it survived. Both are needed.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSpotifyRedirect(intent)
    }

    private fun handleSpotifyRedirect(intent: Intent) {
        val uri = intent.data ?: return
        if (uri.scheme == "langcast" && uri.host == "spotify-callback") {
            uri.getQueryParameter("code")?.let { spotifyViewModel.handleRedirectCode(it) }
        }
    }
}
