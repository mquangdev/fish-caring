import { screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '@/test/renderWithProviders'
import { GoogleLoginButton } from './GoogleLoginButton'

describe('GoogleLoginButton', () => {
  afterEach(() => vi.unstubAllEnvs())

  it('is hidden without a client id', () => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
    renderWithProviders(<GoogleLoginButton />)
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })

  it('shows the button with the given label when set up', () => {
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'client-123.apps.googleusercontent.com')
    renderWithProviders(<GoogleLoginButton label="Đăng ký bằng Google" />)
    expect(screen.getByRole('button', { name: 'Đăng ký bằng Google' })).toBeInTheDocument()
  })
})
