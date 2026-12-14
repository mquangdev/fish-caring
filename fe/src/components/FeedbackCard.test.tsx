import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { toast } from 'sonner'
import { mockApi, type MockReply } from '@/test/mockApi'
import { LOGGED_IN, renderWithProviders } from '@/test/renderWithProviders'
import { FeedbackCard } from './FeedbackCard'

vi.mock('sonner', () => ({ toast: { success: vi.fn(), error: vi.fn() } }))

function renderCard() {
  return renderWithProviders(<FeedbackCard />, { auth: LOGGED_IN })
}

describe('FeedbackCard', () => {
  beforeEach(() => {
    vi.mocked(toast.success).mockClear()
  })

  it('sends the message, thanks the user and empties the box', async () => {
    const api = mockApi({ 'POST /feedback': { status: 201, data: '' } })
    renderCard()

    await userEvent.type(screen.getByLabelText('Nội dung góp ý'), '  Mong có thêm nhắc đo nhiệt độ  ')
    await userEvent.click(screen.getByRole('button', { name: 'Gửi góp ý' }))

    await waitFor(() => expect(toast.success).toHaveBeenCalledWith('Đã gửi góp ý. Cảm ơn bạn!'))
    const call = api.calls.find((c) => c.method === 'post')!
    expect(JSON.parse(call.data as string)).toEqual({ message: 'Mong có thêm nhắc đo nhiệt độ' })
    expect(screen.getByLabelText('Nội dung góp ý')).toHaveValue('')
  })

  it('does not send an empty message and says why', async () => {
    const api = mockApi({})
    renderCard()

    await userEvent.type(screen.getByLabelText('Nội dung góp ý'), '   ')
    await userEvent.click(screen.getByRole('button', { name: 'Gửi góp ý' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Vui lòng nhập nội dung góp ý.')
    expect(api.calls).toHaveLength(0)
  })

  it('counts the characters', async () => {
    mockApi({})
    renderCard()
    expect(screen.getByText('0/2000')).toBeInTheDocument()

    await userEvent.type(screen.getByLabelText('Nội dung góp ý'), 'abc')

    expect(screen.getByText('3/2000')).toBeInTheDocument()
  })

  it('keeps the text and shows a friendly error when sending fails', async () => {
    mockApi({ 'POST /feedback': { status: 500, data: { code: 'INTERNAL_ERROR' } } })
    renderCard()
    await userEvent.type(screen.getByLabelText('Nội dung góp ý'), 'Góp ý của tôi')

    await userEvent.click(screen.getByRole('button', { name: 'Gửi góp ý' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Máy chủ đang gặp sự cố')
    expect(screen.getByLabelText('Nội dung góp ý')).toHaveValue('Góp ý của tôi')
    expect(toast.success).not.toHaveBeenCalled()
  })

  it('locks the button while sending', async () => {
    mockApi({ 'POST /feedback': () => new Promise<MockReply>(() => {}) })
    renderCard()
    await userEvent.type(screen.getByLabelText('Nội dung góp ý'), 'Góp ý')

    await userEvent.click(screen.getByRole('button', { name: 'Gửi góp ý' }))

    expect(await screen.findByRole('button', { name: 'Đang gửi...' })).toBeDisabled()
  })
})
