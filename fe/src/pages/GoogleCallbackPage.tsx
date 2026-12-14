import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { AuthLayout } from '@/components/AuthLayout'
import { Skeleton } from '@/components/ui/skeleton'
import { Button } from '@/components/ui/button'
import { readGoogleCallback } from '@/lib/googleLogin'
import { GOOGLE_MESSAGES } from '@/lib/messages'
import { loginWithGoogle } from '@/store/authSlice'
import { useAppDispatch, useAppSelector } from '@/store/hooks'

/** Where Google sends the person back. Checks the answer, signs in, then opens the app. */
export default function GoogleCallbackPage() {
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const { token, user } = useAppSelector((state) => state.auth)
  const [error, setError] = useState<string | null>(null)
  const started = useRef(false)

  useEffect(() => {
    if (started.current) return
    started.current = true
    const result = readGoogleCallback(window.location.hash)
    // the token must not stay in the address bar or the history
    window.history.replaceState(null, '', window.location.pathname)
    if (!result.ok) {
      setError(GOOGLE_MESSAGES[result.reason])
      return
    }
    void dispatch(loginWithGoogle({ idToken: result.idToken, nonce: result.nonce })).then((action) => {
      if (loginWithGoogle.fulfilled.match(action)) {
        navigate('/', { replace: true })
      } else {
        setError(action.payload?.message ?? GOOGLE_MESSAGES.invalid)
      }
    })
  }, [dispatch, navigate])

  if (token && user && !error) return <Navigate to="/" replace />

  return (
    <AuthLayout title="Đăng nhập bằng Google" description="Chờ một chút nhé, đang xác nhận tài khoản của bạn.">
      {error ? (
        <div className="flex flex-col gap-4">
          <p role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
            {error}
          </p>
          <Button asChild size="lg">
            <Link to="/login">Quay lại đăng nhập</Link>
          </Button>
        </div>
      ) : (
        <div role="status" aria-label="Đang đăng nhập" className="space-y-3">
          <Skeleton className="h-6 w-2/3" />
          <Skeleton className="h-12 w-full" />
        </div>
      )}
    </AuthLayout>
  )
}
