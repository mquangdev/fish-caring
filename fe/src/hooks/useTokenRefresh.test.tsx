import { act, render } from '@testing-library/react'
import { Provider } from 'react-redux'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { REFRESH_WITHIN_MS } from '@/lib/tokenExpiry'
import { fakeJwt } from '@/test/fakeJwt'
import { mockApi } from '@/test/mockApi'
import { LOGGED_IN, makeStore, TEST_USER } from '@/test/renderWithProviders'
import { useTokenRefresh } from './useTokenRefresh'

const DAY = 24 * 60 * 60 * 1000
const NEW_TOKEN = 'new-token'

function Probe({ active = true }: { active?: boolean }) {
  useTokenRefresh(active)
  return null
}

function mount(token: string, active = true) {
  const store = makeStore({ ...LOGGED_IN, token })
  render(
    <Provider store={store}>
      <Probe active={active} />
    </Provider>,
  )
  return store
}

function refreshCalls(api: ReturnType<typeof mockApi>) {
  return api.calls.filter((call) => call.url === '/auth/refresh')
}

async function flush() {
  await act(async () => {
    await Promise.resolve()
  })
}

describe('useTokenRefresh', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })
  afterEach(() => {
    vi.useRealTimers()
    window.localStorage.clear()
  })

  it('swaps a token with less than a day left for a new one and stores it', async () => {
    const api = mockApi({ 'POST /auth/refresh': { status: 200, data: { token: NEW_TOKEN, user: TEST_USER } } })
    const store = mount(fakeJwt(Date.now() + REFRESH_WITHIN_MS - 60_000))
    await flush()

    await vi.waitFor(() => expect(store.getState().auth.token).toBe(NEW_TOKEN))
    expect(refreshCalls(api)).toHaveLength(1)
    expect(window.localStorage.getItem('fish-caring:token')).toBe(NEW_TOKEN)
  })

  it('leaves a token with plenty of time left alone', async () => {
    const api = mockApi({})
    const token = fakeJwt(Date.now() + 20 * DAY)
    const store = mount(token)
    await flush()

    expect(refreshCalls(api)).toHaveLength(0)
    expect(store.getState().auth.token).toBe(token)
  })

  it('does nothing for an expired token, for an unreadable one, or when not logged in', async () => {
    const api = mockApi({})
    mount(fakeJwt(Date.now() - 1000))
    mount('stored')
    mount(fakeJwt(Date.now() + 1000), false)
    await flush()

    expect(refreshCalls(api)).toHaveLength(0)
  })

  it('keeps the current token when the refresh request fails', async () => {
    const api = mockApi({ 'POST /auth/refresh': { status: 500, data: { code: 'INTERNAL' } } })
    const token = fakeJwt(Date.now() + 60_000)
    const store = mount(token)

    await vi.waitFor(() => expect(refreshCalls(api)).toHaveLength(1))
    await flush()
    expect(store.getState().auth.token).toBe(token)
    expect(store.getState().auth.user).toEqual(TEST_USER)
  })

  it('checks again when the app comes back to the front', async () => {
    vi.useFakeTimers({ toFake: ['Date'] })
    const api = mockApi({ 'POST /auth/refresh': { status: 200, data: { token: NEW_TOKEN, user: TEST_USER } } })
    const store = mount(fakeJwt(Date.now() + 20 * DAY))
    await flush()
    expect(refreshCalls(api)).toHaveLength(0)

    // the app sits in the background for 19.5 days, then is resumed
    vi.setSystemTime(Date.now() + 19.5 * DAY)
    document.dispatchEvent(new Event('visibilitychange'))

    await vi.waitFor(() => expect(store.getState().auth.token).toBe(NEW_TOKEN))
    expect(refreshCalls(api)).toHaveLength(1)
  })
})
