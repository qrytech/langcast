from __future__ import annotations

import feedparser

from .models import Episode


def fetch_episodes(feed_url: str) -> list[Episode]:
    """Parse a podcast RSS feed and return episodes that have an audio enclosure.

    `feed_url` may be a URL or a local path/raw XML string — feedparser
    handles all three, which is convenient for tests.
    """
    parsed = feedparser.parse(feed_url)
    if parsed.bozo and not parsed.entries:
        raise ValueError(f"Could not parse RSS feed: {parsed.get('bozo_exception')}")

    episodes: list[Episode] = []
    for entry in parsed.entries:
        audio_url = _find_audio_enclosure(entry)
        if audio_url is None:
            continue
        episodes.append(
            Episode(
                title=entry.get("title", "untitled"),
                audio_url=audio_url,
                published=entry.get("published"),
                guid=entry.get("id"),
            )
        )
    return episodes


def _find_audio_enclosure(entry) -> str | None:
    for link in entry.get("links", []):
        if link.get("rel") == "enclosure" and link.get("type", "").startswith("audio"):
            return link.get("href")
    return None
