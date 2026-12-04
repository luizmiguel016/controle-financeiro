import { useEffect } from 'react'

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

export default function DashboardPage() {
  useEffect(() => {
    document.title = 'Visão geral | FinLM'
  }, [])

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

            <p
              className="summary-card-value"
              aria-label={`${metric.label}: valor indisponível`}
            >
              —
            </p>
          </article>
        ))}
      </section>
    </div>
  )
}
