package com.langcast.android.data.repository

import com.langcast.android.data.model.EpisodeSummary
import com.langcast.android.data.model.Job
import com.langcast.android.data.remote.JobRequest
import com.langcast.android.data.remote.PipelineApi
import java.net.URLEncoder

/**
 * Wraps PipelineApi with URL construction against a runtime-provided
 * baseUrl (see AppSettings) — mirrors apps/web/src/api.ts's four endpoints
 * exactly (GET /episodes, POST /jobs, GET /jobs/{id}, GET /resolve-feed).
 */
class PipelineRepository(private val api: PipelineApi) {

    suspend fun getEpisodes(baseUrl: String, feedUrl: String): List<EpisodeSummary> =
        api.getEpisodes("$baseUrl/episodes?feed_url=${encode(feedUrl)}")

    suspend fun createJob(
        baseUrl: String,
        feedUrl: String,
        episodeIndex: Int,
        sourceLang: String?,
        targetLang: String,
    ): String =
        api.createJob(
            "$baseUrl/jobs",
            JobRequest(
                feedUrl = feedUrl,
                episodeIndex = episodeIndex,
                sourceLang = sourceLang,
                targetLang = targetLang,
            ),
        ).jobId

    suspend fun getJob(baseUrl: String, jobId: String): Job =
        api.getJob("$baseUrl/jobs/$jobId")

    suspend fun resolveFeed(baseUrl: String, showName: String): String =
        api.resolveFeed("$baseUrl/resolve-feed?show_name=${encode(showName)}").feedUrl

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
