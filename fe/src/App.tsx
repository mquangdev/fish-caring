import { lazy, Suspense } from 'react'
import { Route, Routes, useLocation } from 'react-router-dom'
import { AppLayout } from '@/components/AppLayout'
import { ErrorBoundary } from '@/components/ErrorBoundary'
import { RequireAuth } from '@/components/RequireAuth'
import { Skeleton } from '@/components/ui/skeleton'
import { Toaster } from '@/components/ui/sonner'
import HomePage from '@/pages/HomePage'
import LoginPage from '@/pages/LoginPage'
import NotFoundPage from '@/pages/NotFoundPage'
import RegisterPage from '@/pages/RegisterPage'

// The first screens (home, login, register) load with the app; the rest load when first opened.
const ForgotPasswordPage = lazy(() => import('@/pages/ForgotPasswordPage'))
const ResetPasswordPage = lazy(() => import('@/pages/ResetPasswordPage'))
const NotificationsPage = lazy(() => import('@/pages/NotificationsPage'))
const SettingsPage = lazy(() => import('@/pages/SettingsPage'))
const TankDetailPage = lazy(() => import('@/pages/TankDetailPage'))
const TankFormPage = lazy(() => import('@/pages/TankFormPage'))
const TaskFormPage = lazy(() => import('@/pages/TaskFormPage'))
const TanksPage = lazy(() => import('@/pages/TanksPage'))

function PageFallback() {
  return (
    <div role="status" aria-label="Đang tải trang" className="space-y-4 p-4">
      <Skeleton className="h-8 w-1/2" />
      <Skeleton className="h-24 w-full" />
      <Skeleton className="h-24 w-full" />
    </div>
  )
}

export default function App() {
  const { pathname } = useLocation()
  return (
    <>
      <ErrorBoundary resetKey={pathname}>
        <Suspense fallback={<PageFallback />}>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route element={<RequireAuth />}>
              <Route element={<AppLayout />}>
                <Route path="/" element={<HomePage />} />
                <Route path="/tanks" element={<TanksPage />} />
                <Route path="/tanks/new" element={<TankFormPage />} />
                <Route path="/tanks/:id" element={<TankDetailPage />} />
                <Route path="/tanks/:id/edit" element={<TankFormPage />} />
                <Route path="/tanks/:id/tasks/new" element={<TaskFormPage />} />
                <Route path="/tasks/new" element={<TaskFormPage />} />
                <Route path="/tasks/:taskId/edit" element={<TaskFormPage />} />
                <Route path="/tasks/:taskId/copy" element={<TaskFormPage />} />
                <Route path="/notifications" element={<NotificationsPage />} />
                <Route path="/settings" element={<SettingsPage />} />
              </Route>
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </Suspense>
      </ErrorBoundary>
      <Toaster />
    </>
  )
}
