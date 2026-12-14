import { Check } from 'lucide-react'
import { useEffect } from 'react'

/** How long the animation lasts before the parent is told to remove it. */
const DURATION_MS = 1000

const DOTS = ['[--a:0deg]', '[--a:45deg]', '[--a:90deg]', '[--a:135deg]', '[--a:180deg]', '[--a:225deg]', '[--a:270deg]', '[--a:315deg]']

interface CompletionBurstProps {
  onDone: () => void
}

/** A green tick that pops up in the middle of the screen with a ring and sparks. Decorative only (the toast says it in words). */
export function CompletionBurst({ onDone }: CompletionBurstProps) {
  useEffect(() => {
    const timer = window.setTimeout(onDone, DURATION_MS)
    return () => window.clearTimeout(timer)
  }, [onDone])

  return (
    <div
      aria-hidden="true"
      data-testid="completion-burst"
      className="pointer-events-none fixed inset-0 z-50 flex items-center justify-center"
    >
      <div className="relative flex size-24 items-center justify-center">
        <span className="celebrate-ring absolute inset-0 rounded-full border-4 border-success" />
        {DOTS.map((angle) => (
          <span
            key={angle}
            className={`celebrate-dot absolute top-1/2 left-1/2 -mt-1 -ml-1 size-2 rounded-full bg-success ${angle}`}
          />
        ))}
        <span className="celebrate-badge flex size-24 items-center justify-center rounded-full bg-success text-success-foreground shadow-lg">
          <Check className="size-12" strokeWidth={3} />
        </span>
      </div>
    </div>
  )
}
