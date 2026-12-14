import { AlarmClock, BellPlus, Fish, Plus, Sparkles } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useVietnamNow } from '@/hooks/useVietnamNow'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { CompletionBurst } from '@/components/CompletionBurst'
import { FishIllustration } from '@/components/FishIllustration'
import { Logo } from '@/components/Logo'
import { PushBanner } from '@/components/PushBanner'
import { TodayTaskCard } from '@/components/TodayTaskCard'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { formatDateTime, formatDayLabel } from '@/lib/format'
import { playChime, unlockAudio } from '@/lib/chime'
import { GENERIC_ERROR } from '@/lib/messages'
import { vietnamNow } from '@/lib/schedule'
import { isCompletionSoundOn } from '@/lib/soundPreference'
import { useAppDispatch, useAppSelector } from '@/store/hooks'
import { fetchUnreadCount } from '@/store/notificationsSlice'
import { completeTask, fetchToday, snoozeTask } from '@/store/todaySlice'
import type { TodayItem } from '@/types/api'

/** "Hôm nay": what is due now or overdue (with the two action buttons) and what is still to come. */
export default function HomePage() {
  const dispatch = useAppDispatch()
  const user = useAppSelector((state) => state.auth.user)
  const { due, upcoming, status, error, actingId } = useAppSelector((state) => state.today)

  const now = useVietnamNow()
  // counts completions; a new value restarts the celebration, null removes it
  const [celebration, setCelebration] = useState<number | null>(null)
  const endCelebration = useCallback(() => setCelebration(null), [])

  useEffect(() => {
    void dispatch(fetchToday())
  }, [dispatch])

  // A task that was "coming up" has reached its time: ask again (at most once per clock tick) so it
  // moves to the due group.
  const reachedDue = upcoming.some((item) => item.nextDueAt <= now)
  const lastRefetchTick = useRef('')
  useEffect(() => {
    if (!reachedDue || status === 'loading' || lastRefetchTick.current === now) return
    lastRefetchTick.current = now
    void dispatch(fetchToday())
  }, [reachedDue, now, status, dispatch])

  async function handleComplete(item: TodayItem) {
    // audio may only start from a tap, so it is unlocked now and the "ting" plays once the server agrees
    const withSound = isCompletionSoundOn()
    if (withSound) unlockAudio()
    const result = await dispatch(completeTask(item.id))
    if (completeTask.fulfilled.match(result)) {
      setCelebration((count) => (count ?? 0) + 1)
      if (withSound) playChime()
      toast.success(`Đã hoàn thành “${item.title}”.`)
    } else {
      toast.error(result.payload?.message ?? GENERIC_ERROR)
    }
    void dispatch(fetchToday())
    // the notification of this task is now resolved
    void dispatch(fetchUnreadCount())
  }

  async function handleSnooze(item: TodayItem) {
    const result = await dispatch(snoozeTask(item.id))
    if (snoozeTask.fulfilled.match(result)) {
      toast.success(`Đã hoãn “${item.title}” đến ${formatDateTime(result.payload.nextDueAt)}.`)
    } else {
      toast.error(result.payload?.message ?? GENERIC_ERROR)
    }
    void dispatch(fetchToday())
    // the notification of this task is now resolved
    void dispatch(fetchUnreadCount())
  }

  const loading = status === 'idle' || (status === 'loading' && due.length === 0 && upcoming.length === 0)

  return (
    <div className="flex flex-col gap-5 pb-16">
      <header className="flex flex-col gap-3 rounded-2xl bg-linear-to-br from-hero-from to-hero-to p-5 text-hero-foreground shadow-md">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <p className="text-sm font-medium opacity-90">{formatDayLabel(vietnamNow())}</p>
            <h1 className="text-2xl font-bold break-words">Xin chào, {user?.displayName}</h1>
          </div>
          <div className="shrink-0 rounded-xl bg-white px-2 py-1 shadow-sm">
            <Logo className="h-9" />
          </div>
        </div>
        {!loading && (due.length > 0 || upcoming.length > 0) ? (
          <p className="flex flex-wrap gap-2 text-sm font-semibold">
            <span className="rounded-full bg-black/20 px-3 py-1">{due.length} việc cần làm ngay</span>
            <span className="rounded-full bg-black/20 px-3 py-1">{upcoming.length} việc sắp tới</span>
          </p>
        ) : (
          <p className="text-sm opacity-90">Chúc bạn một ngày chăm cá vui vẻ!</p>
        )}
      </header>

      <PushBanner />

      {loading ? (
        <div className="flex flex-col gap-3" aria-busy="true" aria-label="Đang tải việc hôm nay">
          <Skeleton className="h-36 w-full" />
          <Skeleton className="h-36 w-full" />
        </div>
      ) : status === 'failed' && due.length === 0 && upcoming.length === 0 ? (
        <div role="alert" className="flex flex-col items-center gap-3 rounded-xl border border-destructive/40 px-6 py-8 text-center">
          <p className="text-destructive">{error}</p>
          <Button variant="outline" onClick={() => void dispatch(fetchToday())}>
            Thử lại
          </Button>
        </div>
      ) : due.length === 0 && upcoming.length === 0 ? (
        <section className="flex flex-col items-center gap-5 rounded-2xl border bg-card px-5 py-8 text-center shadow-sm">
          <FishIllustration />
          <div className="flex flex-col gap-1">
            <h2 className="text-lg font-semibold">Hôm nay không có việc gì, nghỉ ngơi thôi</h2>
            <p className="text-sm text-muted-foreground">
              Khi bạn đặt lịch chăm sóc, những việc cần làm trong ngày sẽ hiện ở đây.
            </p>
          </div>
          <ol aria-label="Bắt đầu với Fish Caring" className="flex w-full flex-col gap-2 text-left">
            {[
              { to: '/tanks/new', icon: Fish, title: 'Thêm bể đầu tiên', hint: 'Ghi lại bể và đàn cá của bạn' },
              { to: '/tasks/new', icon: AlarmClock, title: 'Đặt lịch chăm', hint: 'Cho ăn, thay nước, bón phân' },
              { to: '/settings', icon: BellPlus, title: 'Bật thông báo', hint: 'Được nhắc đúng giờ trên điện thoại' },
            ].map((step, index) => (
              <li key={step.to}>
                <Link
                  to={step.to}
                  className="flex min-h-14 items-center gap-3 rounded-xl bg-muted px-3 py-2 transition-colors outline-none hover:bg-accent focus-visible:ring-[3px] focus-visible:ring-ring/50"
                >
                  <span className="flex size-8 shrink-0 items-center justify-center rounded-full bg-primary text-sm font-bold text-primary-foreground">
                    {index + 1}
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold">{step.title}</span>
                    <span className="block text-sm text-muted-foreground">{step.hint}</span>
                  </span>
                  <step.icon className="size-5 shrink-0 text-muted-foreground" aria-hidden="true" />
                </Link>
              </li>
            ))}
          </ol>
        </section>
      ) : (
        <>
          {due.length > 0 ? (
            <section aria-labelledby="due-heading" className="flex flex-col gap-3">
              <h2 id="due-heading" className="flex items-center gap-2 text-lg font-semibold">
                <Sparkles className="size-5 text-primary" aria-hidden="true" />
                Đến giờ / Quá hạn
              </h2>
              <ul className="flex flex-col gap-3">
                {due.map((item) => (
                  <TodayTaskCard
                    key={item.id}
                    item={item}
                    withActions
                    acting={actingId === item.id}
                    now={now}
                    onComplete={(task) => void handleComplete(task)}
                    onSnooze={(task) => void handleSnooze(task)}
                  />
                ))}
              </ul>
            </section>
          ) : null}

          {upcoming.length > 0 ? (
            <section aria-labelledby="upcoming-heading" className="flex flex-col gap-3">
              <h2 id="upcoming-heading" className="text-lg font-semibold text-muted-foreground">
                Sắp tới hôm nay
              </h2>
              <ul className="flex flex-col gap-3">
                {upcoming.map((item) => (
                  <TodayTaskCard
                    key={item.id}
                    item={item}
                    withActions
                    primary={false}
                    acting={actingId === item.id}
                    now={now}
                    onComplete={(task) => void handleComplete(task)}
                    onSnooze={(task) => void handleSnooze(task)}
                  />
                ))}
              </ul>
            </section>
          ) : null}
        </>
      )}

      {celebration !== null ? <CompletionBurst key={celebration} onDone={endCelebration} /> : null}

      <div className="pointer-events-none fixed inset-x-0 bottom-20 z-30 mx-auto flex max-w-md justify-end px-4 md:max-w-2xl">
        <Button asChild size="lg" className="pointer-events-auto rounded-full shadow-lg">
          <Link to="/tasks/new" aria-label="Thêm lịch chăm">
            <Plus aria-hidden="true" />
            Thêm lịch
          </Link>
        </Button>
      </div>
    </div>
  )
}
