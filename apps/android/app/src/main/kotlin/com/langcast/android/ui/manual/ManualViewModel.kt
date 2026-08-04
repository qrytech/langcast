package com.langcast.android.ui.manual

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.langcast.android.data.model.EpisodeSummary
import com.langcast.android.data.model.Transcript
import com.langcast.android.data.repository.PipelineRepository
import com.langcast.android.data.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job as CoroutineJob

sealed interface ManualStage {
    data object Form : ManualStage
    data class Episodes(val episodes: List<EpisodeSummary>) : ManualStage
    data class Running(val jobId: String, val status: String) : ManualStage
    data class Done(val transcript: Transcript) : ManualStage
    data class Error(val message: String) : ManualStage
}

class ManualViewModel(
    private val repository: PipelineRepository,
    private val settings: AppSettings,
) : ViewModel() {

    var feedUrl by mutableStateOf("https://anchor.fm/s/c912b50/podcast/rss")
        private set
    var sourceLang by mutableStateOf("")
        private set
    var targetLang by mutableStateOf("en")
        private set
    var loadingEpisodes by mutableStateOf(false)
        private set

    private val _stage = MutableStateFlow<ManualStage>(ManualStage.Form)
    val stage: StateFlow<ManualStage> = _stage.asStateFlow()

    private var pollJob: CoroutineJob? = null

    fun updateFeedUrl(value: String) { feedUrl = value }
    fun updateSourceLang(value: String) { sourceLang = value }
    fun updateTargetLang(value: String) { targetLang = value }

    fun fetchEpisodes() {
        viewModelScope.launch {
            loadingEpisodes = true
            try {
                val baseUrl = settings.backendBaseUrl.first()
                    ?: throw IllegalStateException("Backend URL not configured")
                val episodes = repository.getEpisodes(baseUrl, feedUrl)
                _stage.value = ManualStage.Episodes(episodes)
            } catch (e: Exception) {
                _stage.value = ManualStage.Error(e.message ?: "unknown error")
            } finally {
                loadingEpisodes = false
            }
        }
    }

    fun transcribe(episodeIndex: Int) {
        pollJob?.cancel()
        viewModelScope.launch {
            try {
                val baseUrl = settings.backendBaseUrl.first()
                    ?: throw IllegalStateException("Backend URL not configured")
                val jobId = repository.createJob(
                    baseUrl = baseUrl,
                    feedUrl = feedUrl,
                    episodeIndex = episodeIndex,
                    sourceLang = sourceLang.ifBlank { null },
                    targetLang = targetLang,
                )
                _stage.value = ManualStage.Running(jobId, "pending")
                pollJob = launch {
                    while (isActive) {
                        delay(2000)
                        try {
                            val job = repository.getJob(baseUrl, jobId)
                            when (job.status) {
                                "done" -> {
                                    val result = job.result
                                    _stage.value = if (result != null) {
                                        ManualStage.Done(result)
                                    } else {
                                        ManualStage.Error("Job done but no result returned")
                                    }
                                    return@launch
                                }
                                "error" -> {
                                    _stage.value = ManualStage.Error(job.error ?: "unknown error")
                                    return@launch
                                }
                                else -> {
                                    _stage.value = ManualStage.Running(jobId, job.status)
                                }
                            }
                        } catch (e: Exception) {
                            _stage.value = ManualStage.Error(e.message ?: "unknown error")
                            return@launch
                        }
                    }
                }
            } catch (e: Exception) {
                _stage.value = ManualStage.Error(e.message ?: "unknown error")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
    }
}

class ManualViewModelFactory(
    private val repository: PipelineRepository,
    private val settings: AppSettings,
) : ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return ManualViewModel(repository, settings) as T
    }
}
