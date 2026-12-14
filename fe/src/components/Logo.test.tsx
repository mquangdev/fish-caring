import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { Logo } from './Logo'

describe('Logo', () => {
  it('shows the brand logo with an accessible name', () => {
    render(<Logo />)

    expect(screen.getByRole('img', { name: 'Fish Caring' })).toHaveAttribute('src', '/logo.svg')
  })
})
