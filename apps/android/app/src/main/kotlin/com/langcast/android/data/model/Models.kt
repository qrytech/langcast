package com.langcast.android.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Field-for-field mirror of the JSON wire format produced by
 * pipeline/src/langcast_pipeline/models.py (see also
 * packages/core/src/index.ts, the TypeScript equivalent used by apps/web).
 * If the Python models change, update all three together.
 */

@Serializable
data class Token(
    val surface: String,
    val lemma: String,
    val upos: String,
    val feats: Map<String, String> = emptyMap(),
)

@Serializable
data class Segment(
    val start: Double,
    val end: Double,
    @SerialName("source_text") val sourceText: String,
    @SerialName("translated_text") val translatedText: String? = null,
    val tokens: List<Token> = emptyList(),
)

@Serializable
data class Episode(
    val title: String,
    @SerialName("audio_url") val audioUrl: String,
    val published: String? = null,
    val guid: String? = null,
)

@Serializable
data class Transcript(
    val episode: Episode,
    @SerialName("source_lang") val sourceLang: String,
    @SerialName("target_lang") val targetLang: String,
    val segments: List<Segment> = emptyList(),
)

@Serializable
data class EpisodeSummary(
    val index: Int,
    val title: String,
    val published: String? = null,
    @SerialName("audio_url") val audioUrl: String,
)

@Serializable
data class Job(
    val status: String,
    val result: Transcript? = null,
    val error: String? = null,
)
