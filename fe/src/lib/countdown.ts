/**
 * How far a task is from its due time, in plain Vietnamese. Both times are Vietnam local time as
 * "yyyy-MM-ddTHH:mm:ss" (the API has no timezone and `vietnamNow()` gives the same shape), so they are
 * compared as plain numbers and the device timezone never matters.
 */

export type CountdownTone = 'later' | 'soon' | 'now' | 'late'

export interface Countdown {
  text: string
  tone: CountdownTone
}

/** From this many minutes or fewer the countdown is highlighted. */
export const SOON_MINUTES = 15

const MINUTE_SECONDS = 60
const DAY_MINUTES = 24 * 60

function seconds(value: string): number {
  return Date.parse(`${value.slice(0, 19)}Z`) / 1000
}

/** 90 -> "1 giờ 30 phút", 120 -> "2 giờ", 25 -> "25 phút". */
function formatSpan(minutes: number): string {
  if (minutes < 60) return `${minutes} phút`
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return rest === 0 ? `${hours} giờ` : `${hours} giờ ${rest} phút`
}

/** "Còn 25 phút" before the due time, "Đến giờ rồi" in the first minute, "Quá hạn 15 phút" after. */
export function describeCountdown(dueAt: string, now: string): Countdown {
  const diff = seconds(dueAt) - seconds(now)
  if (Number.isNaN(diff)) return { text: '', tone: 'later' }

  if (diff > 0) {
    // round up: 20 seconds left still reads "Còn 1 phút", never "Còn 0 phút"
    const minutes = Math.ceil(diff / MINUTE_SECONDS)
    return { text: `Còn ${formatSpan(minutes)}`, tone: minutes <= SOON_MINUTES ? 'soon' : 'later' }
  }

  const late = Math.floor(-diff / MINUTE_SECONDS)
  if (late < 1) return { text: 'Đến giờ rồi', tone: 'now' }
  if (late >= DAY_MINUTES) return { text: `Quá hạn ${Math.floor(late / DAY_MINUTES)} ngày`, tone: 'late' }
  return { text: `Quá hạn ${formatSpan(late)}`, tone: 'late' }
}
