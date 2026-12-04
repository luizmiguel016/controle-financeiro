import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'
import { createWallet, listWallets, WalletSessionExpiredError, type Wallet, } from '../services/walletService'


import './WalletsPage.css'

type WalletsStatus = 'loading' | 'success' | 'error'

function formatDate(value: string): string {
  const date = new Date(value)

  if (Number.isNaN(date.getTime())) {
    return 'Data indisponível'
  }

  return new Intl.DateTimeFormat('pt-BR').format(date)
}

function WalletIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <rect x="3" y="6" width="18" height="14" rx="2" />
      <path d="M3 10H21M7 6V4H18" />
      <path d="M16 15H18" />
    </svg>
  )
}

export default function WalletsPage() {
  const [wallets, setWallets] = useState<Wallet[]>([])
  const [status, setStatus] = useState<WalletsStatus>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)

  const [isCreateFormOpen, setIsCreateFormOpen] = useState(false)
  const [walletName, setWalletName] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [createError, setCreateError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')

  const nameInputRef = useRef<HTMLInputElement>(null)
  const creationControllerRef = useRef<AbortController | null>(null)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Minhas carteiras | FinLM'
  }, [])

  useEffect(() => {
    if (isCreateFormOpen) {
      nameInputRef.current?.focus()
    }
  }, [isCreateFormOpen])

  useEffect(() => {
    return () => {
      creationControllerRef.current?.abort()
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    listWallets(controller.signal)
      .then(data => {
        if (controller.signal.aborted) {
          return
        }

        setWallets(data)
        setStatus('success')
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }

        if (error instanceof WalletSessionExpiredError) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setErrorMessage(error instanceof Error ? error.message : 'Não foi possível carregar suas carteiras.',)

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  function handleOpenCreateForm() {
    setWalletName('')
    setCreateError('')
    setSuccessMessage('')
    setIsCreateFormOpen(true)
  }

  function handleCancelCreateForm() {
    if (creationControllerRef.current) {
      return
    }

    setWalletName('')
    setCreateError('')
    setIsCreateFormOpen(false)
  }

  async function handleCreateWallet(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    if (creationControllerRef.current) {
      return
    }

    const name = walletName.trim()

    setCreateError('')
    setSuccessMessage('')

    if (!name) {
      setCreateError('O nome da carteira é obrigatório.')
      nameInputRef.current?.focus()
      return
    }

    if (name.length > 100) {
      setCreateError('O nome da carteira deve ter no máximo 100 caracteres.')
      return
    }

    const controller = new AbortController()

    creationControllerRef.current = controller
    setIsSubmitting(true)

    try {
      await createWallet(name, controller.signal)

      if (controller.signal.aborted) {
        return
      }

      setWalletName('')
      setIsCreateFormOpen(false)
      setSuccessMessage('Carteira criada com sucesso!')

      handleRetry()
    } catch (error: unknown) {
      if (controller.signal.aborted) {
        return
      }

      if (error instanceof WalletSessionExpiredError) {
        clearSession()
        navigate('/login', { replace: true })
        return
      }

      setCreateError(error instanceof Error ? error.message : 'Não foi possível criar a carteira.',)
    } finally {
      creationControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  return (
    <div className="wallets-page">
      <div className="dashboard-heading">
        <div>
          <h1>Minhas carteiras</h1>

          <p>
            Acompanhe suas carteiras pessoais e compartilhadas.
          </p>
        </div>

        {status === 'success' && wallets.length > 0 && !isCreateFormOpen && (
            <button
              className="wallets-primary-button"
              type="button"
              onClick={handleOpenCreateForm}
            >
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                aria-hidden="true"
              >
                <path d="M12 5V19M5 12H19" />
              </svg>

              <span>Nova carteira</span>
            </button>
          )}

      </div>

      {successMessage && (
        <p className="auth-form-success wallets-success" role="status">
          {successMessage}
        </p>
      )}

      {isCreateFormOpen && (
        <section
          className="wallet-create-panel"
          aria-labelledby="wallet-create-title"
        >
          <div className="wallet-create-heading">
            <h2 id="wallet-create-title">Criar carteira</h2>

            <p>
              Organize suas finanças em uma nova carteira.
            </p>
          </div>

          <form
            className="wallet-create-form"
            onSubmit={handleCreateWallet}
            aria-busy={isSubmitting}
          >
            <div className="form-field">
              <label htmlFor="wallet-name">Nome da carteira</label>

              <input
                ref={nameInputRef}
                id="wallet-name"
                name="name"
                type="text"
                placeholder="Ex.: Finanças pessoais"
                value={walletName}
                maxLength={100}
                disabled={isSubmitting}
                required
                aria-describedby="wallet-name-hint"
                onChange={event => {
                  setWalletName(event.target.value)
                  setCreateError('')
                }}
              />

              <p className="wallet-input-hint" id="wallet-name-hint">
                Até 100 caracteres.
              </p>
            </div>

            {createError && (
              <p className="auth-form-error" role="alert">
                {createError}
              </p>
            )}

            <div className="wallet-form-actions">
              <button
                className="wallets-secondary-button"
                type="button"
                disabled={isSubmitting}
                onClick={handleCancelCreateForm}
              >
                Cancelar
              </button>

              <button
                className="wallets-primary-button"
                type="submit"
                disabled={isSubmitting}
              >
                {isSubmitting ? 'Criando carteira...' : 'Criar carteira'}
              </button>
            </div>
          </form>
        </section>
      )}

      {status === 'loading' && (
        <div className="wallets-state" role="status">
          <span
            className="wallets-spinner"
            aria-hidden="true"
          />

          <p>Carregando suas carteiras...</p>
        </div>
      )}

      {status === 'error' && (
        <div className="wallets-state">
          <h2>Não foi possível carregar suas carteiras</h2>

          <p role="alert">{errorMessage}</p>

          <button
            className="wallets-retry-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {status === 'success' && wallets.length === 0 && !isCreateFormOpen && (
          <div className="wallets-state">
            <span className="wallets-empty-icon">
              <WalletIcon />
            </span>

            <h2>Nenhuma carteira encontrada</h2>

            <p>
              Crie sua primeira carteira para começar
              a organizar suas finanças.
            </p>

            <button
              className="wallets-primary-button"
              type="button"
              onClick={handleOpenCreateForm}
            >
              Criar minha primeira carteira
            </button>
          </div>
        )}

      {status === 'success' && wallets.length > 0 && (
        <>
          <p className="wallets-count">
            {wallets.length === 1
              ? '1 carteira encontrada'
              : `${wallets.length} carteiras encontradas`}
          </p>

          <section
            className="wallets-grid"
            aria-label="Carteiras disponíveis"
          >
            {wallets.map(wallet => (
              <article
                key={wallet.id}
                className="wallet-card"
              >
                <span className="wallet-card-icon">
                  <WalletIcon />
                </span>

                <div className="wallet-card-information">
                  <h2>{wallet.name}</h2>

                  <p>
                    Criada em {formatDate(wallet.createdAt)}
                  </p>
                </div>
              </article>
            ))}
          </section>
        </>
      )}
    </div>
  )
}