import type { ReactNode } from 'react'

/** Save / cancel bar that stays flush above the bottom navigation (64px tall plus its 1px border and the iPhone safe area) while a long form scrolls. */
export function StickyActions({ children }: { children: ReactNode }) {
  return (
    <div className="sticky bottom-[calc(4rem+1px+env(safe-area-inset-bottom))] z-30 -mx-4 flex gap-3 border-t bg-background/90 px-4 py-3 backdrop-blur supports-[backdrop-filter]:bg-background/75">
      {children}
    </div>
  )
}
