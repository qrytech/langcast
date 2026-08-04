from __future__ import annotations

from pathlib import Path

from openai import OpenAI

from .audio import chunk_audio, download_audio
from .config import Config
from .models import Transcript
from .morphology import annotate_segments
from .rss import fetch_episodes
from .transcribe import merge_into_sentences, transcribe_chunks
from .translate import translate_segments


def run(
    feed_url: str,
    episode_index: int,
    source_lang: str | None,
    target_lang: str,
    cache_dir: Path,
    config: Config,
) -> Transcript:
    episodes = fetch_episodes(feed_url)
    if not episodes:
        raise ValueError("Feed has no episodes with an audio enclosure")
    if episode_index >= len(episodes):
        raise IndexError(f"Feed only has {len(episodes)} episodes")
    episode = episodes[episode_index]

    audio_path = download_audio(episode.audio_url, cache_dir / "audio")
    chunks = chunk_audio(audio_path, cache_dir / "chunks")

    client = OpenAI(api_key=config.openai_api_key)
    segments, detected_lang = transcribe_chunks(chunks, client, language=source_lang)
    segments = merge_into_sentences(segments)

    resolved_source_lang = source_lang or detected_lang
    if not resolved_source_lang:
        raise ValueError("Could not determine source language; pass --source-lang explicitly")

    translate_segments(segments, resolved_source_lang, target_lang, config.deepl_api_key)
    annotate_segments(segments, resolved_source_lang)

    return Transcript(
        episode=episode,
        source_lang=resolved_source_lang,
        target_lang=target_lang,
        segments=segments,
    )
