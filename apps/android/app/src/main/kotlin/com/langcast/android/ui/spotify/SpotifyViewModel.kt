package com.langcast.android.ui.spotify

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.langcast.android.data.model.EpisodeSummary
import com.langcast.android.data.model.Transcript
import com.langcast.android.data.repository.CurrentlyPlaying
import com.langcast.android.data.repository.PipelineRepository
import com.langcast.android.data.repository.SpotifyRepository
import com.langcast.android.data.settings.AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job as CoroutineJob

sealed interface SpotifyStage {
    data class Waiting(val nowPlaying: CurrentlyPlaying?) : SpotifyStage
    data class NoFeed(val showName: String) : SpotifyStage
    data class NoMatch(val nowPlaying: CurrentlyPlaying) : SpotifyStage
    data class Preparing(val episode: EpisodeSummary, val jobId: String, val status: String) : SpotifyStage
    data class Synced(val transcript: Transcript) : SpotifyStage
    data class Error(val message: String) : SpotifyStage
}

class SpotifyViewModel(
    private val spotifyRepository: SpotifyRepository,
    private val pipelineRepository: PipelineRepository,
    private val settings: AppSettings,
) : ViewModel() {

    private val _connected = MutableStateFlow<Boolean?>(null) // null = still checking
    val connected: StateFlow<Boolean?> = _connected.asStateFlow()

    private val _stage = MutableStateFlow<SpotifyStage>(SpotifyStage.Waiting(null))
    val stage: StateFlow<SpotifyStage> = _stage.asStateFlow()

    private val _displayTimeSeconds = MutableStateFlow(0.0)
    val displayTimeSeconds: StateFlow<Double> = _displayTimeSeconds.asStateFlow()

    private data class SyncAnchor(val progressMs: Long, val fetchedAtMs: Long, val isPlaying: Boolean)
    private var syncAnchor = SyncAnchor(0, SystemClock.elapsedRealtime(), false)

    private val episodesByFeed = mutableMapOf<String, List<EpisodeSummary>>()
    private val feedUrlByShow = mutableMapOf<String, String>()
    private var matchedTitle: String? = null

    private var pollJob: CoroutineJob? = null
    private var tickJob: CoroutineJob? = null
    private var jobPollJob: CoroutineJob? = null

    init {
        viewModelScope.launch {
            _connected.value = spotifyRepository.getValidAccessToken() != null
        }
    }

    fun handleRedirectCode(code: String) {
        viewModelScope.launch {
            try {
                spotifyRepository.exchangeCode(code)
                _connected.value = true
            } catch (e: Exception) {
                _stage.value = SpotifyStage.Error(e.message ?: "unknown error")
            }
        }
    }

    fun startAuth(launchUrl: (String) -> Unit) {
        viewModelScope.launch {
            try {
                launchUrl(spotifyRepository.beginAuth())
            } catch (e: Exception) {
                _stage.value = SpotifyStage.Error(e.message ?: "unknown error")
            }
        }
    }

    fun disconnect() {
        stopPolling()
        viewModelScope.launch {
            spotifyRepository.clearTokens()
            _connected.value = false
        }
    }

    /** Idempotent — safe to call every recomposition once connected. */
    fun ensurePolling() {
        if (pollJob != null) return

        pollJob = viewModelScope.launch {
            while (isActive) {
                pollOnce()
                delay(2000)
            }
        }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val anchor = syncAnchor
                val elapsed = if (anchor.isPlaying) SystemClock.elapsedRealtime() - anchor.fetchedAtMs else 0L
                _displayTimeSeconds.value = (anchor.progressMs + elapsed) / 1000.0
                delay(250)
            }
        }
    }

    private suspend fun pollOnce() {
        try {
            val token = spotifyRepository.getValidAccessToken()
            if (token == null) {
                _connected.value = false
                stopPolling()
                return
            }
            val nowPlaying = spotifyRepository.fetchCurrentlyPlaying(token)
            if (nowPlaying == null || nowPlaying.type != "episode" || nowPlaying.itemName == null) {
                matchedTitle = null
                _stage.value = SpotifyStage.Waiting(nowPlaying)
                return
            }
            syncAnchor = SyncAnchor(nowPlaying.progressMs, SystemClock.elapsedRealtime(), nowPlaying.isPlaying)

            if (matchedTitle == nowPlaying.itemName) return // already matched/processing

            val showName = nowPlaying.showName
            if (showName == null) {
                _stage.value = SpotifyStage.Waiting(nowPlaying)
                return
            }

            val baseUrl = settings.backendBaseUrl.first()
                ?: throw IllegalStateException("Backend URL not configured")

            var feedUrl = feedUrlByShow[showName]
            if (feedUrl == null) {
                feedUrl = try {
                    pipelineRepository.resolveFeed(baseUrl, showName)
                } catch (e: Exception) {
                    _stage.value = SpotifyStage.NoFeed(showName)
                    return
                }
                feedUrlByShow[showName] = feedUrl
            }

            var episodes = episodesByFeed[feedUrl]
            if (episodes == null) {
                episodes = pipelineRepository.getEpisodes(baseUrl, feedUrl)
                episodesByFeed[feedUrl] = episodes!!
            }
            val target = normalizeTitle(nowPlaying.itemName)
            val match = episodes.find { normalizeTitle(it.title) == target }
            if (match == null) {
                _stage.value = SpotifyStage.NoMatch(nowPlaying)
                return
            }

            matchedTitle = nowPlaying.itemName
            val jobId = pipelineRepository.createJob(baseUrl, feedUrl, match.index, null, "en")
            _stage.value = SpotifyStage.Preparing(match, jobId, "pending")
            startJobPolling(baseUrl, match, jobId)
        } catch (e: Exception) {
            _stage.value = SpotifyStage.Error(e.message ?: "unknown error")
        }
    }

    private fun startJobPolling(baseUrl: String, episode: EpisodeSummary, jobId: String) {
        jobPollJob?.cancel()
        jobPollJob = viewModelScope.launch {
            while (isActive) {
                delay(2000)
                try {
                    val job = pipelineRepository.getJob(baseUrl, jobId)
                    when (job.status) {
                        "done" -> {
                            val result = job.result
                            _stage.value = if (result != null) {
                                SpotifyStage.Synced(result)
                            } else {
                                SpotifyStage.Error("Job done but no result returned")
                            }
                            return@launch
                        }
                        "error" -> {
                            _stage.value = SpotifyStage.Error(job.error ?: "unknown error")
                            return@launch
                        }
                        else -> {
                            _stage.value = SpotifyStage.Preparing(episode, jobId, job.status)
                        }
                    }
                } catch (e: Exception) {
                    _stage.value = SpotifyStage.Error(e.message ?: "unknown error")
                    return@launch
                }
            }
        }
    }

    private fun stopPolling() {
        pollJob?.cancel(); pollJob = null
        tickJob?.cancel(); tickJob = null
        jobPollJob?.cancel(); jobPollJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }

    companion object {
        // Mirrors apps/web/src/SpotifySync.tsx's normalizeTitle.
        private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
        private fun normalizeTitle(title: String): String =
            title.lowercase().replace(NON_ALPHANUMERIC, " ").trim()
    }
}

class SpotifyViewModelFactory(
    private val spotifyRepository: SpotifyRepository,
    private val pipelineRepository: PipelineRepository,
    private val settings: AppSettings,
) : ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SpotifyViewModel(spotifyRepository, pipelineRepository, settings) as T
    }
}
