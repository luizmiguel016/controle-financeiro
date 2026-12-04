import { useEffect, useState, type ReactNode, } from 'react'

import { Navigate } from 'react-router'
import { checkSession } from '../services/authService'

type SessionStatus = | 'checking' | 'authorized' | 'unauthorized' | 'error' 

interface ProtectedRouteProps {
  children: ReactNode
}

export default function ProtectedRoute({
  children,
}: ProtectedRouteProps) {
  const [status, setStatus] =
    useState<SessionStatus>('checking')

  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()

    checkSession(controller.signal)
      .then(isValid => {
        if (!controller.signal.aborted) {
          setStatus(
            isValid ? 'authorized' : 'unauthorized',
          )
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setStatus('error')
        }
      })

    return () => {
      controller.abort()
    }
  }, [attempt])

  if (status === 'checking') {
    return (
      <main className="session-state" role="status">
        <p>Verificando sua sessão...</p>
      </main>
    )
  }

  if (status === 'unauthorized') {
    return <Navigate to="/login" replace />
  }

  if (status === 'error') {
    return (
      <main className="session-state">
        <div className="session-state-content">
          <h1>Não foi possível verificar sua sessão</h1>

          <p>
            Verifique sua conexão e tente novamente.
          </p>

          <button
            className="login-button"
            type="button"
            onClick={() => {
              setStatus('checking')
              setAttempt(value => value + 1)
            }}
          >
            Tentar novamente
          </button>
        </div>
      </main>
    )
  }

  return <>{children}</>
}
