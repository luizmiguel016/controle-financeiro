import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'
import { listWallets, WalletSessionExpiredError, type Wallet, } from '../services/walletService'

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

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Minhas carteiras | FinLM'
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

  return (
    <div className="wallets-page">
      <div className="dashboard-heading">
        <div>
          <h1>Minhas carteiras</h1>

          <p>
            Acompanhe suas carteiras pessoais e compartilhadas.
          </p>
        </div>
      </div>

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

      {status === 'success' && wallets.length === 0 && (
        <div className="wallets-state">
          <span className="wallets-empty-icon">
            <WalletIcon />
          </span>

          <h2>Nenhuma carteira encontrada</h2>

          <p>
            Você ainda não possui carteiras pessoais
            ou compartilhadas.
          </p>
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