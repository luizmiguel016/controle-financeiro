import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { clearSession } from '../services/authService'
import { listWallets, WalletSessionExpiredError, type Wallet, } from '../services/walletService'
import { listCategories, CategorySessionExpiredError, type Category, } from '../services/categoryService'
import { listStatementTransactions, TransactionSessionExpiredError, type Transaction, } from '../services/transactionService'
import './TransactionsPage.css'
import './FinancialStatementPage.css'

type PageStatus = 'loading' | 'success' | 'error'

interface StatementPeriod {
  startDate: string
  endDate: string
}

interface StatementPanelProps {
  walletId: number
  categories: Category[]
}

interface StatementResultsProps extends StatementPanelProps {
  period: StatementPeriod
}

type StatementState =
  | { status: 'loading' }
  | { status: 'success'; transactions: Transaction[] }
  | { status: 'error'; message: string }

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

function formatCurrency(value: number): string {
  return currencyFormatter.format(value)
}

function formatDate(value: string): string {
  const [year, month, day] = value.split('-')

  return `${day}/${month}/${year}`
}

function formatInputDate(date: Date): string {
  const year = String(date.getFullYear()).padStart(4, '0')
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')

  return `${year}-${month}-${day}`
}

function getCurrentMonthPeriod(): StatementPeriod {
  const today = new Date()

  const firstDay = new Date(
    today.getFullYear(),
    today.getMonth(),
    1,
  )

  const lastDay = new Date(
    today.getFullYear(),
    today.getMonth() + 1,
    0,
  )

  return {
    startDate: formatInputDate(firstDay),
    endDate: formatInputDate(lastDay),
  }
}

function escapeCsvText(value: string): string {
  const safeValue = /^\s*[=+@-]|^[\t\r\n]/.test(value)
    ? `'${value}`
    : value

  return `"${safeValue.replaceAll('"', '""')}"`
}

function downloadStatement(
  walletId: number,
  period: StatementPeriod,
  transactions: Transaction[],
  categoryNames: Map<number, string>,
) {
  const header = 'Data;Descrição;Categoria;Tipo;Valor (BRL)'

  const rows = transactions.map(transaction => {
    const isIncome = transaction.type === 'INCOME'

    const categoryName = categoryNames.get(transaction.categoryId) ?? `Categoria #${transaction.categoryId}`

    const amount = isIncome ? transaction.amount : -transaction.amount

    return [
      formatDate(transaction.transactionDate),
      escapeCsvText(transaction.description),
      escapeCsvText(categoryName),
      isIncome ? 'Receita' : 'Despesa',
      amount.toFixed(2).replace('.', ','),
    ].join(';')
  })

  const content = '\uFEFF' + [header, ...rows].join('\r\n')

  const blob = new Blob([content], {
    type: 'text/csv;charset=utf-8;',
  })

  const url = URL.createObjectURL(blob)

  const link = document.createElement('a')

  link.href = url
  link.download = `finlm-extrato-${walletId}-${period.startDate}-${period.endDate}.csv`

  document.body.appendChild(link)
  link.click()
  link.remove()

  window.setTimeout(() => {
    URL.revokeObjectURL(url)
  }, 1000)
}

function StatementResults({
  walletId,
  categories,
  period,
}: StatementResultsProps) {
  const [state, setState] = useState<StatementState>({
    status: 'loading',
  })

  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    const controller = new AbortController()

    listStatementTransactions(walletId, period.startDate, period.endDate, controller.signal,)
      .then(transactions => {
        if (controller.signal.aborted) {
          return
        }

        setState({
          status: 'success',
          transactions,
        })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }

        if (error instanceof TransactionSessionExpiredError) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setState({
          status: 'error',
          message: error instanceof Error
            ? error.message
            : 'Não foi possível carregar o extrato financeiro.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [walletId, period, attempt, navigate])

  function handleRetry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  if (state.status === 'loading') {
    return (
      <div className="transactions-state" role="status">
        <span
          className="transactions-spinner"
          aria-hidden="true"
        />

        <p>Carregando extrato financeiro...</p>
      </div>
    )
  }

  if (state.status === 'error') {
    return (
      <div className="transactions-state">
        <h2>Não foi possível carregar o extrato</h2>

        <p role="alert">{state.message}</p>

        <button
          className="transactions-primary-button"
          type="button"
          onClick={handleRetry}
        >
          Tentar novamente
        </button>
      </div>
    )
  }

  const transactions = state.transactions

  const categoryNames = new Map(
    categories.map(category => [category.id, category.name]),
  )

  let incomeInCents = 0
  let expenseInCents = 0

  for (const transaction of transactions) {
    const amountInCents = Math.round(transaction.amount * 100)

    if (transaction.type === 'INCOME') {
      incomeInCents += amountInCents
    } else {
      expenseInCents += amountInCents
    }
  }

  const totalIncome = incomeInCents / 100
  const totalExpense = expenseInCents / 100
  const balance = (incomeInCents - expenseInCents) / 100

  return (
    <>
      <section
        className="dashboard-summary statement-summary"
        aria-label="Resumo financeiro do período"
      >
        <article className="summary-card">
          <h2>Receitas do período</h2>

          <p className="summary-card-value statement-income">
            {formatCurrency(totalIncome)}
          </p>
        </article>

        <article className="summary-card">
          <h2>Despesas do período</h2>

          <p className="summary-card-value statement-expense">
            {formatCurrency(totalExpense)}
          </p>
        </article>

        <article className="summary-card summary-card--balance">
          <h2>Saldo do período</h2>

          <p className="summary-card-value">
            {formatCurrency(balance)}
          </p>
        </article>
      </section>

      {transactions.length === 0 ? (
        <div className="transactions-state">
          <h2>Nenhuma movimentação encontrada</h2>

          <p>
            Não existem receitas ou despesas registradas
            nesta carteira durante o período selecionado.
          </p>
        </div>
      ) : (
        <section aria-label="Movimentações do extrato">
          <div className="statement-results-heading">
            <p className="transactions-count">
              {transactions.length === 1 ? '1 movimentação encontrada' : `${transactions.length} movimentações encontradas`}
            </p>

            <button
              className="transactions-pagination-button statement-export-button"
              type="button"
              onClick={() => downloadStatement(
                walletId,
                period,
                transactions,
                categoryNames,
              )}
            >
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.8"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <path d="M12 3V16M7 11L12 16L17 11" />
                <path d="M4 17V21H20V17" />
              </svg>

              Baixar CSV
            </button>
          </div>

          <div className="transactions-table-panel">
            <div
              className="transactions-table-scroll"
              role="region"
              aria-label="Tabela do extrato financeiro"
              tabIndex={0}
            >
              <table className="transactions-table statement-table">
                <thead>
                  <tr>
                    <th scope="col">Data</th>
                    <th scope="col">Descrição</th>
                    <th scope="col">Categoria</th>
                    <th scope="col">Tipo</th>

                    <th
                      scope="col"
                      className="transaction-value-column"
                    >
                      Valor
                    </th>
                  </tr>
                </thead>

                <tbody>
                  {transactions.map(transaction => {
                    const isIncome = transaction.type === 'INCOME'

                    const typeClass = isIncome ? 'income' : 'expense'

                    const categoryName = categoryNames.get(transaction.categoryId) ?? `Categoria #${transaction.categoryId}`

                    return (
                      <tr key={transaction.id}>
                        <td className="transaction-date">
                          {formatDate(transaction.transactionDate)}
                        </td>

                        <td className="transaction-description-text">
                          {transaction.description}
                        </td>

                        <td className="transaction-category">
                          {categoryName}
                        </td>

                        <td>
                          <span className={`transaction-type transaction-type--${typeClass}`}>
                            {isIncome ? 'Receita' : 'Despesa'}
                          </span>
                        </td>

                        <td className={`transaction-value transaction-value--${typeClass}`}>
                          {isIncome ? '+ ' : '- '}

                          {formatCurrency(transaction.amount)}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </section>
      )}
    </>
  )
}

function StatementPanel({
  walletId,
  categories,
}: StatementPanelProps) {
  const [draftPeriod, setDraftPeriod] = useState(
    getCurrentMonthPeriod,
  )

  const [appliedQuery, setAppliedQuery] = useState(() => ({
    period: getCurrentMonthPeriod(),
    revision: 0,
  }))

  const [filterError, setFilterError] = useState('')

  function applyPeriod(period: StatementPeriod) {
    setAppliedQuery(previous => ({
      period: { ...period },
      revision: previous.revision + 1,
    }))
  }

  function handleGenerateStatement(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault()

    setFilterError('')

    const { startDate, endDate } = draftPeriod

    if (!startDate || !endDate) {
      setFilterError('Informe a data inicial e a data final.')
      return
    }

    const datePattern = /^\d{4}-\d{2}-\d{2}$/

    if (!datePattern.test(startDate) || !datePattern.test(endDate) || startDate < '0001-01-01' || endDate > '9999-12-31') {
      setFilterError('Informe datas válidas.')
      return
    }

    if (startDate > endDate) {
      setFilterError('A data inicial não pode ser posterior à data final.')
      return
    }

    applyPeriod(draftPeriod)
  }

  function handleCurrentMonth() {
    const period = getCurrentMonthPeriod()

    setDraftPeriod(period)
    setFilterError('')

    applyPeriod(period)
  }

  return (
    <>
      <section
        className="transactions-filter-panel"
        aria-labelledby="statement-filter-title"
      >
        <div className="transactions-filter-heading">
          <h2 id="statement-filter-title">
            Período do extrato
          </h2>

          <p>
            Selecione o intervalo de datas que deseja consultar.
          </p>
        </div>

        <form
          className="transactions-filter-form"
          onSubmit={handleGenerateStatement}
          noValidate
        >
          <div className="transactions-filter-dates">
            <div className="form-field">
              <label htmlFor="statement-start-date">
                Data inicial
              </label>

              <input
                id="statement-start-date"
                type="date"
                min="0001-01-01"
                max="9999-12-31"
                required
                value={draftPeriod.startDate}
                onChange={event => {
                  setDraftPeriod(previous => ({
                    ...previous,
                    startDate: event.target.value,
                  }))

                  setFilterError('')
                }}
              />
            </div>

            <div className="form-field">
              <label htmlFor="statement-end-date">
                Data final
              </label>

              <input
                id="statement-end-date"
                type="date"
                min="0001-01-01"
                max="9999-12-31"
                required
                value={draftPeriod.endDate}
                onChange={event => {
                  setDraftPeriod(previous => ({
                    ...previous,
                    endDate: event.target.value,
                  }))

                  setFilterError('')
                }}
              />
            </div>
          </div>

          {filterError && (
            <p className="auth-form-error" role="alert">
              {filterError}
            </p>
          )}

          <div className="transactions-filter-actions">
            <button
              className="transactions-pagination-button transactions-clear-button"
              type="button"
              onClick={handleCurrentMonth}
            >
              Mês atual
            </button>

            <button
              className="transactions-primary-button"
              type="submit"
            >
              Gerar extrato
            </button>
          </div>
        </form>
      </section>

      <p className="transactions-applied-filters">
        <strong>Período consultado: </strong>

        {formatDate(appliedQuery.period.startDate)}

        {' até '}

        {formatDate(appliedQuery.period.endDate)}
      </p>

      <StatementResults
        key={appliedQuery.revision}
        walletId={walletId}
        categories={categories}
        period={appliedQuery.period}
      />
    </>
  )
}

export default function FinancialStatementPage() {
  const [wallets, setWallets] = useState<Wallet[]>([])
  const [categories, setCategories] = useState<Category[]>([])

  const [selectedWalletId, setSelectedWalletId] = useState<number | null>(null)

  const [status, setStatus] = useState<PageStatus>('loading')

  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Extrato financeiro | FinLM'
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    Promise.all([
      listWallets(controller.signal),
      listCategories(controller.signal),
    ])
      .then(([walletData, categoryData]) => {
        if (controller.signal.aborted) {
          return
        }

        setWallets(walletData)
        setCategories(categoryData)
        setStatus('success')
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }

        controller.abort()

        if (
          error instanceof WalletSessionExpiredError ||
          error instanceof CategorySessionExpiredError
        ) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setErrorMessage(
          error instanceof TypeError
            ? 'Não foi possível conectar ao servidor.'
            : error instanceof Error
              ? error.message
              : 'Não foi possível carregar os dados do extrato.',
        )

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  const selectedWallet =
    wallets.find(wallet => wallet.id === selectedWalletId)
    ?? wallets[0]

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  return (
    <div className="transactions-page statement-page">
      <div className="dashboard-heading">
        <div>
          <h1>Extrato financeiro</h1>

          <p>
            Consulte suas movimentações e acompanhe
            seus resultados financeiros por período.
          </p>
        </div>
      </div>

      {status === 'loading' && (
        <div className="transactions-state" role="status">
          <span
            className="transactions-spinner"
            aria-hidden="true"
          />

          <p>Carregando suas carteiras e categorias...</p>
        </div>
      )}

      {status === 'error' && (
        <div className="transactions-state">
          <h2>Não foi possível carregar os dados</h2>

          <p role="alert">{errorMessage}</p>

          <button
            className="transactions-primary-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {status === 'success' && wallets.length === 0 && (
        <div className="transactions-state">
          <h2>Nenhuma carteira encontrada</h2>

          <p>
            Crie sua primeira carteira para consultar
            seus extratos financeiros.
          </p>

          <Link
            className="transactions-primary-button"
            to="/app/wallets"
          >
            Ir para carteiras
          </Link>
        </div>
      )}

      {status === 'success' && selectedWallet && (
        <>
          <div className="transactions-wallet-filter">
            <div className="transactions-wallet-field">
              <label htmlFor="statement-wallet">
                Carteira selecionada
              </label>

              <select
                id="statement-wallet"
                value={selectedWallet.id}
                onChange={event => {
                  setSelectedWalletId(
                    Number(event.target.value),
                  )
                }}
              >
                {wallets.map(wallet => (
                  <option
                    key={wallet.id}
                    value={wallet.id}
                  >
                    {wallet.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <StatementPanel
            key={selectedWallet.id}
            walletId={selectedWallet.id}
            categories={categories}
          />
        </>
      )}
    </div>
  )
}