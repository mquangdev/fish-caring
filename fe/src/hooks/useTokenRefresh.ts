import { useEffect } from 'react'
import { refreshSession } from '@/store/authSlice'
import { useAppDispatch } from '@/store/hooks'

/** While the app stays open, look again at this interval (1 hour). */
const CHECK_EVERY_MS = 60 * 60 * 1000

/**
 * Keeps a logged-in user signed in: checks how long the token has left when the app opens, when it
 * comes back to the front (an installed app is resumed, not reloaded) and every hour. The thunk
 * itself decides whether a refresh is needed (less than a day left).
 */
export function useTokenRefresh(active: boolean) {
  const dispatch = useAppDispatch()

  useEffect(() => {
    if (!active) return
    const check = () => void dispatch(refreshSession())
    const onVisible = () => {
      if (document.visibilityState === 'visible') check()
    }
    check()
    document.addEventListener('visibilitychange', onVisible)
    const timer = window.setInterval(onVisible, CHECK_EVERY_MS)
    return () => {
      document.removeEventListener('visibilitychange', onVisible)
      window.clearInterval(timer)
    }
  }, [active, dispatch])
}
