import { beforeEach, describe, expect, it } from 'vitest'
import { isCompletionSoundOn, setCompletionSound } from './soundPreference'

describe('soundPreference', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })

  it('is on by default', () => {
    expect(isCompletionSoundOn()).toBe(true)
  })

  it('remembers turning it off and on again', () => {
    setCompletionSound(false)
    expect(isCompletionSoundOn()).toBe(false)

    setCompletionSound(true)
    expect(isCompletionSoundOn()).toBe(true)
  })
})
