import pytest

from langcast_pipeline.rss import fetch_episodes

SAMPLE_FEED = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0">
  <channel>
    <title>Sample Podcast</title>
    <item>
      <title>Episode 2</title>
      <guid>ep-2</guid>
      <pubDate>Sun, 26 Jul 2026 10:00:00 GMT</pubDate>
      <enclosure url="https://example.com/ep2.mp3" type="audio/mpeg" length="123" />
    </item>
    <item>
      <title>Episode 1</title>
      <guid>ep-1</guid>
      <pubDate>Sun, 19 Jul 2026 10:00:00 GMT</pubDate>
      <enclosure url="https://example.com/ep1.mp3" type="audio/mpeg" length="456" />
    </item>
    <item>
      <title>Show notes only, no audio</title>
      <guid>ep-0</guid>
    </item>
  </channel>
</rss>
"""


def test_fetch_episodes_extracts_audio_enclosures_in_feed_order():
    episodes = fetch_episodes(SAMPLE_FEED)

    assert [e.title for e in episodes] == ["Episode 2", "Episode 1"]
    assert episodes[0].audio_url == "https://example.com/ep2.mp3"
    assert episodes[0].guid == "ep-2"


def test_fetch_episodes_skips_entries_without_audio_enclosure():
    episodes = fetch_episodes(SAMPLE_FEED)
    assert all("no audio" not in e.title for e in episodes)


def test_fetch_episodes_raises_on_unparseable_feed():
    with pytest.raises(ValueError):
        fetch_episodes("not xml at all")
