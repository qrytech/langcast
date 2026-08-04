from __future__ import annotations

import re
from pathlib import Path

from openai import OpenAI

from .models import Segment

# Whisper segments speech by pause/audio heuristics, not by sentence — a
# sentence can end up split across two segments (or across two chunks, for
# episodes long enough to need chunking). Translating a fragment on its own
# reads much worse than translating the whole sentence, so segments get
# re-merged up to the next sentence-ending punctuation before translation.
_SENTENCE_END_RE = re.compile(r"[.!?…][\"'\)\]]*$")
_MAX_MERGED_DURATION = 20.0  # seconds; safety valve if punctuation never shows up


def merge_into_sentences(segments: list[Segment]) -> list[Segment]:
    merged: list[Segment] = []
    buffer_text: list[str] = []
    buffer_start: float | None = None
    buffer_end = 0.0

    for seg in segments:
        if not seg.source_text:
            continue
        if buffer_start is None:
            buffer_start = seg.start
        buffer_text.append(seg.source_text)
        buffer_end = seg.end

        ends_sentence = bool(_SENTENCE_END_RE.search(seg.source_text.strip()))
        too_long = (buffer_end - buffer_start) >= _MAX_MERGED_DURATION
        if ends_sentence or too_long:
            merged.append(Segment(start=buffer_start, end=buffer_end, source_text=" ".join(buffer_text)))
            buffer_text = []
            buffer_start = None

    if buffer_text and buffer_start is not None:
        merged.append(Segment(start=buffer_start, end=buffer_end, source_text=" ".join(buffer_text)))

    return merged


def transcribe_chunks(
    chunks: list[tuple[Path, float]],
    client: OpenAI,
    language: str | None = None,
) -> tuple[list[Segment], str | None]:
    """Transcribe each audio chunk and merge the results into one segment list.

    `language` is a hint (ISO 639-1 code) passed to the API; if omitted, every
    chunk is transcribed with auto-detection. The API's `language` parameter
    only accepts ISO-639-1 codes, but the `language` it *returns* on a
    transcription result is a full English name (e.g. "turkish") — that
    return value must never be fed back in as the next chunk's hint.
    """
    all_segments: list[Segment] = []
    detected_language = language

    for chunk_path, offset in chunks:
        with open(chunk_path, "rb") as f:
            result = client.audio.transcriptions.create(
                model="whisper-1",
                file=f,
                response_format="verbose_json",
                language=language,
            )
        detected_language = detected_language or getattr(result, "language", None)
        for seg in result.segments:
            all_segments.append(
                Segment(
                    start=seg.start + offset,
                    end=seg.end + offset,
                    source_text=seg.text.strip(),
                )
            )

    return all_segments, detected_language
