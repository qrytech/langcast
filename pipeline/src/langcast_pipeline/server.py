from __future__ import annotations

import dataclasses
import hashlib
import json
import threading
import uuid
from pathlib import Path
from typing import Literal

from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from .config import Config
from .directory import find_feed_url
from .pipeline import run
from .rss import fetch_episodes

app = FastAPI(title="langcast pipeline API")

# Local prototype only: the web app runs on a different dev-server port, so
# every origin is allowed rather than hardcoding one.
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

JobStatus = Literal["pending", "running", "done", "error"]

# In-memory job store: fine for a single-process local prototype, not for
# anything that needs to survive a restart or run across multiple workers.
_jobs: dict[str, dict] = {}

# Completed transcripts are also written to disk keyed by (feed, episode,
# languages), so re-requesting the same episode — e.g. Spotify sync losing
# and re-matching playback — reuses the result instead of re-downloading and
# re-transcribing from scratch. Survives server restarts too.
_TRANSCRIPTS_CACHE_DIR = Path(".cache") / "transcripts"

# Show name -> resolved feed URL, so repeated lookups (e.g. every time
# Spotify sync re-matches the same show) don't hit iTunes's search API again.
_feed_url_cache: dict[str, str] = {}


def _cache_key(req: JobRequest) -> str:
    raw = f"{req.feed_url}|{req.episode_index}|{req.source_lang or ''}|{req.target_lang}"
    return hashlib.sha256(raw.encode("utf-8")).hexdigest()


def _cached_result_path(key: str) -> Path:
    return _TRANSCRIPTS_CACHE_DIR / f"{key}.json"


class JobRequest(BaseModel):
    feed_url: str
    episode_index: int = 0
    source_lang: str | None = None
    target_lang: str = "en"


class EpisodeSummary(BaseModel):
    index: int
    title: str
    published: str | None
    audio_url: str


@app.get("/episodes", response_model=list[EpisodeSummary])
def list_episodes(feed_url: str) -> list[EpisodeSummary]:
    try:
        episodes = fetch_episodes(feed_url)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return [
        EpisodeSummary(index=i, title=e.title, published=e.published, audio_url=e.audio_url)
        for i, e in enumerate(episodes)
    ]


@app.get("/resolve-feed")
def resolve_feed(show_name: str) -> dict:
    if show_name not in _feed_url_cache:
        feed_url = find_feed_url(show_name)
        if not feed_url:
            raise HTTPException(status_code=404, detail=f"No RSS feed found for show '{show_name}'")
        _feed_url_cache[show_name] = feed_url
    return {"feed_url": _feed_url_cache[show_name]}


@app.post("/jobs")
def create_job(req: JobRequest) -> dict:
    key = _cache_key(req)
    cached_path = _cached_result_path(key)
    if cached_path.exists():
        # Reuse the cached job_id slot too, so a second request while the
        # first is still writing the file doesn't race past a partial read.
        if _jobs.get(key, {}).get("status") != "done":
            _jobs[key] = {"status": "done", "result": json.loads(cached_path.read_text(encoding="utf-8"))}
        return {"job_id": key}

    job_id = uuid.uuid4().hex
    _jobs[job_id] = {"status": "pending"}
    thread = threading.Thread(target=_run_job, args=(job_id, req, key), daemon=True)
    thread.start()
    return {"job_id": job_id}


def _run_job(job_id: str, req: JobRequest, cache_key: str) -> None:
    _jobs[job_id] = {"status": "running"}
    try:
        config = Config.from_env()
        transcript = run(
            feed_url=req.feed_url,
            episode_index=req.episode_index,
            source_lang=req.source_lang,
            target_lang=req.target_lang,
            cache_dir=Path(".cache") / "jobs" / job_id,
            config=config,
        )
        result = dataclasses.asdict(transcript)
        _jobs[job_id] = {"status": "done", "result": result}
        _TRANSCRIPTS_CACHE_DIR.mkdir(parents=True, exist_ok=True)
        _cached_result_path(cache_key).write_text(json.dumps(result, ensure_ascii=False), encoding="utf-8")
    except Exception as exc:  # the job's own thread — must not raise into the void
        _jobs[job_id] = {"status": "error", "error": str(exc)}


@app.get("/jobs/{job_id}")
def get_job(job_id: str) -> dict:
    job = _jobs.get(job_id)
    if job is None:
        raise HTTPException(status_code=404, detail="unknown job")
    return job


def serve() -> None:
    import uvicorn

    # 0.0.0.0 so the Android app (physical phone on the same LAN, or the
    # emulator's 10.0.2.2 alias) can reach this — 127.0.0.1 only accepts
    # connections from this machine itself.
    uvicorn.run("langcast_pipeline.server:app", host="0.0.0.0", port=8000, reload=True)
