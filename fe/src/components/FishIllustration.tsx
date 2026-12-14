import { cn } from '@/lib/utils'

interface FishIllustrationProps {
  className?: string
}

/** Small friendly fish with bubbles, drawn in theme colors. Decorative only. */
export function FishIllustration({ className }: FishIllustrationProps) {
  return (
    <svg viewBox="0 0 120 80" className={cn('h-20 w-auto', className)} aria-hidden="true" focusable="false">
      <circle cx="96" cy="14" r="4" className="fill-primary/25" />
      <circle cx="106" cy="28" r="2.5" className="fill-primary/25" />
      <circle cx="88" cy="26" r="2" className="fill-primary/25" />
      <path d="M84 40 L108 24 L104 40 L108 56 Z" className="fill-primary/60" />
      <ellipse cx="54" cy="40" rx="36" ry="24" className="fill-primary" />
      <path d="M40 22 Q54 12 68 22 Q54 20 40 22 Z" className="fill-primary/60" />
      <circle cx="34" cy="35" r="5" className="fill-primary-foreground" />
      <circle cx="33" cy="35" r="2.2" className="fill-foreground" />
      <path d="M22 46 Q28 50 34 47" className="fill-none stroke-primary-foreground" strokeWidth="2" strokeLinecap="round" />
    </svg>
  )
}
