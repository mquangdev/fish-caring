import { describe, expect, it } from 'vitest'
import { fakeJwt } from '@/test/fakeJwt'
import { REFRESH_WITHIN_MS, shouldRefreshToken, tokenExpiresAt } from './tokenExpiry'

const NOW = Date.UTC(2026, 10, 21, 1, 0, 0)

describe('tokenExpiresAt', () => {
  it('reads the exp claim in milliseconds', () => {
    expect(tokenExpiresAt(fakeJwt(NOW + 5000))).toBe(NOW + 5000)
  })

  it('returns null for anything that is not a readable token', () => {
    expect(tokenExpiresAt('stored')).toBeNull()
    expect(tokenExpiresAt('a.%%%.c')).toBeNull()
    expect(tokenExpiresAt(fakeJwt(null))).toBeNull()
  })
})

describe('shouldRefreshToken', () => {
  it('is false while more than a day is left', () => {
    expect(shouldRefreshToken(fakeJwt(NOW + REFRESH_WITHIN_MS + 60_000), NOW)).toBe(false)
  })

  it('is true once less than a day is left', () => {
    expect(shouldRefreshToken(fakeJwt(NOW + REFRESH_WITHIN_MS - 60_000), NOW)).toBe(true)
    expect(shouldRefreshToken(fakeJwt(NOW + 1000), NOW)).toBe(true)
  })

  it('is false for an expired or unreadable token', () => {
    expect(shouldRefreshToken(fakeJwt(NOW - 1000), NOW)).toBe(false)
    expect(shouldRefreshToken('stored', NOW)).toBe(false)
  })
})
