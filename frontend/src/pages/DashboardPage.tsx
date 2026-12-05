import { useEffect, useState  } from 'react'
import { Link, useNavigate } from 'react-router'
import WalletTrendPanel from '../components/WalletTrendPanel'
import { clearSession } from '../services/authService'
import { listWallets, getWalletSummary, WalletSessionExpiredError, type Wallet, type WalletSummary, } from '../services/walletService'

import './DashboardPage.css'
type MetricKind = 'balance' | 'income' | 'expense'

interface Metric {
  label: string
  kind: MetricKind
}

const metrics: Metric[] = [
  {
    label: 'Saldo total',
    kind: 'balance',
  },
  {
    label: 'Receitas',
    kind: 'income',
  },
  {
    label: 'Despesas',
    kind: 'expense',
  },
]

type DashboardStatus = 'loading' | 'success' | 'error'

type SummaryState = | { status: 'loading' } | { status: 'success'; data: WalletSummary } | { status: 'error'; message: string }

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

function formatCurrency(value: number): string {
  return currencyFormatter.format(value)
}

function getMetricValue(
  summary: WalletSummary,
  kind: MetricKind,
): number {
  switch (kind) {
    case 'balance':
      return summary.balance

    case 'income':
      return summary.totalIncome

    case 'expense':
      return summary.totalExpense
  }
}

function MetricIcon({ kind }: { kind: MetricKind }) {
  if (kind === 'balance') {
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
      {kind === 'income' ? (
        <path d="M17 4V17M17 17H4M17 17L5 5" />
      ) : (
        <path d="M7 20V7M7 7H20M7 7L19 19" />
      )}
    </svg>
  )
}

interface WalletSummaryPanelProps {
  walletId: number
}

function WalletSummaryPanel({
  walletId,
}: WalletSummaryPanelProps) {
  const [state, setState] = useState<SummaryState>({
    status: 'loading',
  })

  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    const controller = new AbortController()

    getWalletSummary(walletId, controller.signal)
      .then(data => {
        if (controller.signal.aborted) {
          return
        }

        setState({
          status: 'success',
          data,
        })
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

        setState({
          status: 'error',
          message: error instanceof Error ? error.message : 'Não foi possível carregar o resumo financeiro.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [walletId, attempt, navigate])

  function handleRetry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  if (state.status === 'loading') {
    return (
      <div className="dashboard-status-panel" role="status">
        <span
          className="dashboard-spinner"
          aria-hidden="true"
        />

        <p>Carregando resumo financeiro...</p>
      </div>
    )
  }

  if (state.status === 'error') {
    return (
      <div className="dashboard-status-panel">
        <h2>Não foi possível carregar o resumo financeiro</h2>

        <p role="alert">{state.message}</p>

        <button
          className="dashboard-action-button"
          type="button"
          onClick={handleRetry}
        >
          Tentar novamente
        </button>
      </div>
    )
  }

  const summary = state.data

  return (
    <section
      className="dashboard-summary"
      aria-label="Resumo financeiro"
    >
      {metrics.map(metric => (
        <article
          key={metric.kind}
          className={`summary-card summary-card--${metric.kind}`}
        >
          <div className="summary-card-top">
            <h2>{metric.label}</h2>

            <span className="summary-card-icon">
              <MetricIcon kind={metric.kind} />
            </span>
          </div>

          <p className="summary-card-value">
            {formatCurrency(getMetricValue(summary, metric.kind))}
          </p>
        </article>
      ))}
    </section>
  )
}

export default function DashboardPage() {
  const [wallets, setWallets] = useState<Wallet[]>([])
  const [selectedWalletId, setSelectedWalletId] = useState<number | null>(null)

  const [status, setStatus] = useState<DashboardStatus>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Visão geral | FinLM'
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

        setErrorMessage(error instanceof TypeError
            ? 'Não foi possível conectar ao servidor.'
            : error instanceof Error
              ? error.message
              : 'Não foi possível carregar suas carteiras.',
        )

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  const selectedWallet =
    wallets.find(wallet => wallet.id === selectedWalletId) ?? wallets[0]

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  return (
    <div className="dashboard-page">
      <div className="dashboard-heading">
        <div>
          <h1>Visão geral</h1>

          <p>
            Acompanhe saldos, receitas e despesas de suas
            carteiras.
          </p>
        </div>
      </div>

      {status === 'loading' && (
        <div className="dashboard-status-panel" role="status">
          <span
            className="dashboard-spinner"
            aria-hidden="true"
          />

          <p>Carregando suas carteiras...</p>
        </div>
      )}

      {status === 'error' && (
        <div className="dashboard-status-panel">
          <h2>Não foi possível carregar suas carteiras</h2>

          <p role="alert">{errorMessage}</p>

          <button
            className="dashboard-action-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {status === 'success' && wallets.length === 0 && (
        <div className="dashboard-status-panel">
          <span className="dashboard-empty-icon">
            <MetricIcon kind="balance" />
          </span>

          <h2>Comece a organizar suas finanças</h2>

          <p>
            Crie sua primeira carteira para acompanhar
            suas receitas, despesas e saldo.
          </p>

          <Link
            className="dashboard-action-button"
            to="/app/wallets"
          >
            Ir para carteiras
          </Link>
        </div>
      )}

      {status === 'success' && selectedWallet && (
        <>
          <div className="dashboard-wallet-filter">
            <div className="dashboard-wallet-field">
              <label htmlFor="dashboard-wallet">
                Carteira selecionada
              </label>

              <select
                id="dashboard-wallet"
                value={selectedWallet.id}
                onChange={event => {
                  setSelectedWalletId(Number(event.target.value))
                }}
                aria-describedby="dashboard-wallet-hint"
              >
                {wallets.map(wallet => (
                  <option key={wallet.id} value={wallet.id}>
                    {wallet.name}
                  </option>
                ))}
              </select>

              <p id="dashboard-wallet-hint">
                Resumo de todas as movimentações da carteira.
              </p>
            </div>
          </div>

          <WalletSummaryPanel
            key={selectedWallet.id}
            walletId={selectedWallet.id}
          />

          <WalletTrendPanel
            key={`trend-${selectedWallet.id}`}
            walletId={selectedWallet.id}
          />
        </>
      )}
    </div>
  )
}