import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { AuthLayout } from '@/components/AuthLayout'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { RESET_LINK_INVALID } from '@/lib/messages'
import { validatePassword, validatePasswordConfirm } from '@/lib/validation'
import { clearAuthError, resetPassword } from '@/store/authSlice'
import { useAppDispatch, useAppSelector } from '@/store/hooks'

export default function ResetPasswordPage() {
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const token = params.get('token') ?? ''
  const { status, error, fieldErrors } = useAppSelector((state) => state.auth)

  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [errors, setErrors] = useState<{ password?: string | null; confirmPassword?: string | null }>({})

  useEffect(() => {
    dispatch(clearAuthError())
  }, [dispatch])

  const submitting = status === 'loading'

  if (!token) {
    return (
      <AuthLayout title="Liên kết chưa đúng" description="Không tìm thấy mã đặt lại mật khẩu trong liên kết này.">
        <div className="flex flex-col gap-4">
          <p role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
            Liên kết đặt lại mật khẩu không hợp lệ. Hãy yêu cầu một liên kết mới.
          </p>
          <Button asChild size="lg">
            <Link to="/forgot-password">Yêu cầu liên kết mới</Link>
          </Button>
        </div>
      </AuthLayout>
    )
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const next = {
      password: validatePassword(password),
      confirmPassword: validatePasswordConfirm(password, confirmPassword),
    }
    setErrors(next)
    if (next.password || next.confirmPassword) return

    const result = await dispatch(resetPassword({ token, password }))
    if (resetPassword.fulfilled.match(result)) {
      toast.success('Đã đổi mật khẩu. Hãy đăng nhập bằng mật khẩu mới.')
      navigate('/login', { replace: true })
    }
  }

  const linkIsBad = error === RESET_LINK_INVALID

  return (
    <AuthLayout title="Đặt mật khẩu mới" description="Chọn mật khẩu mới cho tài khoản Fish Caring của bạn.">
      <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
        {error ? (
          <div role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
            <p>{error}</p>
            {linkIsBad ? (
              <Link
                to="/forgot-password"
                className="inline-block py-3 font-medium underline underline-offset-4"
              >
                Yêu cầu liên kết mới
              </Link>
            ) : null}
          </div>
        ) : null}
        <FormField
          id="password"
          label="Mật khẩu mới"
          type="password"
          autoComplete="new-password"
          hint="Tối thiểu 8 ký tự."
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={errors.password ?? fieldErrors.password}
        />
        <FormField
          id="confirmPassword"
          label="Nhập lại mật khẩu mới"
          type="password"
          autoComplete="new-password"
          value={confirmPassword}
          onChange={(e) => setConfirmPassword(e.target.value)}
          error={errors.confirmPassword}
        />
        <Button type="submit" size="lg" disabled={submitting}>
          {submitting ? 'Đang lưu...' : 'Đổi mật khẩu'}
        </Button>
      </form>
    </AuthLayout>
  )
}
