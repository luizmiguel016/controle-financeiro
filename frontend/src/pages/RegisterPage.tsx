import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { register } from '../services/authService'

import './RegisterPage.css'

interface PasswordToggleProps {
  visible: boolean
  inputId: string
  onToggle: () => void
}

function PasswordToggle({
  visible,
  inputId,
  onToggle,
}: PasswordToggleProps) {
  const label = visible ? 'Ocultar senha' : 'Mostrar senha'

  return (
    <button
      className="password-toggle"
      type="button"
      aria-label={label}
      aria-pressed={visible}
      aria-controls={inputId}
      title={label}
      onClick={onToggle}
    >
      {visible ? (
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
  )
}

export default function RegisterPage() {
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmation, setShowConfirmation] = useState(false)

  const [password, setPassword] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [confirmationError, setConfirmationError] = useState('')

  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  const navigate = useNavigate()

  const confirmationRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    document.title = 'Criar conta | FinLM'
  }, [])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    if (isSubmitting) {
      return
    }

    setFormError(null)

    if (password !== confirmation) {
      setConfirmationError('As senhas não coincidem.')
      confirmationRef.current?.focus()
      return
    }

    setConfirmationError('')

    const formData = new FormData(event.currentTarget)

    const name = String(formData.get('name') ?? '')
    const email = String(formData.get('email') ?? '')

    setIsSubmitting(true)

    try {
      await register({
        name,
        email,
        password,
      })

      navigate('/login', {
        replace: true,
        state: {
          registrationSuccess: true,
        },
      })
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'Não foi possível criar sua conta.',)
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <>
      <div className="login-heading">
        <h1>Crie sua conta</h1>
        <p>Comece a organizar suas finanças com o FinLM.</p>
      </div>

      <form
        className="login-form register-form"
        onSubmit={handleSubmit}
        aria-busy={isSubmitting}
      >

        <div className="form-field">
          <label htmlFor="register-name">Nome completo</label>

          <input
            id="register-name"
            name="name"
            type="text"
            placeholder="Seu nome completo"
            autoComplete="name"
            required
          />
        </div>

        <div className="form-field">
          <label htmlFor="register-email">E-mail</label>

          <input
            id="register-email"
            name="email"
            type="email"
            placeholder="seuemail@exemplo.com"
            autoComplete="email"
            inputMode="email"
            required
          />
        </div>

        <div className="form-field">
          <label htmlFor="register-password">Senha</label>

          <div className="password-control">
            <input
              id="register-password"
              name="password"
              type={showPassword ? 'text' : 'password'}
              placeholder="Crie uma senha"
              autoComplete="new-password"
              minLength={6}
              required
              value={password}
              onChange={event => {
                setPassword(event.target.value)
                setConfirmationError('')
              }}
              aria-describedby="password-hint"
            />

            <PasswordToggle
              visible={showPassword}
              inputId="register-password"
              onToggle={() => setShowPassword(value => !value)}
            />
          </div>

          <p className="password-hint" id="password-hint">
            Use pelo menos 6 caracteres.
          </p>
        </div>

        <div className="form-field">
          <label htmlFor="register-confirmation">
            Confirmar senha
          </label>

          <div className="password-control">
            <input
              ref={confirmationRef}
              id="register-confirmation"
              name="confirmPassword"
              type={showConfirmation ? 'text' : 'password'}
              placeholder="Digite a senha novamente"
              autoComplete="new-password"
              required
              value={confirmation}
              onChange={event => {
                setConfirmation(event.target.value)
                setConfirmationError('')
              }}
              aria-invalid={Boolean(confirmationError)}
              aria-describedby={
                confirmationError
                  ? 'confirmation-error'
                  : undefined
              }
            />

            <PasswordToggle
              visible={showConfirmation}
              inputId="register-confirmation"
              onToggle={() =>
                setShowConfirmation(value => !value)
              }
            />
          </div>

          {confirmationError && (
            <p
              className="confirmation-error"
              id="confirmation-error"
              role="alert"
            >
              {confirmationError}
            </p>
          )}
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
          {isSubmitting ? 'Criando conta...' : 'Criar conta'}
        </button>
      </form>

      <p className="auth-switch">
        Já tem uma conta? <Link to="/login">Entrar</Link>
      </p>
    </>
  )
}