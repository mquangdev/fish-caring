import { describe, expect, it } from 'vitest'
import { describeCountdown } from './countdown'

const NOW = '2026-11-21T08:00:00'

describe('describeCountdown', () => {
  it('counts the minutes left before the due time', () => {
    expect(describeCountdown('2026-11-21T08:25:00', NOW)).toEqual({ text: 'Còn 25 phút', tone: 'later' })
    expect(describeCountdown('2026-11-21T08:59:00', NOW).text).toBe('Còn 59 phút')
  })

  it('switches to hours from one hour on', () => {
    expect(describeCountdown('2026-11-21T09:00:00', NOW).text).toBe('Còn 1 giờ')
    expect(describeCountdown('2026-11-21T10:15:00', NOW).text).toBe('Còn 2 giờ 15 phút')
  })

  it('rounds the last seconds up so it never says 0 minutes', () => {
    expect(describeCountdown('2026-11-21T08:00:20', NOW).text).toBe('Còn 1 phút')
    expect(describeCountdown('2026-11-21T08:01:01', NOW).text).toBe('Còn 2 phút')
  })

  it('highlights the last 15 minutes', () => {
    expect(describeCountdown('2026-11-21T08:15:00', NOW).tone).toBe('soon')
    expect(describeCountdown('2026-11-21T08:16:00', NOW).tone).toBe('later')
  })

  it('says it is time during the first minute after the due time', () => {
    expect(describeCountdown(NOW, NOW)).toEqual({ text: 'Đến giờ rồi', tone: 'now' })
    expect(describeCountdown('2026-11-21T07:59:30', NOW).text).toBe('Đến giờ rồi')
  })

  it('counts how late a task is', () => {
    expect(describeCountdown('2026-11-21T07:45:00', NOW)).toEqual({ text: 'Quá hạn 15 phút', tone: 'late' })
    expect(describeCountdown('2026-11-21T05:30:00', NOW).text).toBe('Quá hạn 2 giờ 30 phút')
    expect(describeCountdown('2026-11-21T06:00:00', NOW).text).toBe('Quá hạn 2 giờ')
    expect(describeCountdown('2026-11-19T07:00:00', NOW).text).toBe('Quá hạn 2 ngày')
  })

  it('returns no text for an unreadable time', () => {
    expect(describeCountdown('', NOW).text).toBe('')
  })
})
