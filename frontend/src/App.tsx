import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, Route, Routes } from 'react-router'
import RegisterPage from './pages/RegisterPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'

import './App.css'

const features = [
  'Receitas e despesas em um só lugar',
  'Carteiras pessoais e compartilhadas',
  'Uma visão clara da sua vida financeira',
]

function BrandLogo() {
  return (
    <div className="brand-logo" aria-label="FinLM">
      <svg
        className="brand-symbol"
        viewBox="0 0 40 40"
        fill="none"
        aria-hidden="true"
      >
        <rect width="40" height="40" rx="11" fill="#208566" />
        <path
          d="M11 27V20M19 27V14M27 27V18"
          stroke="white"
          strokeWidth="3"
          strokeLinecap="round"
        />
        <path
          d="M10 15L18 10L25 13L31 8"
          stroke="white"
          strokeWidth="2.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>

      <span className="brand-name">
        Fin<span>LM</span>
      </span>
    </div>
  )
}

function LoginPage() {
  const [showPassword, setShowPassword] = useState(false)

  useEffect(() => {
    document.title = 'Entrar | FinLM'
  }, [])

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
  }

  return (
    <>
      <div className="login-heading">
        <h1>Entre na sua conta</h1>
        <p>Acesse suas finanças com seu e-mail e senha.</p>
      </div>

      <form className="login-form" onSubmit={handleSubmit}>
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

        <button className="login-button" type="submit">
          <span>Entrar</span>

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
          <Routes>
            <Route
              path="/"
              element={<Navigate to="/login" replace />}
            />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/cadastro" element={<RegisterPage />} />
            <Route
              path="/recuperar-senha"
              element={<ForgotPasswordPage />}
            />
            <Route
              path="*"
              element={<Navigate to="/login" replace />}
            />
          </Routes>
        </div>
      </main>
    </div>
  )
}

export default App
