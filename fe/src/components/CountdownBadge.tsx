import { BellRing, Timer } from 'lucide-react'
import { describeCountdown, type CountdownTone } from '@/lib/countdown'
import { cn } from '@/lib/utils'

const TONE_STYLES: Record<CountdownTone, string> = {
  later: 'bg-accent text-accent-foreground',
  soon: 'bg-primary text-primary-foreground',
  now: 'bg-success text-success-foreground',
  late: 'bg-destructive/10 text-destructive',
}

interface CountdownBadgeProps {
  dueAt: string
  /** Current Vietnam time, "yyyy-MM-ddTHH:mm:ss". */
  now: string
}

/** "Còn 25 phút" / "Đến giờ rồi" / "Quá hạn 15 phút": the one thing to see at a glance on a task card. */
export function CountdownBadge({ dueAt, now }: CountdownBadgeProps) {
  const { text, tone } = describeCountdown(dueAt, now)
  if (!text) return null
  const Icon = tone === 'now' || tone === 'late' ? BellRing : Timer
  return (
    <span
      className={cn(
        'inline-flex shrink-0 items-center gap-1 rounded-full px-3 py-1 text-sm font-bold whitespace-nowrap',
        TONE_STYLES[tone],
      )}
    >
      <Icon className="size-4" aria-hidden="true" />
      {text}
    </span>
  )
}
