import { screen, waitFor } from '@testing-library/react'
import { Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { startGoogleLogin } from '@/lib/googleLogin'
import { mockApi } from '@/test/mockApi'
import { renderWithProviders, TEST_USER } from '@/test/renderWithProviders'
import GoogleCallbackPage from './GoogleCallbackPage'

function renderCallback() {
  return renderWithProviders(
    <Routes>
      <Route path="/login/google" element={<GoogleCallbackPage />} />
      <Route path="/login" element={<p>Trang đăng nhập</p>} />
      <Route path="/" element={<p>Trang chủ</p>} />
    </Routes>,
    { route: '/login/google' },
  )
}

function startedParams() {
  return new URL(startGoogleLogin() as string).searchParams
}

describe('GoogleCallbackPage', () => {
  beforeEach(() => {
    window.localStorage.clear()
    vi.stubEnv('VITE_GOOGLE_CLIENT_ID', 'client-123.apps.googleusercontent.com')
  })

  it('signs in with the token Google returned and opens the home page', async () => {
    const params = startedParams()
    window.location.hash = `#id_token=abc&state=${params.get('state')}`
    const api = mockApi({ 'POST /auth/google': { status: 200, data: { token: 'tok', user: TEST_USER } } })

    renderCallback()

    expect(await screen.findByText('Trang chủ')).toBeInTheDocument()
    expect(JSON.parse(api.calls[0].data as string)).toEqual({ idToken: 'abc', nonce: params.get('nonce') })
    expect(window.location.hash).toBe('')
  })

  it('explains a cancelled sign-in and links back to the login page', async () => {
    const params = startedParams()
    window.location.hash = `#error=access_denied&state=${params.get('state')}`
    const api = mockApi({})

    renderCallback()

    expect(await screen.findByText('Bạn đã huỷ đăng nhập bằng Google.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Quay lại đăng nhập' })).toHaveAttribute('href', '/login')
    expect(api.calls).toHaveLength(0)
  })

  it('does not call the API when the state does not match', async () => {
    startedParams()
    window.location.hash = '#id_token=abc&state=forged'
    const api = mockApi({})

    renderCallback()

    expect(await screen.findByText(/Không hoàn tất được đăng nhập bằng Google/)).toBeInTheDocument()
    expect(api.calls).toHaveLength(0)
  })

  it('shows the server refusal in Vietnamese', async () => {
    const params = startedParams()
    window.location.hash = `#id_token=abc&state=${params.get('state')}`
    mockApi({ 'POST /auth/google': { status: 401, data: { code: 'INVALID_GOOGLE_TOKEN', message: 'x' } } })

    renderCallback()

    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Không xác nhận được tài khoản Google'))
  })
})
