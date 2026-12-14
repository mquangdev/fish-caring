import type { ReactNode } from 'react'

/** Save / cancel bar that stays above the bottom navigation while a long form scrolls. */
export function StickyActions({ children }: { children: ReactNode }) {
  return (
    <div className="sticky bottom-20 z-30 -mx-4 flex gap-3 border-t bg-background/90 px-4 py-3 backdrop-blur supports-[backdrop-filter]:bg-background/75">
      {children}
    </div>
  )
}
