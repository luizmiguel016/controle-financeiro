import { useEffect, type FormEvent } from 'react'
import { Link } from 'react-router'

export default function ForgotPasswordPage() {
  useEffect(() => {
    document.title = 'Recuperar senha | FinLM'
  }, [])

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
  }

  return (
    <>
      <div className="login-heading">
        <h1>Recuperar senha</h1>

        <p>
          Informe o e-mail associado à sua conta.
        </p>
      </div>

      <form
        className="login-form"
        onSubmit={handleSubmit}
      >
        <div className="form-field">
          <label htmlFor="recovery-email">E-mail</label>

          <input
            id="recovery-email"
            name="email"
            type="email"
            placeholder="seuemail@exemplo.com"
            autoComplete="email"
            inputMode="email"
            required
            autoFocus
          />
        </div>

        <button className="login-button" type="submit">
          Enviar link de recuperação
        </button>
      </form>

      <p className="auth-switch">
        <Link to="/login">Voltar para o login</Link>
      </p>
    </>
  )
}
