import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import type { EpisodeSummary, Transcript } from '@langcast/core'
import { createJob, fetchEpisodes, fetchJob } from './api'
import { TranscriptPlayer } from './TranscriptPlayer'
import { SpotifySync } from './SpotifySync'
import './App.css'

type Stage =
  | { name: 'form' }
  | { name: 'episodes'; episodes: EpisodeSummary[] }
  | { name: 'running'; jobId: string; status: string }
  | { name: 'done'; transcript: Transcript }
  | { name: 'error'; message: string }

type Mode = 'manual' | 'spotify'

function App() {
  const [mode, setMode] = useState<Mode>('manual')
  const [feedUrl, setFeedUrl] = useState('https://anchor.fm/s/c912b50/podcast/rss')
  const [sourceLang, setSourceLang] = useState('')
  const [targetLang, setTargetLang] = useState('en')
  const [stage, setStage] = useState<Stage>({ name: 'form' })
  const [loadingEpisodes, setLoadingEpisodes] = useState(false)
  const pollHandle = useRef<ReturnType<typeof setInterval> | null>(null)

  // Spotify's OAuth redirect lands back on this same page — make sure the
  // Spotify tab (which owns the actual token exchange) is what's showing.
  useEffect(() => {
    if (new URLSearchParams(window.location.search).has('code')) setMode('spotify')
  }, [])

  useEffect(
    () => () => {
      if (pollHandle.current) clearInterval(pollHandle.current)
    },
    [],
  )

  async function handleFetchEpisodes(e: FormEvent) {
    e.preventDefault()
    setLoadingEpisodes(true)
    try {
      const episodes = await fetchEpisodes(feedUrl)
      setStage({ name: 'episodes', episodes })
    } catch (err) {
      setStage({ name: 'error', message: (err as Error).message })
    } finally {
      setLoadingEpisodes(false)
    }
  }

  async function handleTranscribe(episodeIndex: number) {
    try {
      const jobId = await createJob({
        feedUrl,
        episodeIndex,
        sourceLang: sourceLang || undefined,
        targetLang,
      })
      setStage({ name: 'running', jobId, status: 'pending' })
      pollHandle.current = setInterval(async () => {
        try {
          const job = await fetchJob(jobId)
          if (job.status === 'done' && job.result) {
            if (pollHandle.current) clearInterval(pollHandle.current)
            setStage({ name: 'done', transcript: job.result })
          } else if (job.status === 'error') {
            if (pollHandle.current) clearInterval(pollHandle.current)
            setStage({ name: 'error', message: job.error ?? 'unknown error' })
          } else {
            setStage((prev) => (prev.name === 'running' ? { ...prev, status: job.status } : prev))
          }
        } catch (err) {
          if (pollHandle.current) clearInterval(pollHandle.current)
          setStage({ name: 'error', message: (err as Error).message })
        }
      }, 2000)
    } catch (err) {
      setStage({ name: 'error', message: (err as Error).message })
    }
  }

  return (
    <div className="app">
      <h1>langcast</h1>
      <p className="tagline">Subtitles for podcasts, built for language learners.</p>

      <div className="mode-toggle">
        <button className={mode === 'manual' ? 'active' : ''} onClick={() => setMode('manual')}>
          Manual (own player)
        </button>
        <button className={mode === 'spotify' ? 'active' : ''} onClick={() => setMode('spotify')}>
          Spotify sync
        </button>
      </div>

      {mode === 'spotify' && <SpotifySync />}

      {mode === 'manual' && (
        <>
          {stage.name !== 'done' && (
            <form onSubmit={handleFetchEpisodes} className="feed-form">
              <input
                value={feedUrl}
                onChange={(e) => setFeedUrl(e.target.value)}
                placeholder="Podcast RSS feed URL"
              />
              <div className="feed-form__langs">
                <input
                  value={sourceLang}
                  onChange={(e) => setSourceLang(e.target.value)}
                  placeholder="Source lang (e.g. tr — auto-detected if empty)"
                />
                <input
                  value={targetLang}
                  onChange={(e) => setTargetLang(e.target.value)}
                  placeholder="Target lang (e.g. en)"
                />
              </div>
              <button type="submit" disabled={loadingEpisodes}>
                {loadingEpisodes ? 'Loading…' : 'Fetch episodes'}
              </button>
            </form>
          )}

          {stage.name === 'episodes' && (
            <ul className="episode-list">
              {stage.episodes.map((ep) => (
                <li key={ep.index}>
                  <span>{ep.title}</span>
                  <button onClick={() => handleTranscribe(ep.index)}>Transcribe</button>
                </li>
              ))}
            </ul>
          )}

          {stage.name === 'running' && (
            <p className="status">
              Job {stage.jobId.slice(0, 8)}: {stage.status}… (transcription + translation can take
              a few minutes for a full episode)
            </p>
          )}

          {stage.name === 'error' && <p className="error">Error: {stage.message}</p>}

          {stage.name === 'done' && <TranscriptPlayer transcript={stage.transcript} />}
        </>
      )}
    </div>
  )
}

export default App
