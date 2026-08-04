# langcast

Subtitles for podcasts, built for language learners.

langcast transcribes spoken audio in real time, translates it, and renders it
as clean, readable subtitles. Playback can be paused at any point so a single
word can be inspected: its lemma, its part of speech, and the grammatical
detail that actually matters for that word type — tense and mood for verbs,
case and gender for nouns — adapted to the language being learned.

**Status:** early development. Nothing here is stable yet.

## Why

Listening to a podcast in a language you are still learning tends to collapse
into two bad options: understand nothing, or stop constantly to look things up
in a separate app. langcast puts the lookup in the same place as the audio, and
makes it fast enough that the listening does not fall apart.

## Features

- Live transcription of playing audio
- Translation to the user's chosen language
- Word-level inspection on tap, with the detail shown chosen by word type
- Morphological analysis that respects the target language — a case table for
  German nouns, aspect for Slavic verbs, and so on
- A reading surface designed to be looked at for an hour without fatigue

## Architecture

langcast is a package, not just an app. It is the first feature of a larger
learning platform, so the parts that could be reused elsewhere are kept free
of app-specific and framework-specific code.

```
pipeline/         Python: RSS -> transcription -> translation + morphology,
                  also serves that as an API for apps/web
packages/core     transcript, token, and morphology models (TypeScript)
apps/web          React web prototype: player + tappable transcript
apps/android      not started — deprioritized until the web UX is validated
```

`core` has no dependency on the app. Adding support for a new language means
adding a `LanguageAdapter` under `packages/core/languages/<code>` — no
changes to shared code (this doesn't exist yet; `core` currently only holds
plain data types, see `CLAUDE.md`).

## Getting started

Prerequisites: Node 20+, Python 3.10+, ffmpeg on `PATH`, an OpenAI API key,
and a DeepL API key.

```bash
# backend: from pipeline/, see pipeline/README.md for full setup
langcast-pipeline-api   # serves the API apps/web talks to, on :8000

# frontend: from the repo root
npm install
npm run dev:web
```

`npm run typecheck` and `npm run lint` run across every workspace.

## Pipeline & web prototype

The core flow is validated end to end outside of any Android work:
RSS feed &rarr; episode audio &rarr; transcription &rarr; translation +
morphology (`pipeline/`, Python, see [`pipeline/README.md`](pipeline/README.md)),
fronted by a web prototype (`apps/web`, React) with a synced audio player and
tap-a-word morphology popover. `apps/web` also has a Spotify sync mode: it
follows whatever episode is actually playing in the real Spotify app (via
Spotify's official playback-state API, not by touching audio) and highlights
the matching transcript segment live — see
[`apps/web/README.md`](apps/web/README.md) for the one-time Spotify app
registration this needs. Both `pipeline/` and `apps/web` are explicitly
prototypes: the goal is to validate the UX and the approach before
committing to how Android gets built.

## Open questions

- **Morphology coverage.** Which languages ship first, and what quality bar
  counts as good enough for a learner.
- **Porting the pipeline.** `packages/core` now has TypeScript types mirroring
  the pipeline's JSON output, but the pipeline itself is still Python behind
  an API — whether/how that logic ever moves into TypeScript is still open.
- **Web vs. Android code sharing.** `apps/web` was built to validate UX, not
  as shared code for Android — whether any of it (beyond `packages/core`'s
  types) carries over is undecided.

Resolved:

- **Audio source:** Spotify does not expose a raw audio stream through its
  SDK or Web API, and capturing it via microphone or Android's media
  projection API runs into DRM blocks. langcast instead works from podcast
  RSS feeds, which expose episode audio as a plain downloadable file. This
  limits support to podcasts that publish an RSS feed, not Spotify-exclusive
  shows.
- **On-device vs. hosted ASR:** hosted (OpenAI's Whisper API) for the
  pipeline prototype, to get to a working end-to-end flow fastest. On-device
  ASR remains an option later for cost/offline reasons.
- **Following along while listening in the real Spotify app:** the audio
  itself is still off-limits (see above), but Spotify's Web API separately
  exposes playback *state* — the currently playing episode and its position
  — to an app the user has authorized. That's enough to highlight the
  matching transcript segment live without langcast ever touching audio;
  see the Spotify sync mode in `apps/web`.

## Contributing

See `CLAUDE.md` for code conventions and `docs/git-instructions.md` for the
git workflow.

## License

<TBD>