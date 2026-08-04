package com.langcast.android.ui.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.langcast.android.data.model.EpisodeSummary
import com.langcast.android.data.model.Transcript
import com.langcast.android.ui.common.TranscriptView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun ManualScreen(viewModel: ManualViewModel, onOpenSettings: () -> Unit) {
    val stage by viewModel.stage.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onOpenSettings) { Text("Backend settings") }
        when (val s = stage) {
            is ManualStage.Form -> FeedForm(viewModel)
            is ManualStage.Episodes -> {
                FeedForm(viewModel)
                EpisodeList(s.episodes, onTranscribe = viewModel::transcribe)
            }
            is ManualStage.Running -> Text(
                "Job ${s.jobId.take(8)}: ${s.status}… (transcription + translation can " +
                    "take a few minutes for a full episode)",
            )
            is ManualStage.Error -> Text("Error: ${s.message}", color = MaterialTheme.colorScheme.error)
            is ManualStage.Done -> ManualPlayer(s.transcript)
        }
    }
}

@Composable
private fun FeedForm(viewModel: ManualViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = viewModel.feedUrl,
            onValueChange = viewModel::updateFeedUrl,
            label = { Text("Podcast RSS feed URL") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = viewModel.sourceLang,
                onValueChange = viewModel::updateSourceLang,
                label = { Text("Source lang (auto if empty)") },
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = viewModel.targetLang,
                onValueChange = viewModel::updateTargetLang,
                label = { Text("Target lang") },
                modifier = Modifier.weight(1f),
            )
        }
        Button(onClick = viewModel::fetchEpisodes) {
            Text(if (viewModel.loadingEpisodes) "Loading…" else "Fetch episodes")
        }
    }
}

@Composable
private fun EpisodeList(episodes: List<EpisodeSummary>, onTranscribe: (Int) -> Unit) {
    LazyColumn {
        items(episodes) { ep ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ep.title, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Button(onClick = { onTranscribe(ep.index) }) { Text("Transcribe") }
            }
        }
    }
}

@Composable
private fun ManualPlayer(transcript: Transcript) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }

    DisposableEffect(transcript.episode.audioUrl) {
        player.setMediaItem(MediaItem.fromUri(transcript.episode.audioUrl))
        player.prepare()
        player.play()
        onDispose { player.release() }
    }

    var currentTimeSeconds by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(player) {
        while (isActive) {
            currentTimeSeconds = player.currentPosition / 1000.0
            delay(200)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PlayerControls(player, modifier = Modifier.fillMaxWidth())
        TranscriptView(
            segments = transcript.segments,
            currentTimeSeconds = currentTimeSeconds,
            onSeek = { start ->
                player.seekTo((start * 1000).toLong())
                player.play()
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}
