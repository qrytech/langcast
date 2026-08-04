# langcast

Android app: live transcription and translation of podcasts, with tappable
words that reveal morphological detail (verb forms, noun cases, etc.).

This is one feature of a larger language-learning app that will be built
around it. Core logic must stay framework-agnostic and extractable.

## Stack

<!-- Fill this in — it prevents more wrong guesses than anything else here. -->

- Language: TypeScript
- App framework: React + Vite for the web prototype (`apps/web`). Android
  framework (native / React Native) still undecided — the web app is meant
  to validate UX first, not to be shared code with Android.
- Package manager: npm workspaces
- ASR: OpenAI Whisper API — hosted (validated in `pipeline/`)
- Morphological analysis: Stanza (Universal Dependencies) — hosted, called
  from the Python `pipeline/` service (validated in `pipeline/`)
- Testing: not yet wired for `packages/core` / `apps/web` (only `pipeline/`
  has tests so far, via pytest)

## Structure

- `pipeline/` — Python service: RSS &rarr; transcription &rarr; translation +
  morphology. Started as a disposable prototype, now doubles as the backend
  for `apps/web` (`langcast_pipeline.server`, FastAPI) — episode listing is
  synchronous, transcription/translation/morphology runs as a background job
  polled by the client. Not built with the constraints below; see
  `pipeline/README.md` for its own conventions.
- `packages/core` — transcript, token, and morphology models, currently typed
  to match `pipeline/`'s JSON output field-for-field (including snake_case).
  No React, no platform APIs. `Token.feats` is a flat `Record<string, string>`
  for now, not yet the discriminated union the conventions below call for —
  revisit once a second language surfaces real per-language shape
  differences worth encoding in the type.
- `apps/web` — React + Vite prototype: RSS feed / episode picker, audio
  player synced to transcript segments, tap-a-word popover for morphology.
  Also has a Spotify sync mode (`SpotifySync.tsx`, `spotify.ts`) that follows
  playback in the real Spotify app via its official "currently playing" API
  (OAuth + polling `progress_ms`) instead of playing audio itself — no
  DRM/capture concerns, since no audio is touched. See `apps/web/README.md`
  for the Spotify app registration required to enable it. Meant to validate
  the UX before an Android rewrite, not to share code with it.

Not yet started:

- `packages/ui` — presentation. Receives data via props; does no fetching and
  no language logic. May not be needed if `apps/web` isn't code-shared with
  Android.
- `apps/android` — app shell, permissions, audio capture, navigation.
  Deprioritized for now — the web prototype is being validated first.

Rules:

- `core` never imports from `ui` or `apps`.
- Every package exposes its public API through `src/index.ts`. Deep imports
  into another package's internals are not allowed.

## Commands

- `npm run typecheck` — run after every series of changes (runs per-workspace)
- `npm run lint`
- `npm run dev:web` — starts the `apps/web` dev server; needs
  `pipeline/`'s FastAPI server running separately (`langcast-pipeline-api`
  from an activated `pipeline/.venv`, or `uvicorn langcast_pipeline.server:app`)
  on `127.0.0.1:8000`
- Root `npm test` is wired but there's nothing to run yet — `packages/core`
  and `apps/web` have no tests

## Conventions

- Named imports: `import { foo } from 'bar'`
- Code, comments, and commit messages in English
- A `Token` always carries: surface form, lemma, POS tag, and features
- Language-specific features are a discriminated union keyed on `lang`, not a
  loose `Record<string, string>`
- New languages are added under `packages/core/languages/<code>` and implement
  `LanguageAdapter`. No `if (lang === ...)` chains in shared code.
- POS tags follow Universal Dependencies (validated in `pipeline/` via
  Stanza) — do not invent tag names

## Do not

- Put language logic in components
- Add dependencies to `core` without asking
- Reach into another package's internal files
- Introduce a second shape for transcript data — extend the existing model

## Related docs

- Git workflow: `docs/git-instructions.md`
- Project overview: `README.md`