import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { mockApi } from '@/test/mockApi'
import { renderWithProviders } from '@/test/renderWithProviders'
import ResetPasswordPage from './ResetPasswordPage'

function renderReset(route = '/reset-password?token=abc123') {
  return renderWithProviders(
    <Routes>
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/forgot-password" element={<p>Trang quên mật khẩu</p>} />
      <Route path="/login" element={<p>Trang đăng nhập</p>} />
    </Routes>,
    { route },
  )
}

async function submit(password: string, confirm: string) {
  if (password) await userEvent.type(screen.getByLabelText('Mật khẩu mới'), password)
  if (confirm) await userEvent.type(screen.getByLabelText('Nhập lại mật khẩu mới'), confirm)
  await userEvent.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))
}

describe('ResetPasswordPage', () => {
  it('offers a new link when the address has no token', () => {
    renderReset('/reset-password')

    expect(screen.getByRole('alert')).toHaveTextContent('Liên kết đặt lại mật khẩu không hợp lệ.')
    expect(screen.getByRole('link', { name: 'Yêu cầu liên kết mới' })).toHaveAttribute('href', '/forgot-password')
    expect(screen.queryByLabelText('Mật khẩu mới')).not.toBeInTheDocument()
  })

  it('validates both fields before calling the API', async () => {
    const api = mockApi({})
    renderReset()

    await submit('', '')
    expect(screen.getByText('Vui lòng nhập mật khẩu.')).toBeInTheDocument()
    expect(screen.getByText('Vui lòng nhập lại mật khẩu.')).toBeInTheDocument()

    await submit('short', 'short')
    expect(screen.getByText('Mật khẩu cần ít nhất 8 ký tự.')).toBeInTheDocument()
    expect(api.calls).toHaveLength(0)
  })

  it('does not call the API when the two passwords differ', async () => {
    const api = mockApi({})
    renderReset()

    await submit('brand-new-pass', 'brand-new-pasz')

    expect(screen.getByText('Mật khẩu nhập lại chưa khớp.')).toBeInTheDocument()
    expect(api.calls).toHaveLength(0)
  })

  it('saves the new password with the token from the link and goes to the login screen', async () => {
    const api = mockApi({ 'POST /auth/reset-password': { status: 204 } })
    renderReset()

    await submit('brand-new-pass', 'brand-new-pass')

    expect(await screen.findByText('Trang đăng nhập')).toBeInTheDocument()
    expect(JSON.parse(api.calls[0].data as string)).toEqual({ token: 'abc123', password: 'brand-new-pass' })
  })

  it('explains a used or expired link and offers a new one', async () => {
    mockApi({ 'POST /auth/reset-password': { status: 400, data: { code: 'INVALID_RESET_TOKEN' } } })
    renderReset()

    await submit('brand-new-pass', 'brand-new-pass')

    expect(await screen.findByRole('alert')).toHaveTextContent('đã hết hạn')
    expect(screen.getByRole('link', { name: 'Yêu cầu liên kết mới' })).toHaveAttribute('href', '/forgot-password')
    expect(screen.queryByText('Trang đăng nhập')).not.toBeInTheDocument()
  })

  it('uses new-password autocomplete so password managers offer to save it', () => {
    renderReset()

    expect(screen.getByLabelText('Mật khẩu mới')).toHaveAttribute('autocomplete', 'new-password')
    expect(screen.getByLabelText('Nhập lại mật khẩu mới')).toHaveAttribute('autocomplete', 'new-password')
  })
})
