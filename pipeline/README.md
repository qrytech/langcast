# langcast pipeline (prototype)

A standalone Python pipeline that validates the core langcast flow end to end,
independent of any app shell:

```
RSS feed -> episode audio -> transcription -> translation + morphology
```

This exists to prove out the approach before it's ported into the app. It is
not the final architecture — see [Design notes](#design-notes) below.

## Why RSS, and why Python

Spotify does not expose raw audio through its SDK or Web API, so this
pipeline works from podcast RSS feeds instead: every episode's audio
enclosure is a plain, downloadable file. This sidesteps DRM/capture issues
entirely, at the cost of only supporting podcasts that publish an RSS feed
(not proprietary Spotify-only shows).

The pipeline is Python rather than the TypeScript used in `CLAUDE.md`'s
`packages/core`, because the ASR/NLP ecosystem it depends on
(faster processing, morphological taggers) is strongest there. Once the
approach is validated, the parts worth keeping get ported into
`packages/core` — this directory is deliberately disposable.

## Prerequisites

- Python 3.10+
- [ffmpeg](https://ffmpeg.org/) on `PATH` — only needed for episodes that
  exceed the transcription API's upload size limit and have to be chunked
  (see `audio.py`)
- An [OpenAI](https://platform.openai.com/) API key (hosted Whisper
  transcription)
- A [DeepL](https://www.deepl.com/pro-api) API key (translation)

## Setup

```bash
cd pipeline
python -m venv .venv
.venv/Scripts/activate        # .venv/bin/activate on macOS/Linux
pip install -e ".[dev]"
cp .env.example .env          # fill in OPENAI_API_KEY and DEEPL_API_KEY
```

The first run for a given language downloads a Stanza model
(`stanza.download(...)` runs automatically); expect a one-time delay and disk
usage per language.

## Usage

```bash
langcast-pipeline "https://example.com/podcast/feed.xml" \
  --episode 0 \
  --source-lang de \
  --target-lang en \
  --out transcript.json
```

- `--episode` is the index into the feed (0 = most recent entry with audio).
- `--source-lang` can be omitted; Whisper's detected language is used instead.
- Output is JSON: episode metadata plus a list of segments, each with
  `start`/`end` timestamps, `source_text`, `translated_text`, and a `tokens`
  list (`surface`, `lemma`, `upos`, `feats`) from Universal Dependencies
  morphological analysis.

## Running tests

```bash
pytest
```

Tests only cover pure logic (RSS parsing, language-code mapping, feature
string parsing) — nothing that needs network access, API keys, or ffmpeg.

## Design notes

- **Chunking:** episodes over 25 MB are split into 10-minute chunks
  (`audio.py`) and transcribed independently, then timestamps are shifted
  back into the full episode's timeline. Each chunk is a separate API call
  with no shared context.
- **Translation is per-segment**, not batched across the whole transcript, so
  DeepL sees no cross-segment context. Fine for subtitle-length segments;
  revisit if quality suffers on very short ones.
- **Language coverage** is limited to what's mapped in `translate.py`
  (DeepL codes) and `morphology.py` (Stanza codes) — both are small,
  explicit dictionaries by design (see `CLAUDE.md`: no language `if` chains
  in shared code). Add entries there for new languages.
- **Morphology** uses Stanza rather than spaCy because its output is
  natively Universal Dependencies (UPOS + `feats` string), matching the tag
  set langcast has already committed to.
