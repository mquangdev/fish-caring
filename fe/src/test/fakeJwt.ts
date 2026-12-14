/** Unsigned JWT-shaped string with the given `exp` (seconds), base64url encoded like a real one. */
export function fakeJwt(expMs: number | null): string {
  const payload = btoa(JSON.stringify({ sub: '7', ...(expMs === null ? {} : { exp: Math.floor(expMs / 1000) }) }))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '')
  return `header.${payload}.signature`
}
