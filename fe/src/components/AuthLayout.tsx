import type { ReactNode } from 'react'
import { FishIllustration } from '@/components/FishIllustration'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'

interface AuthLayoutProps {
  title: string
  description: string
  children: ReactNode
}

/** Frame shared by the login and register screens: a bright header with the app name, then the form card. */
export function AuthLayout({ title, description, children }: AuthLayoutProps) {
  return (
    <main className="mx-auto flex min-h-screen w-full max-w-md flex-col gap-6 px-4 py-6">
      <div className="flex flex-col items-center gap-2 rounded-2xl bg-linear-to-br from-hero-from to-hero-to px-5 py-6 text-center text-hero-foreground shadow-md">
        <div className="rounded-full bg-white/90 px-4 py-2">
          <FishIllustration className="h-14" />
        </div>
        <p className="text-2xl font-bold">Fish Caring</p>
        <p className="text-sm opacity-90">Nhắc bạn chăm cá đúng giờ, bể nào cũng khoẻ.</p>
      </div>
      <Card>
        <CardHeader>
          <CardTitle className="text-2xl">{title}</CardTitle>
          <CardDescription>{description}</CardDescription>
        </CardHeader>
        <CardContent>{children}</CardContent>
      </Card>
    </main>
  )
}
