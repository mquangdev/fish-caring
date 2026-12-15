import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { AuthLayout } from '@/components/AuthLayout'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { validateEmail } from '@/lib/validation'
import { clearAuthError, forgotPassword } from '@/store/authSlice'
import { useAppDispatch, useAppSelector } from '@/store/hooks'

export default function ForgotPasswordPage() {
  const dispatch = useAppDispatch()
  const { status, error } = useAppSelector((state) => state.auth)

  const [email, setEmail] = useState('')
  const [emailError, setEmailError] = useState<string | null>(null)
  const [sentTo, setSentTo] = useState<string | null>(null)

  useEffect(() => {
    dispatch(clearAuthError())
  }, [dispatch])

  const submitting = status === 'loading'

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const problem = validateEmail(email)
    setEmailError(problem)
    if (problem) return

    const result = await dispatch(forgotPassword(email.trim()))
    if (forgotPassword.fulfilled.match(result)) {
      setSentTo(email.trim())
    }
  }

  if (sentTo) {
    return (
      <AuthLayout title="Kiểm tra email của bạn" description="Chúng tôi đã xử lý yêu cầu của bạn.">
        <div className="flex flex-col gap-4">
          <p role="status" className="rounded-lg bg-secondary px-3 py-3 text-sm text-secondary-foreground">
            Nếu <strong className="break-all">{sentTo}</strong> đã đăng ký, bạn sẽ nhận được email kèm liên kết đặt
            lại mật khẩu trong ít phút. Liên kết dùng được một lần và hết hạn sau 30 phút. Nếu chưa thấy, hãy xem
            cả mục thư rác.
          </p>
          <Button asChild size="lg">
            <Link to="/login">Quay lại đăng nhập</Link>
          </Button>
          <Button type="button" variant="ghost" onClick={() => setSentTo(null)}>
            Nhập email khác
          </Button>
        </div>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout
      title="Quên mật khẩu?"
      description="Nhập email đã đăng ký, chúng tôi sẽ gửi liên kết để bạn đặt mật khẩu mới."
    >
      <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
        {error ? (
          <p role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
            {error}
          </p>
        ) : null}
        <FormField
          id="email"
          label="Email"
          type="email"
          inputMode="email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={emailError}
        />
        <Button type="submit" size="lg" disabled={submitting}>
          {submitting ? 'Đang gửi...' : 'Gửi liên kết đặt lại'}
        </Button>
        <p className="text-center text-sm text-muted-foreground">
          Nhớ ra rồi?{' '}
          <Link to="/login" className="inline-block py-3 font-medium text-primary underline-offset-4 hover:underline">
            Đăng nhập
          </Link>
        </p>
      </form>
    </AuthLayout>
  )
}
