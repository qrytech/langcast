package com.langcast.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.langcast.android.LangcastApp
import com.langcast.android.ui.manual.ManualScreen
import com.langcast.android.ui.manual.ManualViewModel
import com.langcast.android.ui.manual.ManualViewModelFactory
import com.langcast.android.ui.settings.SettingsScreen
import com.langcast.android.ui.spotify.SpotifyScreen
import com.langcast.android.ui.spotify.SpotifyViewModel
import com.langcast.android.ui.spotify.SpotifyViewModelFactory
import kotlinx.coroutines.launch

private enum class Mode { Manual, Spotify }

@Composable
fun AppRoot(app: LangcastApp) {
    val backendBaseUrl by app.settings.backendBaseUrl.collectAsState(initial = null)
    var editingUrl by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(Mode.Manual) }
    val scope = rememberCoroutineScope()

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val url = backendBaseUrl
            if (url == null || editingUrl) {
                SettingsScreen(
                    currentUrl = url,
                    onSave = { newUrl ->
                        scope.launch {
                            app.settings.setBackendBaseUrl(newUrl)
                            editingUrl = false
                        }
                    },
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Button(onClick = { mode = Mode.Manual }) { Text("Manual") }
                        Button(onClick = { mode = Mode.Spotify }) { Text("Spotify sync") }
                    }
                    when (mode) {
                        Mode.Manual -> {
                            val manualViewModel = viewModel<ManualViewModel>(
                                factory = ManualViewModelFactory(app.pipelineRepository, app.settings),
                            )
                            ManualScreen(manualViewModel, onOpenSettings = { editingUrl = true })
                        }
                        Mode.Spotify -> {
                            val spotifyViewModel = viewModel<SpotifyViewModel>(
                                factory = SpotifyViewModelFactory(
                                    app.spotifyRepository,
                                    app.pipelineRepository,
                                    app.settings,
                                ),
                            )
                            SpotifyScreen(spotifyViewModel)
                        }
                    }
                }
            }
        }
    }
}
