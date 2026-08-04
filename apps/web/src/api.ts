import type { EpisodeSummary, Job } from '@langcast/core'

const API_BASE = 'http://127.0.0.1:8000'

async function asJson(res: Response) {
  if (!res.ok) {
    const body = await res.json().catch(() => null)
    throw new Error(body?.detail ?? `Request failed: ${res.status}`)
  }
  return res.json()
}

export function fetchEpisodes(feedUrl: string): Promise<EpisodeSummary[]> {
  return fetch(`${API_BASE}/episodes?feed_url=${encodeURIComponent(feedUrl)}`).then(asJson)
}

export async function createJob(params: {
  feedUrl: string
  episodeIndex: number
  sourceLang?: string
  targetLang: string
}): Promise<string> {
  const data = await fetch(`${API_BASE}/jobs`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      feed_url: params.feedUrl,
      episode_index: params.episodeIndex,
      source_lang: params.sourceLang || null,
      target_lang: params.targetLang,
    }),
  }).then(asJson)
  return data.job_id
}

export function fetchJob(jobId: string): Promise<Job> {
  return fetch(`${API_BASE}/jobs/${jobId}`).then(asJson)
}

export async function resolveFeed(showName: string): Promise<string> {
  const data = await fetch(`${API_BASE}/resolve-feed?show_name=${encodeURIComponent(showName)}`).then(
    asJson,
  )
  return data.feed_url
}
