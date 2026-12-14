import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { playChime } from '@/lib/chime'
import { isCompletionSoundOn } from '@/lib/soundPreference'
import { SoundSettingsCard } from './SoundSettingsCard'

vi.mock('@/lib/chime', () => ({ playChime: vi.fn(), unlockAudio: vi.fn() }))

describe('SoundSettingsCard', () => {
  beforeEach(() => {
    window.localStorage.clear()
    vi.mocked(playChime).mockClear()
  })

  it('is on by default', () => {
    render(<SoundSettingsCard />)

    expect(screen.getByRole('switch', { name: 'Âm thanh khi hoàn thành việc' })).toHaveAttribute('aria-checked', 'true')
  })

  it('turns the sound off and remembers it on this device', async () => {
    render(<SoundSettingsCard />)

    await userEvent.click(screen.getByRole('switch', { name: 'Âm thanh khi hoàn thành việc' }))

    expect(screen.getByRole('switch')).toHaveAttribute('aria-checked', 'false')
    expect(isCompletionSoundOn()).toBe(false)
    expect(playChime).not.toHaveBeenCalled()
  })

  it('plays the sound once as a preview when turned back on', async () => {
    window.localStorage.setItem('fish-caring:completion-sound', 'off')
    render(<SoundSettingsCard />)

    await userEvent.click(screen.getByRole('switch'))

    expect(isCompletionSoundOn()).toBe(true)
    expect(playChime).toHaveBeenCalledOnce()
  })
})
