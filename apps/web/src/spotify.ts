/**
 * Spotify OAuth (Authorization Code + PKCE) and playback-state polling.
 *
 * This deliberately does NOT touch Spotify audio in any way — it only reads
 * the official "currently playing" endpoint (episode name + progress_ms) so
 * our own transcript can be highlighted in sync with whatever the user is
 * playing in the real Spotify app. No DRM/capture concerns apply here.
 */

const CLIENT_ID = import.meta.env.VITE_SPOTIFY_CLIENT_ID
const REDIRECT_URI = import.meta.env.VITE_SPOTIFY_REDIRECT_URI
const SCOPES = 'user-read-currently-playing user-read-playback-state'

const VERIFIER_KEY = 'spotify_code_verifier'
const TOKENS_KEY = 'spotify_tokens'

interface StoredTokens {
  accessToken: string
  refreshToken: string
  expiresAt: number
}

function base64UrlEncode(bytes: Uint8Array): string {
  let str = ''
  bytes.forEach((b) => (str += String.fromCharCode(b)))
  return btoa(str).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function generateCodeVerifier(): string {
  return base64UrlEncode(crypto.getRandomValues(new Uint8Array(64)))
}

async function codeChallengeFromVerifier(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier))
  return base64UrlEncode(new Uint8Array(digest))
}

export function isSpotifyConfigured(): boolean {
  return Boolean(CLIENT_ID && REDIRECT_URI)
}

export async function redirectToSpotifyAuthorize(): Promise<void> {
  const verifier = generateCodeVerifier()
  localStorage.setItem(VERIFIER_KEY, verifier)
  const challenge = await codeChallengeFromVerifier(verifier)
  const params = new URLSearchParams({
    client_id: CLIENT_ID,
    response_type: 'code',
    redirect_uri: REDIRECT_URI,
    scope: SCOPES,
    code_challenge_method: 'S256',
    code_challenge: challenge,
  })
  window.location.href = `https://accounts.spotify.com/authorize?${params}`
}

function storeTokens(data: {
  access_token: string
  refresh_token?: string
  expires_in: number
}): StoredTokens {
  const existing = loadTokens()
  const tokens: StoredTokens = {
    accessToken: data.access_token,
    refreshToken: data.refresh_token ?? existing?.refreshToken ?? '',
    expiresAt: Date.now() + data.expires_in * 1000,
  }
  localStorage.setItem(TOKENS_KEY, JSON.stringify(tokens))
  return tokens
}

function loadTokens(): StoredTokens | null {
  const raw = localStorage.getItem(TOKENS_KEY)
  return raw ? (JSON.parse(raw) as StoredTokens) : null
}

export function clearTokens(): void {
  localStorage.removeItem(TOKENS_KEY)
}

export async function exchangeCodeForToken(code: string): Promise<void> {
  const verifier = localStorage.getItem(VERIFIER_KEY)
  if (!verifier) throw new Error('Missing PKCE verifier — restart the Spotify login flow.')
  const body = new URLSearchParams({
    client_id: CLIENT_ID,
    grant_type: 'authorization_code',
    code,
    redirect_uri: REDIRECT_URI,
    code_verifier: verifier,
  })
  const res = await fetch('https://accounts.spotify.com/api/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  })
  if (!res.ok) throw new Error(`Spotify token exchange failed: ${res.status}`)
  storeTokens(await res.json())
}

async function refreshAccessToken(refreshToken: string): Promise<StoredTokens> {
  const body = new URLSearchParams({
    client_id: CLIENT_ID,
    grant_type: 'refresh_token',
    refresh_token: refreshToken,
  })
  const res = await fetch('https://accounts.spotify.com/api/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
  })
  if (!res.ok) throw new Error(`Spotify token refresh failed: ${res.status}`)
  return storeTokens(await res.json())
}

export async function getValidAccessToken(): Promise<string | null> {
  let tokens = loadTokens()
  if (!tokens) return null
  if (Date.now() > tokens.expiresAt - 30_000) {
    if (!tokens.refreshToken) return null
    tokens = await refreshAccessToken(tokens.refreshToken)
  }
  return tokens.accessToken
}

export interface CurrentlyPlaying {
  isPlaying: boolean
  progressMs: number
  itemName: string | null
  showName: string | null
  type: 'track' | 'episode' | 'ad' | 'unknown' | null
}

export async function fetchCurrentlyPlaying(accessToken: string): Promise<CurrentlyPlaying | null> {
  // Without `additional_types=episode`, Spotify only ever returns track
  // objects — a playing podcast episode comes back as `item: null`.
  const res = await fetch(
    'https://api.spotify.com/v1/me/player/currently-playing?additional_types=episode',
    { headers: { Authorization: `Bearer ${accessToken}` } },
  )
  if (res.status === 204) return null // nothing currently playing
  if (!res.ok) throw new Error(`Spotify currently-playing request failed: ${res.status}`)
  const data = await res.json()
  return {
    isPlaying: data.is_playing,
    progressMs: data.progress_ms ?? 0,
    itemName: data.item?.name ?? null,
    showName: data.item?.show?.name ?? null,
    type: data.currently_playing_type ?? null,
  }
}
