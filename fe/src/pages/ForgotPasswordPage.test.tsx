import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route, Routes } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { mockApi, mockNetworkDown } from '@/test/mockApi'
import { renderWithProviders } from '@/test/renderWithProviders'
import ForgotPasswordPage from './ForgotPasswordPage'

function renderForgot() {
  return renderWithProviders(
    <Routes>
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/login" element={<p>Trang đăng nhập</p>} />
    </Routes>,
    { route: '/forgot-password' },
  )
}

async function submit(email: string) {
  if (email) await userEvent.type(screen.getByLabelText('Email'), email)
  await userEvent.click(screen.getByRole('button', { name: 'Gửi liên kết đặt lại' }))
}

describe('ForgotPasswordPage', () => {
  it('asks for a valid email before calling the API', async () => {
    const api = mockApi({})
    renderForgot()

    await submit('')
    expect(screen.getByText('Vui lòng nhập email.')).toBeInTheDocument()

    await submit('abc')
    expect(screen.getByText('Email không hợp lệ.')).toBeInTheDocument()
    expect(api.calls).toHaveLength(0)
  })

  it('sends the email and then tells the user to check the inbox without confirming the account exists', async () => {
    const api = mockApi({ 'POST /auth/forgot-password': { status: 204 } })
    renderForgot()

    await submit('alice@example.com')

    expect(await screen.findByRole('status')).toHaveTextContent('Nếu alice@example.com đã đăng ký')
    expect(JSON.parse(api.calls[0].data as string)).toEqual({ email: 'alice@example.com' })
    expect(screen.getByRole('link', { name: 'Quay lại đăng nhập' })).toHaveAttribute('href', '/login')
  })

  it('lets the user go back and type another email', async () => {
    mockApi({ 'POST /auth/forgot-password': { status: 204 } })
    renderForgot()
    await submit('alice@example.com')

    await userEvent.click(await screen.findByRole('button', { name: 'Nhập email khác' }))

    expect(screen.getByLabelText('Email')).toBeInTheDocument()
  })

  it('shows a friendly message when the server cannot be reached and keeps the form', async () => {
    mockNetworkDown()
    renderForgot()

    await submit('alice@example.com')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không kết nối được máy chủ. Vui lòng thử lại.')
    expect(screen.getByLabelText('Email')).toBeInTheDocument()
  })

  it('shows the too-many-attempts message', async () => {
    mockApi({ 'POST /auth/forgot-password': { status: 429, data: { code: 'TOO_MANY_REQUESTS' } } })
    renderForgot()

    await submit('alice@example.com')

    expect(await screen.findByRole('alert')).toHaveTextContent('Bạn thử quá nhiều lần.')
  })

  it('has a link back to the login screen', () => {
    renderForgot()

    expect(screen.getByRole('link', { name: 'Đăng nhập' })).toHaveAttribute('href', '/login')
  })
})
