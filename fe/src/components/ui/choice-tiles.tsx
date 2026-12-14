import type { LucideIcon } from 'lucide-react'
import * as React from 'react'
import { cn } from '@/lib/utils'

export interface ChoiceTileOption<T extends string> {
  value: T
  label: string
  icon: LucideIcon
  /** Color classes of the icon tile, e.g. "bg-water-soft text-water". */
  tone: string
}

interface ChoiceTilesProps<T extends string> {
  /** Accessible name of the whole group. */
  label: string
  value: T
  options: ChoiceTileOption<T>[]
  onChange: (value: T) => void
  disabled?: boolean
}

/** Choose one of a few options with big icon tiles (four fit in a row on a phone). Arrow keys move the choice. */
export function ChoiceTiles<T extends string>({ label, value, options, onChange, disabled }: ChoiceTilesProps<T>) {
  const refs = React.useRef<(HTMLButtonElement | null)[]>([])

  function handleKeyDown(event: React.KeyboardEvent, index: number) {
    const step =
      event.key === 'ArrowRight' || event.key === 'ArrowDown' ? 1 : event.key === 'ArrowLeft' || event.key === 'ArrowUp' ? -1 : 0
    if (step === 0) return
    event.preventDefault()
    const next = (index + step + options.length) % options.length
    onChange(options[next].value)
    refs.current[next]?.focus()
  }

  return (
    <div role="radiogroup" aria-label={label} data-slot="choice-tiles" className="grid grid-cols-4 gap-2">
      {options.map((option, index) => {
        const selected = option.value === value
        const Icon = option.icon
        return (
          <button
            key={option.value}
            ref={(element) => {
              refs.current[index] = element
            }}
            type="button"
            role="radio"
            aria-checked={selected}
            tabIndex={selected ? 0 : -1}
            disabled={disabled}
            onClick={() => onChange(option.value)}
            onKeyDown={(event) => handleKeyDown(event, index)}
            className={cn(
              'flex min-h-20 flex-col items-center justify-center gap-1.5 rounded-xl border-2 px-1 py-2 text-xs font-medium transition-colors outline-none',
              'focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50',
              selected ? 'border-primary bg-accent text-accent-foreground' : 'border-transparent bg-muted text-muted-foreground hover:text-foreground',
            )}
          >
            <span className={cn('flex size-9 items-center justify-center rounded-lg', option.tone)} aria-hidden="true">
              <Icon className="size-5" />
            </span>
            {option.label}
          </button>
        )
      })}
    </div>
  )
}
