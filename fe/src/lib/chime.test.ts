import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

function fakeAudio(state: 'running' | 'suspended' = 'running') {
  const oscillators: { start: ReturnType<typeof vi.fn>; stop: ReturnType<typeof vi.fn>; frequency: { value: number } }[] = []
  const resume = vi.fn(() => Promise.resolve())
  class FakeContext {
    currentTime = 0
    state = state
    destination = {}
    resume = resume
    createOscillator() {
      const oscillator = { type: '', frequency: { value: 0 }, connect: vi.fn(), start: vi.fn(), stop: vi.fn() }
      oscillators.push(oscillator)
      return oscillator
    }
    createGain() {
      return { connect: vi.fn(), gain: { setValueAtTime: vi.fn(), exponentialRampToValueAtTime: vi.fn() } }
    }
  }
  vi.stubGlobal('AudioContext', FakeContext)
  window.AudioContext = FakeContext as unknown as typeof AudioContext
  return { oscillators, resume }
}

describe('chime', () => {
  beforeEach(() => {
    vi.resetModules()
  })
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('plays two rising notes', async () => {
    const { oscillators } = fakeAudio()
    const { playChime } = await import('./chime')

    playChime()

    expect(oscillators).toHaveLength(2)
    expect(oscillators[0].frequency.value).toBeLessThan(oscillators[1].frequency.value)
    oscillators.forEach((oscillator) => {
      expect(oscillator.start).toHaveBeenCalledOnce()
      expect(oscillator.stop).toHaveBeenCalledOnce()
    })
  })

  it('unlocks a suspended audio context from a tap', async () => {
    const { resume } = fakeAudio('suspended')
    const { unlockAudio } = await import('./chime')

    unlockAudio()

    expect(resume).toHaveBeenCalled()
  })

  it('does nothing and does not throw when the browser has no audio', async () => {
    vi.stubGlobal('AudioContext', undefined)
    window.AudioContext = undefined as unknown as typeof AudioContext
    const { playChime, unlockAudio } = await import('./chime')

    expect(() => {
      unlockAudio()
      playChime()
    }).not.toThrow()
  })
})
