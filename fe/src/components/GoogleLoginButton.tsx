import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { GOOGLE_MESSAGES } from '@/lib/messages'
import { isGoogleLoginEnabled, startGoogleLogin } from '@/lib/googleLogin'

/** "or" divider + "Đăng nhập bằng Google" button. Renders nothing when Google sign-in is not set up. */
export function GoogleLoginButton({ label = 'Đăng nhập bằng Google' }: { label?: string }) {
  const [error, setError] = useState<string | null>(null)
  if (!isGoogleLoginEnabled()) return null

  function handleClick() {
    const url = startGoogleLogin()
    if (!url) {
      setError(GOOGLE_MESSAGES.notReady)
      return
    }
    window.location.assign(url)
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center gap-3 text-sm text-muted-foreground" aria-hidden="true">
        <span className="h-px flex-1 bg-border" />
        hoặc
        <span className="h-px flex-1 bg-border" />
      </div>
      <Button type="button" variant="outline" size="lg" onClick={handleClick}>
        <img src="/google-g.svg" alt="" className="mr-2 size-5" />
        {label}
      </Button>
      {error ? (
        <p role="alert" className="text-center text-sm text-destructive">
          {error}
        </p>
      ) : null}
    </div>
  )
}
