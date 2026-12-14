import { ArrowLeft, Fish, Pencil, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/ConfirmDialog'
import { EmptyState } from '@/components/EmptyState'
import { CareLogList } from '@/components/CareLogList'
import { TaskList } from '@/components/TaskList'
import { Button } from '@/components/ui/button'
import { FishIllustration } from '@/components/FishIllustration'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Skeleton } from '@/components/ui/skeleton'
import { formatDate, formatDimensions, formatLiters } from '@/lib/format'
import { parseId } from '@/lib/ids'
import { fishStatusLabel } from '@/lib/labels'
import { tankTone } from '@/lib/taskStyle'
import { cn } from '@/lib/utils'
import { useAppDispatch, useAppSelector } from '@/store/hooks'
import { fetchTankLogs } from '@/store/logsSlice'
import { clearCurrent, deleteTank, fetchTank } from '@/store/tanksSlice'
import type { Fish as FishItem, FishStatus } from '@/types/api'

const STATUS_ORDER: FishStatus[] = ['ALIVE', 'DEAD']

function totalOf(fish: FishItem[]): number {
  return fish.reduce((sum, item) => sum + item.quantity, 0)
}

export default function TankDetailPage() {
  const dispatch = useAppDispatch()
  const navigate = useNavigate()
  const { id } = useParams()
  const tankId = parseId(id)

  const { current, detailStatus, detailError, detailNotFound, deleteStatus, deleteError } = useAppSelector(
    (state) => state.tanks,
  )
  const { tankLogs, tankLogsFor, tankStatus, tankError } = useAppSelector((state) => state.logs)
  const [confirmOpen, setConfirmOpen] = useState(false)

  useEffect(() => {
    dispatch(clearCurrent())
    if (tankId !== null) {
      void dispatch(fetchTank(tankId))
      void dispatch(fetchTankLogs(tankId))
    }
  }, [dispatch, tankId])

  const backButton = (
    <Button asChild variant="ghost" size="icon" aria-label="Quay lại danh sách bể">
      <Link to="/tanks">
        <ArrowLeft aria-hidden="true" />
      </Link>
    </Button>
  )

  if (tankId === null || detailNotFound) {
    return (
      <div className="flex flex-col gap-6">
        {backButton}
        <EmptyState
          icon={Fish}
          title="Không tìm thấy bể"
          description="Bể này không tồn tại hoặc đã bị xoá."
          action={
            <Button asChild>
              <Link to="/tanks">Về danh sách bể</Link>
            </Button>
          }
        />
      </div>
    )
  }

  if (detailStatus === 'failed') {
    return (
      <div className="flex flex-col gap-6">
        {backButton}
        <div role="alert" className="flex flex-col items-center gap-3 rounded-xl border border-destructive/40 px-6 py-8 text-center">
          <p className="text-destructive">{detailError}</p>
          <Button variant="outline" onClick={() => void dispatch(fetchTank(tankId))}>
            Thử lại
          </Button>
        </div>
      </div>
    )
  }

  if (!current || current.id !== tankId) {
    return (
      <div className="flex flex-col gap-6" aria-busy="true" aria-label="Đang tải bể">
        {backButton}
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-32 w-full" />
        <Skeleton className="h-32 w-full" />
      </div>
    )
  }

  const tank = current

  async function handleDelete() {
    const result = await dispatch(deleteTank(tank.id))
    if (deleteTank.fulfilled.match(result)) {
      setConfirmOpen(false)
      toast.success('Đã xoá bể.')
      navigate('/tanks', { replace: true })
    }
  }

  const aliveCount = totalOf(tank.fish.filter((item) => item.status === 'ALIVE'))

  return (
    <div className="flex flex-col gap-5">
      <div className="flex items-center gap-1">
        {backButton}
        <span className="min-w-0 flex-1" />
        <Button asChild variant="outline" size="sm">
          <Link to={`/tanks/${tank.id}/edit`}>
            <Pencil aria-hidden="true" />
            Sửa bể
          </Link>
        </Button>
      </div>

      <header className="flex flex-col gap-4 rounded-2xl border bg-card p-4 shadow-sm">
        <div className="flex items-center gap-3">
          <span
            className={cn('flex size-16 shrink-0 items-center justify-center rounded-2xl', tankTone(tank.id))}
            aria-hidden="true"
          >
            <Fish className="size-8" />
          </span>
          <h1 className="min-w-0 flex-1 text-2xl leading-tight font-bold break-words">{tank.name}</h1>
        </div>
        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 text-sm">
          <dt className="text-muted-foreground">Cá còn sống</dt>
          <dd className="font-medium">{aliveCount} con</dd>
          {tank.volumeLiters !== null ? (
            <>
              <dt className="text-muted-foreground">Thể tích</dt>
              <dd className="font-medium">{formatLiters(tank.volumeLiters)}</dd>
            </>
          ) : null}
          {tank.lengthCm !== null && tank.widthCm !== null && tank.heightCm !== null ? (
            <>
              <dt className="text-muted-foreground">Kích thước</dt>
              <dd className="font-medium">{formatDimensions(tank.lengthCm, tank.widthCm, tank.heightCm)}</dd>
            </>
          ) : null}
          {tank.setupDate ? (
            <>
              <dt className="text-muted-foreground">Ngày setup</dt>
              <dd className="font-medium">{formatDate(tank.setupDate)}</dd>
            </>
          ) : null}
          {tank.note ? (
            <>
              <dt className="text-muted-foreground">Ghi chú</dt>
              <dd className="whitespace-pre-wrap">{tank.note}</dd>
            </>
          ) : null}
        </dl>
      </header>

      <Tabs defaultValue="tasks" className="flex flex-col gap-4">
        <TabsList aria-label="Nội dung của bể">
          <TabsTrigger value="tasks">Lịch chăm</TabsTrigger>
          <TabsTrigger value="fish">Cá</TabsTrigger>
          <TabsTrigger value="logs">Lịch sử</TabsTrigger>
        </TabsList>

        <TabsContent value="tasks" className="flex flex-col gap-3">
          {tank.tasks.length === 0 ? (
            <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed bg-card/60 px-4 py-8 text-center">
              <FishIllustration className="h-14" />
              <p className="text-sm text-muted-foreground">Chưa có lịch chăm</p>
              <Button asChild>
                <Link to={`/tanks/${tank.id}/tasks/new`}>Thêm lịch chăm</Link>
              </Button>
            </div>
          ) : (
            <>
              <TaskList tasks={tank.tasks} onChanged={() => void dispatch(fetchTank(tank.id))} />
              <Button asChild variant="outline">
                <Link to={`/tanks/${tank.id}/tasks/new`}>
                  <Plus aria-hidden="true" />
                  Thêm lịch chăm
                </Link>
              </Button>
            </>
          )}
        </TabsContent>

        <TabsContent value="fish" className="flex flex-col gap-3">
          {tank.fish.length === 0 ? (
            <p className="rounded-2xl border border-dashed bg-card/60 px-4 py-8 text-center text-sm text-muted-foreground">
              Chưa có cá nào. Bấm “Sửa bể” để thêm cá.
            </p>
          ) : (
            STATUS_ORDER.map((status) => {
              const group = tank.fish.filter((item) => item.status === status)
              if (group.length === 0) return null
              return (
                <div key={status} className="flex flex-col gap-2">
                  <h3 className="text-sm font-semibold text-muted-foreground">
                    {fishStatusLabel(status)} · {totalOf(group)} con
                  </h3>
                  <ul className="flex flex-col gap-2">
                    {group.map((item) => (
                      <li
                        key={item.id}
                        className="flex items-center justify-between gap-3 rounded-xl border bg-card px-4 py-3 shadow-sm"
                      >
                        <span className="min-w-0 flex-1 truncate">{item.speciesName}</span>
                        <span className="shrink-0 font-semibold">{item.quantity} con</span>
                      </li>
                    ))}
                  </ul>
                </div>
              )
            })
          )}
        </TabsContent>

        <TabsContent value="logs">
          <CareLogList
            logs={tankLogsFor === tank.id ? tankLogs : []}
            status={tankLogsFor === tank.id ? tankStatus : 'idle'}
            error={tankError}
            onRetry={() => void dispatch(fetchTankLogs(tank.id))}
          />
        </TabsContent>
      </Tabs>

      <Button variant="ghost" className="self-center text-destructive" onClick={() => setConfirmOpen(true)}>
        <Trash2 aria-hidden="true" />
        Xoá bể
      </Button>

      <ConfirmDialog
        open={confirmOpen}
        onOpenChange={setConfirmOpen}
        title={`Xoá bể “${tank.name}”?`}
        description="Cá, lịch chăm và nhật ký của bể này cũng bị xoá và không khôi phục được."
        confirmLabel="Xoá bể"
        onConfirm={() => void handleDelete()}
        loading={deleteStatus === 'loading'}
        error={deleteError}
      />
    </div>
  )
}
