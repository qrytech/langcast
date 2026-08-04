package com.langcast.android.ui.spotify

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.langcast.android.ui.common.TranscriptView

@Composable
fun SpotifyScreen(viewModel: SpotifyViewModel) {
    val context = LocalContext.current
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val stage by viewModel.stage.collectAsStateWithLifecycle()
    val displayTime by viewModel.displayTimeSeconds.collectAsStateWithLifecycle()

    LaunchedEffect(connected) {
        if (connected == true) viewModel.ensurePolling()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        when (connected) {
            null -> Unit // still checking stored tokens
            false -> {
                Text("Connect Spotify to sync the transcript to whatever episode you're currently playing.")
                Button(onClick = {
                    viewModel.startAuth { url ->
                        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
                    }
                }) {
                    Text("Connect Spotify")
                }
            }
            true -> {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(statusText(stage), modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::disconnect) { Text("Disconnect") }
                }

                val currentStage = stage
                if (currentStage is SpotifyStage.Synced) {
                    TranscriptView(
                        segments = currentStage.transcript.segments,
                        currentTimeSeconds = displayTime,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun statusText(stage: SpotifyStage): String = when (stage) {
    is SpotifyStage.Waiting -> {
        val nowPlaying = stage.nowPlaying
        when {
            nowPlaying?.itemName != null ->
                "Playing: ${nowPlaying.showName ?: "unknown show"} — ${nowPlaying.itemName}"
            nowPlaying != null ->
                "Detected playback (type: ${nowPlaying.type ?: "unknown"}), but no episode info yet…"
            else -> "Nothing playing on Spotify right now — hit play on an episode."
        }
    }
    is SpotifyStage.NoFeed ->
        "Couldn't find an RSS feed for the show \"${stage.showName}\" — it may be a Spotify-exclusive show with no public feed."
    is SpotifyStage.NoMatch ->
        "Found the feed, but no matching episode for \"${stage.nowPlaying.itemName}\""
    is SpotifyStage.Preparing ->
        "Preparing transcript for \"${stage.episode.title}\"… (${stage.status})"
    is SpotifyStage.Synced -> "Synced: ${stage.transcript.episode.title}"
    is SpotifyStage.Error -> "Error: ${stage.message}"
}
