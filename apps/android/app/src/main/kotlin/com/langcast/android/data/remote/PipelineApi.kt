package com.langcast.android.data.remote

import com.langcast.android.data.model.EpisodeSummary
import com.langcast.android.data.model.Job
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Talks to pipeline/src/langcast_pipeline/server.py. The backend's base URL
 * is a user-editable LAN IP (see AppSettings), not a fixed host, so every
 * method takes a full @Url rather than relying on Retrofit's fixed baseUrl.
 */
interface PipelineApi {
    @GET
    suspend fun getEpisodes(@Url url: String): List<EpisodeSummary>

    @POST
    suspend fun createJob(@Url url: String, @Body req: JobRequest): CreateJobResponse

    @GET
    suspend fun getJob(@Url url: String): Job

    @GET
    suspend fun resolveFeed(@Url url: String): ResolveFeedResponse
}

@Serializable
data class JobRequest(
    @SerialName("feed_url") val feedUrl: String,
    @SerialName("episode_index") val episodeIndex: Int,
    @SerialName("source_lang") val sourceLang: String? = null,
    @SerialName("target_lang") val targetLang: String = "en",
)

@Serializable
data class CreateJobResponse(@SerialName("job_id") val jobId: String)

@Serializable
data class ResolveFeedResponse(@SerialName("feed_url") val feedUrl: String)
