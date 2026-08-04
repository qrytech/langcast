# langcast web (prototype)

React + Vite UX prototype: RSS feed / episode picker, audio player synced to
transcript segments, tap-a-word popover for morphology. Also has a Spotify
sync mode that follows whatever episode you're actually playing in the real
Spotify app, instead of playing audio itself.

Built to validate the UX before an Android rewrite — not meant to be
code-shared with Android. See `CLAUDE.md` at the repo root for conventions.

## Setup

```bash
npm install    # from the repo root — this is an npm workspace
npm run dev:web
```

Needs the pipeline API running separately on `127.0.0.1:8000` — see
`pipeline/README.md`.

## Modes

- **Manual (own player):** paste an RSS feed URL, pick an episode, the app
  transcribes it and plays the audio itself with synced highlighting.
- **Spotify sync:** connects to your Spotify account and follows whatever
  episode you're playing there — this app never touches Spotify's audio
  (that's DRM-blocked), it only reads the official "currently playing"
  endpoint (episode name + playback position) and matches it against the
  same RSS feed's episodes by title.

### Enabling Spotify sync

Spotify sync needs your own Spotify app registration (Spotify requires every
integration to have one — there's no shared/default one to point at):

1. Go to the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard)
   and log in with your Spotify account.
2. Create an app (any name/description).
3. In the app's settings, add a **Redirect URI**: `http://127.0.0.1:5173/`
   (must match `VITE_SPOTIFY_REDIRECT_URI` below exactly). Spotify rejects
   `localhost` as insecure — it has to be the literal loopback IP or
   `https://`. The dev server is configured (`vite.config.ts`) to bind to
   `127.0.0.1` explicitly so this actually works.
4. Copy the **Client ID** from the app's settings.
5. New apps start in "Development mode", which only works for Spotify
   accounts explicitly added under the app's **User Management** — add
   whichever Spotify account you'll test with if it isn't already the
   account that created the app.
6. Copy `.env.example` to `.env` and fill in:
   ```
   VITE_SPOTIFY_CLIENT_ID=<your client id>
   VITE_SPOTIFY_REDIRECT_URI=http://127.0.0.1:5173/
   ```
7. Restart `npm run dev:web` (env vars are only read at startup).

No client secret is needed — this uses Authorization Code + PKCE, which is
designed for browser apps that can't keep a secret.
