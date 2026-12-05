import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'

import { getWalletCashFlowTrend, WalletSessionExpiredError, type MonthlyCashFlow, type WalletCashFlowTrend, } from '../services/walletService'

interface WalletTrendPanelProps {
  walletId: number
}

interface MonthlyChartProps {
  months: MonthlyCashFlow[]
  kind: 'movements' | 'balance'
}

type TrendState = | { status: 'loading' } | { status: 'success'; data: WalletCashFlowTrend } | { status: 'error'; message: string }

const MONTH_NAMES = [
  'Jan', 'Fev', 'Mar', 'Abr',
  'Mai', 'Jun', 'Jul', 'Ago',
  'Set', 'Out', 'Nov', 'Dez',
]

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

const axisFormatter = new Intl.NumberFormat('pt-BR', {
  notation: 'compact',
  maximumFractionDigits: 2,
})

function formatCurrency(value: number): string {
  return currencyFormatter.format(value)
}

function MonthlyChart({ months, kind }: MonthlyChartProps) {
  const isBalance = kind === 'balance'
  const values = isBalance ? months.map(month => month.balance) : months.flatMap(month => [
        month.totalIncome,
        month.totalExpense,
      ])

  const minimum = Math.min(0, ...values)
  const maximum = Math.max(0, ...values)
  const range = maximum - minimum || 1
  const rawStep = range / 4
  const magnitude = 10 ** Math.floor(Math.log10(rawStep))
  const step = Math.max(0.01, Math.ceil(rawStep / magnitude) * magnitude,)
  const lower = Math.floor(minimum / step) * step
  const upper = Math.max(
    lower + step,
    Math.ceil(maximum / step) * step,
  )

  const tickCount = Math.round((upper - lower) / step)
  const ticks = Array.from({ length: tickCount + 1 }, (_, index) => lower + index * step,)
  const width = 800
  const height = 280
  const left = 92
  const right = 20
  const top = 18
  const bottom = 38
  const chartWidth = width - left - right
  const chartHeight = height - top - bottom
  const monthWidth = chartWidth / 12

  function getX(index: number): number {
    return left + monthWidth * (index + 0.5)
  }

  function getY(value: number): number {
    return top + ((upper - value) / (upper - lower)) * chartHeight
  }

  const zeroY = getY(0)

  const balancePoints = months
    .map((month, index) => `${getX(index)},${getY(month.balance)}`)
    .join(' ')

  const title = isBalance ? 'Evolução do saldo mensal' : 'Receitas e despesas mensais'

  return (
    <article className="dashboard-chart-card">
      <h3>{title}</h3>

      <div className="dashboard-chart-legend">
        {isBalance ? (
          <span>
            <i className="chart-color chart-color--balance" />
            Saldo mensal
          </span>
        ) : (
          <>
            <span>
              <i className="chart-color chart-color--income" />
              Receitas
            </span>

            <span>
              <i className="chart-color chart-color--expense" />
              Despesas
            </span>
          </>
        )}
      </div>

      <div
        className="dashboard-chart-scroll"
        role="region"
        aria-label={title}
        tabIndex={0}
      >
        <svg
          className="dashboard-monthly-chart"
          viewBox={`0 0 ${width} ${height}`}
          role="img"
          aria-label={title}
        >
          {ticks.map((value, index) => (
            <g key={index}>
              <line
                x1={left}
                y1={getY(value)}
                x2={width - right}
                y2={getY(value)}
                stroke="#e5eaf0"
              />

              <text
                x={left - 12}
                y={getY(value) + 4}
                textAnchor="end"
                className="dashboard-chart-label"
              >
                R$ {axisFormatter.format(value)}
              </text>
            </g>
          ))}

          <line
            x1={left}
            y1={zeroY}
            x2={width - right}
            y2={zeroY}
            stroke="#94a3b8"
            strokeDasharray="4 4"
          />

          {months.map((month, index) => (
            <g key={month.month}>
              {!isBalance && (
                <>
                  <rect
                    x={getX(index) - 18}
                    y={getY(month.totalIncome)}
                    width={15}
                    height={zeroY - getY(month.totalIncome)}
                    rx={3}
                    fill="#18775b"
                  >
                    <title>
                      {MONTH_NAMES[index]} — Receitas:{' '}
                      {formatCurrency(month.totalIncome)}
                    </title>
                  </rect>

                  <rect
                    x={getX(index) + 3}
                    y={getY(month.totalExpense)}
                    width={15}
                    height={zeroY - getY(month.totalExpense)}
                    rx={3}
                    fill="#c45454"
                  >
                    <title>
                      {MONTH_NAMES[index]} — Despesas:{' '}
                      {formatCurrency(month.totalExpense)}
                    </title>
                  </rect>
                </>
              )}

              <text
                x={getX(index)}
                y={height - 14}
                textAnchor="middle"
                className="dashboard-chart-label"
              >
                {MONTH_NAMES[index]}
              </text>
            </g>
          ))}

          {isBalance && (
            <>
              <polyline
                points={balancePoints}
                fill="none"
                stroke="#2563a6"
                strokeWidth={2.5}
                strokeLinecap="round"
                strokeLinejoin="round"
              />

              {months.map((month, index) => (
                <circle
                  key={month.month}
                  cx={getX(index)}
                  cy={getY(month.balance)}
                  r={4}
                  fill={month.balance < 0 ? '#c45454' : '#2563a6'}
                  stroke="#ffffff"
                  strokeWidth={1.5}
                >
                  <title>
                    {MONTH_NAMES[index]} — Saldo:{' '}
                    {formatCurrency(month.balance)}
                  </title>
                </circle>
              ))}
            </>
          )}
        </svg>
      </div>
    </article>
  )
}

export default function WalletTrendPanel({
  walletId,
}: WalletTrendPanelProps) {
  const [year, setYear] = useState(
    () => new Date().getFullYear(),
  )

  const [draftYear, setDraftYear] = useState(String(year))
  const [yearError, setYearError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<TrendState>({
    status: 'loading',
  })

  const navigate = useNavigate()

  useEffect(() => {
    const controller = new AbortController()

    getWalletCashFlowTrend(walletId, year, controller.signal)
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
          message: error instanceof Error
            ? error.message
            : 'Não foi possível carregar a tendência financeira.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [walletId, year, attempt, navigate])

  function handleRetry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  function handleApplyYear(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    setYearError('')

    const parsedYear = Number(draftYear)

    if (!/^\d{1,4}$/.test(draftYear) || !Number.isInteger(parsedYear) || parsedYear < 1 || parsedYear > 9999) {
      setYearError('Informe um ano válido entre 1 e 9999.')
      return
    }

    setYear(parsedYear)
    handleRetry()
  }

  return (
    <section
      className="dashboard-trend-panel"
      aria-labelledby="dashboard-trend-title"
    >
      <div className="dashboard-trend-heading">
        <div>
          <h2 id="dashboard-trend-title">
            Tendência financeira
          </h2>

          <p>
            Acompanhe suas movimentações ao longo do ano.
          </p>
        </div>

        <form
          className="dashboard-year-form"
          onSubmit={handleApplyYear}
          noValidate
        >
          <div className="form-field">
            <label htmlFor="dashboard-trend-year">
              Ano
            </label>

            <input
              id="dashboard-trend-year"
              type="number"
              min={1}
              max={9999}
              step={1}
              value={draftYear}
              onChange={event => {
                setDraftYear(event.target.value)
                setYearError('')
              }}
              required
            />
          </div>

          <button
            className="dashboard-action-button"
            type="submit"
          >
            Aplicar
          </button>
        </form>
      </div>

      {yearError && (
        <p className="auth-form-error" role="alert">
          {yearError}
        </p>
      )}

      <p className="dashboard-trend-period">
        Período consultado: janeiro a dezembro de {year}.
      </p>

      {state.status === 'loading' && (
        <div className="dashboard-status-panel" role="status">
          <span
            className="dashboard-spinner"
            aria-hidden="true"
          />

          <p>Carregando tendência financeira...</p>
        </div>
      )}

      {state.status === 'error' && (
        <div className="dashboard-status-panel">
          <h2>Não foi possível carregar os gráficos</h2>

          <p role="alert">{state.message}</p>

          <button
            className="dashboard-action-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {state.status === 'success' && (
        <>
          {state.data.months.every(
            month =>
              month.totalIncome === 0 &&
              month.totalExpense === 0,
          ) && (
            <p className="dashboard-trend-empty" role="status">
              Nenhuma movimentação encontrada nesse ano.
            </p>
          )}

          <div className="dashboard-charts-grid">
            <MonthlyChart
              months={state.data.months}
              kind="movements"
            />

            <MonthlyChart
              months={state.data.months}
              kind="balance"
            />
          </div>

          <details className="dashboard-trend-details">
            <summary>Consultar valores mensais</summary>

            <div
              className="dashboard-chart-scroll"
              role="region"
              aria-label="Valores financeiros mensais"
              tabIndex={0}
            >
              <table className="dashboard-trend-table">
                <thead>
                  <tr>
                    <th scope="col">Mês</th>
                    <th scope="col">Receitas</th>
                    <th scope="col">Despesas</th>
                    <th scope="col">Saldo mensal</th>
                  </tr>
                </thead>

                <tbody>
                  {state.data.months.map(month => (
                    <tr key={month.month}>
                      <th scope="row">
                        {MONTH_NAMES[month.month - 1]}
                      </th>

                      <td>
                        {formatCurrency(month.totalIncome)}
                      </td>

                      <td>
                        {formatCurrency(month.totalExpense)}
                      </td>

                      <td className={
                        month.balance < 0
                          ? 'dashboard-negative-balance'
                          : undefined
                      }>
                        {formatCurrency(month.balance)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </>
      )}
    </section>
  )
}