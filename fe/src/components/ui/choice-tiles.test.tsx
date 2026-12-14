import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Droplets, Utensils } from 'lucide-react'
import { describe, expect, it, vi } from 'vitest'
import { ChoiceTiles } from './choice-tiles'

const OPTIONS = [
  { value: 'FEED', label: 'Cho ăn', icon: Utensils, tone: 'bg-feed-soft text-feed' },
  { value: 'WATER', label: 'Thay nước', icon: Droplets, tone: 'bg-water-soft text-water' },
] as const

describe('ChoiceTiles', () => {
  it('marks the chosen tile and calls onChange when another is tapped', async () => {
    const onChange = vi.fn()
    render(<ChoiceTiles label="Loại việc" value="FEED" options={[...OPTIONS]} onChange={onChange} />)

    expect(screen.getByRole('radio', { name: 'Cho ăn' })).toBeChecked()
    await userEvent.click(screen.getByRole('radio', { name: 'Thay nước' }))
    expect(onChange).toHaveBeenCalledWith('WATER')
  })

  it('moves the choice with the arrow keys', async () => {
    const onChange = vi.fn()
    render(<ChoiceTiles label="Loại việc" value="FEED" options={[...OPTIONS]} onChange={onChange} />)

    screen.getByRole('radio', { name: 'Cho ăn' }).focus()
    await userEvent.keyboard('{ArrowRight}')
    expect(onChange).toHaveBeenCalledWith('WATER')
  })
})
