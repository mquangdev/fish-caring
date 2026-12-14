/**
 * A short "ting" made with the Web Audio API, so no sound file has to be shipped. Browsers only let
 * audio start from a tap, so `unlockAudio()` must run inside the click handler (before any await);
 * `playChime()` can then run later, for example once the server has answered.
 */

type AudioContextConstructor = typeof AudioContext

let context: AudioContext | null = null

function audioContextConstructor(): AudioContextConstructor | null {
  if (typeof window === 'undefined') return null
  const withPrefix = window as unknown as { webkitAudioContext?: AudioContextConstructor }
  return window.AudioContext ?? withPrefix.webkitAudioContext ?? null
}

function getContext(): AudioContext | null {
  if (context) return context
  const Constructor = audioContextConstructor()
  if (!Constructor) return null
  try {
    context = new Constructor()
  } catch {
    context = null
  }
  return context
}

/** Call from a tap or click handler. Safe to call many times; does nothing without audio support. */
export function unlockAudio(): void {
  const ctx = getContext()
  if (ctx && ctx.state === 'suspended') {
    void ctx.resume().catch(() => undefined)
  }
}

/** Two quick bell notes going up (E6 then A6): the "task done" sound. Never throws. */
export function playChime(): void {
  const ctx = getContext()
  if (!ctx) return
  try {
    const start = ctx.currentTime + 0.02
    ;[
      { frequency: 1318.5, at: 0 },
      { frequency: 1760, at: 0.11 },
    ].forEach(({ frequency, at }) => {
      const oscillator = ctx.createOscillator()
      const gain = ctx.createGain()
      oscillator.type = 'sine'
      oscillator.frequency.value = frequency
      // quick attack, then a smooth fade so it rings like a small bell instead of a beep
      gain.gain.setValueAtTime(0.0001, start + at)
      gain.gain.exponentialRampToValueAtTime(0.22, start + at + 0.015)
      gain.gain.exponentialRampToValueAtTime(0.0001, start + at + 0.5)
      oscillator.connect(gain)
      gain.connect(ctx.destination)
      oscillator.start(start + at)
      oscillator.stop(start + at + 0.55)
    })
  } catch {
    // a sound that cannot play must never break completing a task
  }
}
