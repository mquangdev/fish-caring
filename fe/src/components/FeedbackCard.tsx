import { Send } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { FEEDBACK_MAX_LENGTH, validateFeedback } from '@/lib/validation'
import { clearFeedbackError, sendFeedback } from '@/store/feedbackSlice'
import { useAppDispatch, useAppSelector } from '@/store/hooks'

/** A small form to tell the developer what to improve. Messages are only sent, never listed back. */
export function FeedbackCard() {
  const dispatch = useAppDispatch()
  const { status, error, fieldErrors } = useAppSelector((state) => state.feedback)
  const [message, setMessage] = useState('')
  const [localError, setLocalError] = useState<string | null>(null)
  const sending = status === 'loading'

  useEffect(() => {
    dispatch(clearFeedbackError())
  }, [dispatch])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const problem = validateFeedback(message)
    setLocalError(problem)
    if (problem) return

    const result = await dispatch(sendFeedback(message.trim()))
    if (sendFeedback.fulfilled.match(result)) {
      setMessage('')
      toast.success('Đã gửi góp ý. Cảm ơn bạn!')
    }
  }

  const fieldError = localError ?? fieldErrors.message ?? null

  return (
    <Card>
      <CardHeader>
        <CardTitle>Góp ý cho nhà phát triển</CardTitle>
        <CardDescription>Bạn muốn app có thêm tính năng gì, hoặc thấy chỗ nào chưa tiện? Hãy cho mình biết.</CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} noValidate className="flex flex-col gap-4">
          {error && !fieldErrors.message ? (
            <p role="alert" className="rounded-lg bg-destructive/10 px-3 py-2 text-sm text-destructive">
              {error}
            </p>
          ) : null}
          <div className="flex flex-col gap-2">
            <Label htmlFor="feedback">Nội dung góp ý</Label>
            <Textarea
              id="feedback"
              rows={4}
              value={message}
              placeholder="Ví dụ: mong có thêm nhắc kiểm tra nhiệt độ nước"
              onChange={(e) => setMessage(e.target.value)}
              aria-invalid={fieldError ? true : undefined}
              aria-describedby="feedback-count"
            />
            <div className="flex items-start justify-between gap-3 text-sm">
              {fieldError ? (
                <p role="alert" className="text-destructive">
                  {fieldError}
                </p>
              ) : (
                <span />
              )}
              <span id="feedback-count" className="shrink-0 text-muted-foreground">
                {message.length}/{FEEDBACK_MAX_LENGTH}
              </span>
            </div>
          </div>
          <Button type="submit" disabled={sending}>
            <Send aria-hidden="true" />
            {sending ? 'Đang gửi...' : 'Gửi góp ý'}
          </Button>
        </form>
      </CardContent>
    </Card>
  )
}
