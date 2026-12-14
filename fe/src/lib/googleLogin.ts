/**
 * "Sign in with Google" by redirect: the app sends the person to Google, Google sends them back to
 * `/login/google#id_token=...&state=...`. A redirect (not a popup) is used because popups are
 * unreliable in an iPhone home-screen app. The Client ID is public; there is no secret in the browser.
 */

const STORAGE_KEY = 'fish-caring:google-oauth'
const AUTH_URL = 'https://accounts.google.com/o/oauth2/v2/auth'
/** How long a started sign-in stays valid. */
export const GOOGLE_LOGIN_MAX_AGE_MS = 10 * 60 * 1000

export const GOOGLE_CALLBACK_PATH = '/login/google'

interface PendingLogin {
  state: string
  nonce: string
  createdAt: number
}

export type CallbackResult =
  | { ok: true; idToken: string; nonce: string }
  | { ok: false; reason: 'cancelled' | 'expired' | 'invalid' }

export function googleClientId(): string | null {
  const id = import.meta.env.VITE_GOOGLE_CLIENT_ID?.trim()
  return id ? id : null
}

export function isGoogleLoginEnabled(): boolean {
  return googleClientId() !== null
}

function randomToken(): string {
  const bytes = new Uint8Array(16)
  crypto.getRandomValues(bytes)
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
}

function savePending(value: PendingLogin): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(value))
  } catch {
    // without storage the callback cannot be checked, so it will be reported as invalid
  }
}

function readPending(): PendingLogin | null {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return null
    const value = JSON.parse(raw) as Partial<PendingLogin>
    if (typeof value.state !== 'string' || typeof value.nonce !== 'string' || typeof value.createdAt !== 'number') {
      return null
    }
    return { state: value.state, nonce: value.nonce, createdAt: value.createdAt }
  } catch {
    return null
  }
}

function clearPending(): void {
  try {
    window.localStorage.removeItem(STORAGE_KEY)
  } catch {
    // nothing to clear
  }
}

/** The Google address to send the person to, or null when Google sign-in is not set up. Remembers state + nonce. */
export function startGoogleLogin(now: number = Date.now()): string | null {
  const clientId = googleClientId()
  if (!clientId) return null
  const pending: PendingLogin = { state: randomToken(), nonce: randomToken(), createdAt: now }
  savePending(pending)
  const params = new URLSearchParams({
    client_id: clientId,
    redirect_uri: `${window.location.origin}${GOOGLE_CALLBACK_PATH}`,
    response_type: 'id_token',
    scope: 'openid email profile',
    nonce: pending.nonce,
    state: pending.state,
    prompt: 'select_account',
  })
  return `${AUTH_URL}?${params.toString()}`
}

/** Reads what Google put after the `#` and checks it belongs to the sign-in this browser started. */
export function readGoogleCallback(hash: string, now: number = Date.now()): CallbackResult {
  const params = new URLSearchParams(hash.replace(/^#/, ''))
  const pending = readPending()
  clearPending() // a started sign-in can be used once

  if (params.get('error')) return { ok: false, reason: 'cancelled' }
  const idToken = params.get('id_token')
  const state = params.get('state')
  if (!idToken || !state || !pending || pending.state !== state) return { ok: false, reason: 'invalid' }
  if (now - pending.createdAt > GOOGLE_LOGIN_MAX_AGE_MS) return { ok: false, reason: 'expired' }
  return { ok: true, idToken, nonce: pending.nonce }
}
