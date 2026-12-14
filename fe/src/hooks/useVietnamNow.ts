import { useEffect, useState } from 'react'
import { vietnamNow } from '@/lib/schedule'

/**
 * The current Vietnam time as "yyyy-MM-ddTHH:mm:ss", refreshed on a timer and again when the app comes
 * back to the front (an installed app is resumed, so timers may have been frozen), for live countdowns.
 */
export function useVietnamNow(intervalMs: number = 15_000): string {
  const [now, setNow] = useState(() => vietnamNow())

  useEffect(() => {
    const update = () => setNow(vietnamNow())
    const onVisible = () => {
      if (document.visibilityState === 'visible') update()
    }
    const timer = window.setInterval(update, intervalMs)
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [intervalMs])

  return now
}
