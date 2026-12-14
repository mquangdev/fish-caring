import { TASK_STYLES } from '@/lib/taskStyle'
import { cn } from '@/lib/utils'
import type { TaskType } from '@/types/api'

interface TaskTypeIconProps {
  type: TaskType
  className?: string
}

/** Rounded colored square with the icon of the kind of task (decorative, the label is next to it). */
export function TaskTypeIcon({ type, className }: TaskTypeIconProps) {
  const { icon: Icon, tile } = TASK_STYLES[type]
  return (
    <span className={cn('flex size-11 shrink-0 items-center justify-center rounded-xl', tile, className)} aria-hidden="true">
      <Icon className="size-5" />
    </span>
  )
}
