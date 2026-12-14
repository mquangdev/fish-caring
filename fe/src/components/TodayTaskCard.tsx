import { Check, Clock, MoonStar } from 'lucide-react'
import { Link } from 'react-router-dom'
import { CountdownBadge } from '@/components/CountdownBadge'
import { TaskTypeIcon } from '@/components/TaskTypeIcon'
import { Button } from '@/components/ui/button'
import { formatDateTime } from '@/lib/format'
import { TASK_TYPE_LABELS } from '@/lib/labels'
import { vietnamNow } from '@/lib/schedule'
import { describeDetail } from '@/lib/taskText'
import { cn } from '@/lib/utils'
import type { TodayItem } from '@/types/api'

interface TodayTaskCardProps {
  item: TodayItem
  /** Show the Hoàn thành / Hoãn đến mai buttons. */
  withActions: boolean
  /** "Hoàn thành" is the main button of the screen (tasks that are due); false makes both buttons light. */
  primary?: boolean
  /** The buttons of this card are locked while a request for it is running. */
  acting?: boolean
  /** Current Vietnam time, so the countdown follows a shared clock. Defaults to the time of rendering. */
  now?: string
  onComplete?: (item: TodayItem) => void
  onSnooze?: (item: TodayItem) => void
}

/** One task of the "Hôm nay" screen: what, where and when, with two big buttons when it is due. */
export function TodayTaskCard({
  item,
  withActions,
  primary = true,
  acting = false,
  now,
  onComplete,
  onSnooze,
}: TodayTaskCardProps) {
  const detail = describeDetail(item)
  const current = now ?? vietnamNow()
  const overdue = item.nextDueAt.slice(0, 10) < current.slice(0, 10)

  return (
    <li
      className={cn(
        'flex flex-col gap-4 rounded-2xl border bg-card p-4 shadow-sm',
        overdue && 'border-destructive/40',
      )}
    >
      <div className="flex items-start gap-3">
        <TaskTypeIcon type={item.type} />
        <div className="flex min-w-0 flex-1 flex-col gap-0.5">
          <div className="flex items-start justify-between gap-2">
            <div className="flex min-w-0 flex-col text-sm text-muted-foreground">
              {item.tankId !== null && item.tankName ? (
                <Link to={`/tanks/${item.tankId}`} className="truncate underline-offset-4 hover:underline">
                  {item.tankName}
                </Link>
              ) : (
                <span>Việc chung</span>
              )}
              <span>{TASK_TYPE_LABELS[item.type]}</span>
            </div>
            <CountdownBadge dueAt={item.nextDueAt} now={current} />
          </div>
          <p className="text-lg leading-snug font-semibold">{item.title}</p>
          {detail ? <p className="text-sm">{detail}</p> : null}
          {item.note ? <p className="text-sm whitespace-pre-wrap text-muted-foreground">{item.note}</p> : null}
          <p className="mt-1 flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
            <Clock className="size-4" aria-hidden="true" />
            <span>Hẹn: {formatDateTime(item.nextDueAt)}</span>
          </p>
        </div>
      </div>

      {withActions ? (
        <div className="flex flex-wrap gap-2">
          <Button
            variant={primary ? 'success' : 'outline'}
            size="lg"
            className="min-w-32 flex-1 px-3"
            disabled={acting}
            onClick={() => onComplete?.(item)}
          >
            <Check aria-hidden="true" />
            Hoàn thành
          </Button>
          <Button variant="outline" size="lg" className="min-w-32 flex-1 px-3" disabled={acting} onClick={() => onSnooze?.(item)}>
            <MoonStar aria-hidden="true" />
            Hoãn đến mai
          </Button>
        </div>
      ) : null}
    </li>
  )
}
