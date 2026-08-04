from __future__ import annotations

import requests

_ITUNES_SEARCH_URL = "https://itunes.apple.com/search"


def find_feed_url(show_name: str) -> str | None:
    """Resolve a podcast's RSS feed URL from its show name via Apple's
    iTunes Search API (public, unauthenticated).

    Needed because Spotify's API tells us what show/episode is currently
    playing but never exposes the underlying RSS feed — this is how we map
    "whatever's playing right now" back to a feed our own pipeline can
    consume, for shows we haven't been told the feed for up front.
    """
    resp = requests.get(
        _ITUNES_SEARCH_URL,
        params={"term": show_name, "media": "podcast", "entity": "podcast", "limit": 5},
        timeout=10,
    )
    resp.raise_for_status()
    results = resp.json().get("results", [])
    if not results:
        return None

    normalized = show_name.strip().lower()
    for result in results:
        if result.get("collectionName", "").strip().lower() == normalized:
            return result.get("feedUrl")
    return results[0].get("feedUrl")
