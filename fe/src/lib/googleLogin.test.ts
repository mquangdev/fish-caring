import { beforeEach, describe, expect, it, vi } from 'vitest'
import { GOOGLE_LOGIN_MAX_AGE_MS, isGoogleLoginEnabled, readGoogleCallback, startGoogleLogin } from './googleLogin'

function startAndGetParams(now?: number) {
  const url = startGoogleLogin(now)
  expect(url).not.toBeNull()
  return new URL(url as string).searchParams
}

describe('googleLogin', () => {
  beforeEach(() => {
    window.localStorage.clear()
    vi.unstubAllEnvs()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'client-123.apps.googleusercontent.com')
  })

  it('is off without a client id', () => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '  ')
    expect(isGoogleLoginEnabled()).toBe(false)
    expect(startGoogleLogin()).toBeNull()
  })

  it('builds the Google address with the callback, state and nonce', () => {
    const url = startGoogleLogin() as string
    const params = new URL(url).searchParams

    expect(url.startsWith('https://accounts.google.com/o/oauth2/v2/auth?')).toBe(true)
    expect(params.get('client_id')).toBe('client-123.apps.googleusercontent.com')
    expect(params.get('redirect_uri')).toBe(`${window.location.origin}/login/google`)
    expect(params.get('response_type')).toBe('id_token')
    expect(params.get('scope')).toBe('openid email profile')
    expect(params.get('state')).toMatch(/^[0-9a-f]{32}$/)
    expect(params.get('nonce')).toMatch(/^[0-9a-f]{32}$/)
  })

  it('accepts the callback of the sign-in it started and returns the nonce', () => {
    const params = startAndGetParams()

    const result = readGoogleCallback(`#id_token=abc&state=${params.get('state')}`)

    expect(result).toEqual({ ok: true, idToken: 'abc', nonce: params.get('nonce') })
  })

  it('rejects a wrong state, and a sign-in can be used only once', () => {
    const params = startAndGetParams()

    expect(readGoogleCallback('#id_token=abc&state=other')).toEqual({ ok: false, reason: 'invalid' })
    expect(readGoogleCallback(`#id_token=abc&state=${params.get('state')}`)).toEqual({ ok: false, reason: 'invalid' })
  })

  it('rejects a callback this browser never started or without a token', () => {
    expect(readGoogleCallback('#id_token=abc&state=x')).toEqual({ ok: false, reason: 'invalid' })
    const params = startAndGetParams()
    expect(readGoogleCallback(`#state=${params.get('state')}`)).toEqual({ ok: false, reason: 'invalid' })
  })

  it('reports a cancelled sign-in', () => {
    const params = startAndGetParams()
    expect(readGoogleCallback(`#error=access_denied&state=${params.get('state')}`)).toEqual({
      ok: false,
      reason: 'cancelled',
    })
  })

  it('expires after ten minutes', () => {
    const start = 1_000_000
    const params = startAndGetParams(start)

    const result = readGoogleCallback(`#id_token=abc&state=${params.get('state')}`, start + GOOGLE_LOGIN_MAX_AGE_MS + 1)

    expect(result).toEqual({ ok: false, reason: 'expired' })
  })
})
