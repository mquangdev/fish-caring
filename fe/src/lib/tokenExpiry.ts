/** Ask for a fresh token once the current one has less than this left (1 day). */
export const REFRESH_WITHIN_MS = 24 * 60 * 60 * 1000

/** Expiry time (ms since epoch) from the `exp` claim of a JWT, or null when it cannot be read. */
export function tokenExpiresAt(token: string): number | null {
  const payload = token.split('.')[1]
  if (!payload) return null
  try {
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const json = new TextDecoder().decode(Uint8Array.from(atob(base64), (char) => char.charCodeAt(0)))
    const exp: unknown = (JSON.parse(json) as { exp?: unknown }).exp
    return typeof exp === 'number' && Number.isFinite(exp) ? exp * 1000 : null
  } catch {
    return null
  }
}

/**
 * True when the token is still valid but has less than a day left. An expired token cannot be
 * refreshed (the server would reject it), and an unreadable one is left alone.
 */
export function shouldRefreshToken(token: string, now: number = Date.now()): boolean {
  const expiresAt = tokenExpiresAt(token)
  if (expiresAt === null) return false
  const remaining = expiresAt - now
  return remaining > 0 && remaining < REFRESH_WITHIN_MS
}
