from __future__ import annotations

import argparse
import dataclasses
import json
import sys
from pathlib import Path

from .config import Config
from .pipeline import run


def main() -> None:
    parser = argparse.ArgumentParser(
        description="langcast pipeline: RSS -> transcription -> translation + morphology"
    )
    parser.add_argument("feed_url", help="RSS feed URL of the podcast")
    parser.add_argument("--episode", type=int, default=0, help="Episode index in the feed, 0 = most recent")
    parser.add_argument("--source-lang", default=None, help="Source language code (e.g. de). Auto-detected if omitted")
    parser.add_argument("--target-lang", default="en", help="Target language for translation (default: en)")
    parser.add_argument("--cache-dir", default=".cache", help="Directory for downloaded audio and chunks")
    parser.add_argument("--out", default=None, help="Path to write JSON output. Defaults to stdout")
    args = parser.parse_args()

    config = Config.from_env()
    transcript = run(
        feed_url=args.feed_url,
        episode_index=args.episode,
        source_lang=args.source_lang,
        target_lang=args.target_lang,
        cache_dir=Path(args.cache_dir),
        config=config,
    )

    output = json.dumps(dataclasses.asdict(transcript), ensure_ascii=False, indent=2)
    if args.out:
        Path(args.out).write_text(output, encoding="utf-8")
    else:
        # Non-Latin transcripts (Turkish, Russian, ...) can exceed what the
        # default Windows console codepage can print.
        sys.stdout.reconfigure(encoding="utf-8")
        print(output)


if __name__ == "__main__":
    main()
