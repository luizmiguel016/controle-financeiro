import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, Outlet, Route, Routes, useNavigate, useLocation, } from 'react-router'

import BrandLogo from './components/BrandLogo'
import AppLayout from './layouts/AppLayout'
import DashboardPage from './pages/DashboardPage'
import WalletsPage from './pages/WalletsPage'
import CategoriesPage from './pages/CategoriesPage'
import TransactionsPage from './pages/TransactionsPage'
import FinancialStatementPage from './pages/FinancialStatementPage'
import RegisterPage from './pages/RegisterPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import ProtectedRoute from './components/ProtectedRoute'

import { login } from './services/authService'

import './App.css'
import './auth.css'

const features = [
  'Receitas e despesas em um só lugar',
  'Carteiras pessoais e compartilhadas',
  'Uma visão clara da sua vida financeira',
]

function AuthLayout() {
  return (
    <div className="auth-page">
      <aside className="brand-panel">
        <div className="brand-panel-content">
          <BrandLogo />

          <div className="brand-presentation">
            <span className="eyebrow">
              CONTROLE FINANCEIRO INTELIGENTE
            </span>

            <h2>
              Seu dinheiro.
              <br />
              <span>Mais clareza.</span>
              <br />
              Mais controle.
            </h2>

            <p className="brand-description">
              Organize suas finanças, acompanhe suas movimentações
              e tome decisões com mais tranquilidade.
            </p>

            <ul className="feature-list">
              {features.map(feature => (
                <li key={feature}>
                  <span className="feature-check" aria-hidden="true">
                    <svg
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="2.5"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    >
                      <path d="M5 12L10 17L19 7" />
                    </svg>
                  </span>

                  {feature}
                </li>
              ))}
            </ul>
          </div>
        </div>

        <div className="brand-decoration" aria-hidden="true">
          <span />
          <span />
          <span />
        </div>
      </aside>

      <main className="login-panel">
        <div className="login-content">
          <div className="mobile-brand">
            <BrandLogo />
          </div>

          <Outlet />
        </div>
      </main>
    </div>
  )
}

function LoginPage() {
  const [showPassword, setShowPassword] = useState(false)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  const navigate = useNavigate()

  const location = useLocation()

  const [registrationSuccess, setRegistrationSuccess] = useState(
    () => location.state?.registrationSuccess === true,
  )

  useEffect(() => {
    document.title = 'Entrar | FinLM'
  }, [])

  async function handleSubmit(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault()

    if (isSubmitting) {
      return
    }

    const formData = new FormData(event.currentTarget)

    const email = String(formData.get('email') ?? '')
    const password = String(formData.get('password') ?? '')

    setRegistrationSuccess(false)
    setFormError(null)
    setIsSubmitting(true)

    try {
      await login(email, password)

      navigate('/app/dashboard', {
        replace: true,
      })
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'Não foi possível entrar na sua conta.',)
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <>
      <div className="login-heading">
        <h1>Entre na sua conta</h1>

        <p>
          Acesse suas finanças com seu e-mail e senha.
        </p>
      </div>

      <form
        className="login-form"
        onSubmit={handleSubmit}
        aria-busy={isSubmitting}
      >
        {registrationSuccess && (
          <p className="auth-form-success" role="status">
            Conta criada com sucesso! Entre com seu e-mail e senha.
          </p>
        )}

        <div className="form-field">
          <label htmlFor="email">E-mail</label>

          <input
            id="email"
            name="email"
            type="email"
            placeholder="seuemail@exemplo.com"
            autoComplete="email"
            inputMode="email"
            required
          />
        </div>

        <div className="form-field">
          <div className="field-label-row">
            <label htmlFor="password">Senha</label>

            <Link
              className="field-link"
              to="/recuperar-senha"
            >
              Esqueci minha senha
            </Link>
          </div>

          <div className="password-control">
            <input
              id="password"
              name="password"
              type={showPassword ? 'text' : 'password'}
              placeholder="Digite sua senha"
              autoComplete="current-password"
              required
            />

            <button
              className="password-toggle"
              type="button"
              onClick={() => setShowPassword(value => !value)}
              aria-label={
                showPassword ? 'Ocultar senha' : 'Mostrar senha'
              }
              aria-pressed={showPassword}
              aria-controls="password"
              title={
                showPassword ? 'Ocultar senha' : 'Mostrar senha'
              }
            >
              {showPassword ? (
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <path d="M3 3L21 21" />
                  <path d="M10.7 5.1A10 10 0 0 1 12 5c5 0 9 7 9 7a15 15 0 0 1-3 3.6" />
                  <path d="M6.1 6.1C3.9 7.6 3 12 3 12s4 7 9 7a8.6 8.6 0 0 0 4-1" />
                  <path d="M10 10a3 3 0 0 0 4 4" />
                </svg>
              ) : (
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
                  <circle cx="12" cy="12" r="3" />
                </svg>
              )}
            </button>
          </div>
        </div>

        {formError && (
          <p className="auth-form-error" role="alert">
            {formError}
          </p>
        )}

        <button
          className="login-button"
          type="submit"
          disabled={isSubmitting}
        >
          <span>
            {isSubmitting ? 'Entrando...' : 'Entrar'}
          </span>

          {!isSubmitting && (
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M5 12H19M13 6L19 12L13 18" />
            </svg>
          )}
        </button>
      </form>

      <p className="auth-switch">
        Não tem uma conta?{' '}
        <Link to="/cadastro">Criar conta</Link>
      </p>
    </>
  )
}

function App() {
  return (
    <Routes>
      <Route element={<AuthLayout />}>
        <Route
          path="/"
          element={<Navigate to="/login" replace />}
        />

        <Route
          path="/login"
          element={<LoginPage />}
        />

        <Route
          path="/cadastro"
          element={<RegisterPage />}
        />

        <Route
          path="/recuperar-senha"
          element={<ForgotPasswordPage />}
        />
      </Route>

      <Route
        path="/app"
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route
          index
          element={<Navigate to="dashboard" replace />}
        />

        <Route
          path="dashboard"
          element={<DashboardPage />}
        />

        <Route
          path="wallets"
          element={<WalletsPage />}
        />

        <Route
          path="categories"
          element={<CategoriesPage />}
        />

        <Route
          path="transactions"
          element={<TransactionsPage />}
        />

        <Route
          path="statement"
          element={<FinancialStatementPage />}
        />
      </Route>

      <Route
        path="*"
        element={<Navigate to="/login" replace />}
      />
    </Routes>
  )
}

export default App