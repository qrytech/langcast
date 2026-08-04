from __future__ import annotations

import math
from pathlib import Path

import requests

# The hosted transcription API rejects files above this size, so episodes
# larger than this get split into chunks first.
MAX_UPLOAD_BYTES = 25 * 1024 * 1024
CHUNK_MS = 10 * 60 * 1000  # 10 minutes


def download_audio(url: str, dest_dir: Path) -> Path:
    dest_dir.mkdir(parents=True, exist_ok=True)
    filename = url.split("?")[0].rstrip("/").split("/")[-1] or "episode.mp3"
    dest_path = dest_dir / filename
    with requests.get(url, stream=True, timeout=60) as resp:
        resp.raise_for_status()
        with open(dest_path, "wb") as f:
            for chunk in resp.iter_content(chunk_size=1 << 20):
                f.write(chunk)
    return dest_path


def chunk_audio(path: Path, dest_dir: Path) -> list[tuple[Path, float]]:
    """Split audio into pieces small enough for the transcription API.

    Returns a list of (chunk_path, start_offset_seconds) so callers can shift
    per-chunk timestamps back into the timeline of the full episode.
    Requires ffmpeg on PATH (via pydub) when splitting is actually needed.
    """
    if path.stat().st_size <= MAX_UPLOAD_BYTES:
        return [(path, 0.0)]

    from pydub import AudioSegment  # imported lazily: only needed for long episodes

    audio = AudioSegment.from_file(path)
    duration_ms = len(audio)
    n_chunks = math.ceil(duration_ms / CHUNK_MS)
    dest_dir.mkdir(parents=True, exist_ok=True)

    chunks: list[tuple[Path, float]] = []
    for i in range(n_chunks):
        start_ms = i * CHUNK_MS
        end_ms = min(start_ms + CHUNK_MS, duration_ms)
        chunk_path = dest_dir / f"{path.stem}_chunk{i:03d}.mp3"
        audio[start_ms:end_ms].export(chunk_path, format="mp3")
        chunks.append((chunk_path, start_ms / 1000))
    return chunks
