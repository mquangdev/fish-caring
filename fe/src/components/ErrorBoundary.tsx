import { TriangleAlert } from 'lucide-react'
import { Component, type ErrorInfo, type ReactNode } from 'react'
import { EmptyState } from '@/components/EmptyState'
import { Button } from '@/components/ui/button'

interface ErrorBoundaryProps {
  /** When this value changes (the route, for example) a shown error is cleared. */
  resetKey?: string
  children: ReactNode
}

interface ErrorBoundaryState {
  failed: boolean
}

/**
 * Last safety net: a screen that throws while rendering shows a friendly message with a way out
 * instead of a blank page.
 */
export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { failed: false }

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { failed: true }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Screen crashed while rendering', error, info.componentStack)
  }

  componentDidUpdate(previous: ErrorBoundaryProps) {
    if (this.state.failed && previous.resetKey !== this.props.resetKey) {
      this.setState({ failed: false })
    }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <div role="alert" className="mx-auto flex min-h-dvh max-w-md flex-col justify-center p-4">
        <EmptyState
          icon={TriangleAlert}
          title="Có lỗi xảy ra"
          description="Màn hình này gặp sự cố. Dữ liệu của bạn vẫn an toàn. Hãy thử lại hoặc quay về trang chủ."
          action={
            <div className="flex flex-col gap-2">
              <Button onClick={() => this.setState({ failed: false })}>Thử lại</Button>
              <Button variant="outline" onClick={() => window.location.assign('/')}>
                Về trang chủ
              </Button>
            </div>
          }
        />
      </div>
    )
  }
}
