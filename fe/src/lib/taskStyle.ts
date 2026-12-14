import { ClipboardList, Droplets, Sprout, Utensils, type LucideIcon } from 'lucide-react'
import type { TaskType } from '@/types/api'

/** Icon and color classes (design tokens from index.css) of each kind of task. */
export interface TaskStyle {
  icon: LucideIcon
  /** Soft background + readable foreground, for the icon tile and the small chip. */
  tile: string
}

export const TASK_STYLES: Record<TaskType, TaskStyle> = {
  FEED: { icon: Utensils, tile: 'bg-feed-soft text-feed' },
  WATER_CHANGE: { icon: Droplets, tile: 'bg-water-soft text-water' },
  FERTILIZE: { icon: Sprout, tile: 'bg-fert-soft text-fert' },
  OTHER: { icon: ClipboardList, tile: 'bg-other-soft text-other' },
}

/** Tank avatars cycle through the same four tones so every tank has its own color. */
const TANK_TONES = [
  'bg-water-soft text-water',
  'bg-fert-soft text-fert',
  'bg-feed-soft text-feed',
  'bg-other-soft text-other',
] as const

export function tankTone(tankId: number): string {
  return TANK_TONES[Math.abs(tankId) % TANK_TONES.length]
}
