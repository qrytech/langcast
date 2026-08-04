import { useEffect, useRef, useState } from 'react'
import type { EpisodeSummary, Transcript } from '@langcast/core'
import { createJob, fetchEpisodes, fetchJob, resolveFeed } from './api'
import { TranscriptView } from './TranscriptView'
import {
  clearTokens,
  exchangeCodeForToken,
  fetchCurrentlyPlaying,
  getValidAccessToken,
  isSpotifyConfigured,
  redirectToSpotifyAuthorize,
  type CurrentlyPlaying,
} from './spotify'

function normalizeTitle(title: string): string {
  return title
    .toLowerCase()
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim()
}

type Stage =
  | { name: 'waiting'; nowPlaying: CurrentlyPlaying | null }
  | { name: 'no-feed'; showName: string }
  | { name: 'no-match'; nowPlaying: CurrentlyPlaying }
  | { name: 'preparing'; episode: EpisodeSummary; jobId: string; status: string }
  | { name: 'synced'; transcript: Transcript }
  | { name: 'error'; message: string }

export function SpotifySync() {
  const [connected, setConnected] = useState<boolean | null>(null) // null while checking
  const [stage, setStage] = useState<Stage>({ name: 'waiting', nowPlaying: null })
  const [displayTime, setDisplayTime] = useState(0)

  const episodesByFeedRef = useRef<Map<string, EpisodeSummary[]>>(new Map())
  const feedUrlByShowRef = useRef<Map<string, string>>(new Map())
  const matchedTitleRef = useRef<string | null>(null)
  const syncAnchorRef = useRef({ progressMs: 0, fetchedAt: Date.now(), isPlaying: false })

  // Spotify's OAuth redirect lands back here with ?code=... — finish the PKCE
  // exchange, then clean the URL so a refresh doesn't try to reuse the code.
  useEffect(() => {
    const code = new URLSearchParams(window.location.search).get('code')
    if (code) {
      exchangeCodeForToken(code)
        .then(() => setConnected(true))
        .catch((err) => setStage({ name: 'error', message: (err as Error).message }))
        .finally(() => window.history.replaceState({}, '', window.location.pathname))
    } else {
      void getValidAccessToken().then((token) => setConnected(Boolean(token)))
    }
  }, [])

  // Poll Spotify's playback state, match it to a feed episode, and kick off
  // (or reuse) a transcription job for it.
  useEffect(() => {
    if (!connected) return
    const interval = setInterval(async () => {
      try {
        const token = await getValidAccessToken()
        if (!token) {
          setConnected(false)
          return
        }
        const nowPlaying = await fetchCurrentlyPlaying(token)
        if (!nowPlaying || nowPlaying.type !== 'episode' || !nowPlaying.itemName) {
          matchedTitleRef.current = null
          setStage({ name: 'waiting', nowPlaying })
          return
        }
        syncAnchorRef.current = {
          progressMs: nowPlaying.progressMs,
          fetchedAt: Date.now(),
          isPlaying: nowPlaying.isPlaying,
        }

        if (matchedTitleRef.current === nowPlaying.itemName) return // already matched/processing

        const showName = nowPlaying.showName
        if (!showName) {
          setStage({ name: 'no-match', nowPlaying })
          return
        }

        let feedUrl = feedUrlByShowRef.current.get(showName)
        if (!feedUrl) {
          try {
            feedUrl = await resolveFeed(showName)
            feedUrlByShowRef.current.set(showName, feedUrl)
          } catch {
            setStage({ name: 'no-feed', showName })
            return
          }
        }

        let episodes = episodesByFeedRef.current.get(feedUrl)
        if (!episodes) {
          episodes = await fetchEpisodes(feedUrl)
          episodesByFeedRef.current.set(feedUrl, episodes)
        }
        const target = normalizeTitle(nowPlaying.itemName)
        const match = episodes.find((ep) => normalizeTitle(ep.title) === target)
        if (!match) {
          setStage({ name: 'no-match', nowPlaying })
          return
        }

        matchedTitleRef.current = nowPlaying.itemName
        const jobId = await createJob({ feedUrl, episodeIndex: match.index, targetLang: 'en' })
        setStage({ name: 'preparing', episode: match, jobId, status: 'pending' })
      } catch (err) {
        setStage({ name: 'error', message: (err as Error).message })
      }
    }, 2000)
    return () => clearInterval(interval)
  }, [connected])

  // Poll the transcription job while it's running.
  useEffect(() => {
    if (stage.name !== 'preparing') return
    const jobId = stage.jobId
    const interval = setInterval(async () => {
      try {
        const job = await fetchJob(jobId)
        if (job.status === 'done' && job.result) {
          setStage({ name: 'synced', transcript: job.result })
        } else if (job.status === 'error') {
          setStage({ name: 'error', message: job.error ?? 'unknown error' })
        } else {
          setStage((prev) => (prev.name === 'preparing' ? { ...prev, status: job.status } : prev))
        }
      } catch (err) {
        setStage({ name: 'error', message: (err as Error).message })
      }
    }, 2000)
    return () => clearInterval(interval)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [stage.name === 'preparing' ? stage.jobId : null])

  // Interpolate smoothly between the ~2s Spotify polls instead of jumping —
  // but only while actually playing. While paused, progressMs is frozen, so
  // adding elapsed wall-clock time would drift forward until the next poll
  // snapped it back, flickering across whatever segment boundary it drifted
  // past.
  useEffect(() => {
    if (stage.name !== 'synced') return
    const interval = setInterval(() => {
      const { progressMs, fetchedAt, isPlaying } = syncAnchorRef.current
      const elapsed = isPlaying ? Date.now() - fetchedAt : 0
      setDisplayTime((progressMs + elapsed) / 1000)
    }, 250)
    return () => clearInterval(interval)
  }, [stage.name])

  if (!isSpotifyConfigured()) {
    return (
      <p className="status">
        Spotify sync needs a Spotify app registration first — set{' '}
        <code>VITE_SPOTIFY_CLIENT_ID</code> and <code>VITE_SPOTIFY_REDIRECT_URI</code> in{' '}
        <code>apps/web/.env</code> (see <code>apps/web/.env.example</code>).
      </p>
    )
  }

  if (connected === null) return null

  if (!connected) {
    return (
      <div className="spotify-sync">
        <p>Connect Spotify to sync the transcript to whatever episode you're currently playing.</p>
        <button onClick={() => void redirectToSpotifyAuthorize()}>Connect Spotify</button>
      </div>
    )
  }

  return (
    <div className="spotify-sync">
      <div className="spotify-sync__header">
        <span className="status">
          {stage.name === 'waiting' &&
            (stage.nowPlaying?.itemName
              ? `Playing: ${stage.nowPlaying.showName ?? 'unknown show'} — ${stage.nowPlaying.itemName}`
              : stage.nowPlaying
                ? `Detected playback (type: ${stage.nowPlaying.type ?? 'unknown'}), but no episode info yet…`
                : "Nothing playing on Spotify right now — hit play on an episode.")}
          {stage.name === 'no-feed' &&
            `Couldn't find an RSS feed for the show "${stage.showName}" — it may be a Spotify-exclusive show with no public feed.`}
          {stage.name === 'no-match' &&
            `Found the feed, but no matching episode for "${stage.nowPlaying.itemName}"`}
          {stage.name === 'preparing' &&
            `Preparing transcript for "${stage.episode.title}"… (${stage.status})`}
          {stage.name === 'synced' && `Synced: ${stage.transcript.episode.title}`}
          {stage.name === 'error' && `Error: ${stage.message}`}
        </span>
        <button
          onClick={() => {
            clearTokens()
            setConnected(false)
          }}
        >
          Disconnect
        </button>
      </div>

      {stage.name === 'synced' && (
        <TranscriptView segments={stage.transcript.segments} currentTime={displayTime} />
      )}
    </div>
  )
}
