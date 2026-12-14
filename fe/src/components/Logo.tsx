import { cn } from '@/lib/utils'

interface LogoProps {
  className?: string
}

/** The brand logo (public/logo.svg). It has its own dark and orange colors, so keep it on a light background. */
export function Logo({ className }: LogoProps) {
  return <img src="/logo.svg" alt="Fish Caring" className={cn('h-14 w-auto', className)} />
}
