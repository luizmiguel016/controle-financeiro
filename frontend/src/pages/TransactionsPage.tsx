import { useEffect, useRef, useState, type FormEvent  } from 'react'
import { Link, useNavigate } from 'react-router'
import TransactionCreateForm from '../components/TransactionCreateForm'
import { clearSession } from '../services/authService'
import { listWallets, WalletSessionExpiredError, type Wallet, } from '../services/walletService'
import { listCategories, CategorySessionExpiredError, type Category, type TransactionType, } from '../services/categoryService'
import { listTransactions, deleteTransaction, TransactionSessionExpiredError, type PagedTransactions, type TransactionFilters, type Transaction, } from '../services/transactionService'
import { getCurrentWalletRole, type WalletRole, } from '../services/walletMemberService'
import './TransactionsPage.css'

type PageStatus = 'loading' | 'success' | 'error'

type WalletAccessState = | { status: 'loading' } | { status: 'success'; role: WalletRole } | { status: 'error'; message: string }

type TransactionsState = | { status: 'loading' } | { status: 'success'; data: PagedTransactions } | { status: 'error'; message: string }

interface TransactionsPanelProps {
  walletId: number
  categories: Category[]
}

interface TransactionResultsProps extends TransactionsPanelProps {
  filters: TransactionFilters
  onEdit: (transaction: Transaction) => void
  onDelete: (transaction: Transaction) => void
  actionsDisabled: boolean
  canWriteTransactions: boolean
}

interface TransactionActionPanelProps extends TransactionsPanelProps {
  isTransactionActionOpen: boolean
  onTransactionActionChange: (open: boolean) => void
  ownerId: number
}

const walletRoleLabels: Record<WalletRole, string> = {
  OWNER: 'Proprietário',
  EDITOR: 'Editor',
  VIEWER: 'Visualizador',
}

const EMPTY_FILTERS: TransactionFilters = {
  type: '',
  startDate: '',
  endDate: '',
}

const transactionTypeOptions: {
  value: TransactionFilters['type']
  label: string
}[] = [
  {
    value: '',
    label: 'Todas',
  },
  {
    value: 'INCOME',
    label: 'Receitas',
  },
  {
    value: 'EXPENSE',
    label: 'Despesas',
  },
]

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

function formatCurrency(value: number): string {
  return currencyFormatter.format(value)
}

function formatDate(value: string): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return 'Data indisponível'
  }

  const [year, month, day] = value.split('-')

  return `${day}/${month}/${year}`
}

function TransactionIcon({ type }: { type: TransactionType }) {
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
      {type === 'INCOME' ? (
        <path d="M17 4V17M17 17H4M17 17L5 5" />
      ) : (
        <path d="M7 20V7M7 7H20M7 7L19 19" />
      )}
    </svg>
  )
}

function TransactionResults({
  walletId,
  categories,
  filters,
  onEdit,
  onDelete,
  actionsDisabled,
  canWriteTransactions,
}: TransactionResultsProps) {
  const [state, setState] = useState<TransactionsState>({
    status: 'loading',
  })

  const [page, setPage] = useState(0)
  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    const controller = new AbortController()

    listTransactions(walletId, page, filters, controller.signal)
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

        if (error instanceof TransactionSessionExpiredError) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setState({
          status: 'error',
          message: error instanceof Error ? error.message : 'Não foi possível carregar suas transações.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [walletId, page, filters, attempt, navigate])

  function handleRetry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  function handlePageChange(nextPage: number) {
    if (nextPage < 0 || nextPage === page) {
      return
    }

    setState({ status: 'loading' })
    setPage(nextPage)
  }

  if (state.status === 'loading') {
    return (
      <div className="transactions-state" role="status">
        <span
          className="transactions-spinner"
          aria-hidden="true"
        />

        <p>Carregando suas transações...</p>
      </div>
    )
  }

  if (state.status === 'error') {
    return (
      <div className="transactions-state">
        <h2>Não foi possível carregar suas transações</h2>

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

  const data = state.data

  const hasActiveFilters = Boolean(filters.type || filters.startDate || filters.endDate,)

  if (data.content.length === 0) {
    return (
      <div className="transactions-state">
        <span className="transactions-empty-icon">
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.8"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
          >
            <path d="M4 7H20M16 3L20 7L16 11" />
            <path d="M20 17H4M8 13L4 17L8 21" />
          </svg>
        </span>

        <h2>Nenhuma transação encontrada</h2>

        <p>
          {page > 0
            ? 'Não existem mais transações disponíveis nesta página.'
            : hasActiveFilters
              ? 'Nenhuma transação corresponde aos filtros aplicados. Altere ou limpe os filtros para consultar novamente.'
              : 'Esta carteira ainda não possui receitas ou despesas cadastradas.'}
        </p>

        {page > 0 && (
          <button
            className="transactions-primary-button"
            type="button"
            onClick={() => handlePageChange(0)}
          >
            Voltar à primeira página
          </button>
        )}
      </div>
    )
  }

  const categoryNames = new Map(
    categories.map(category => [category.id, category.name]),
  )

  return (
    <section aria-label="Movimentações financeiras">
      <p className="transactions-count">
        {data.totalElements === 1 ? '1 transação encontrada' : `${data.totalElements} transações encontradas`}
      </p>

      <div className="transactions-table-panel">
        <div
          className="transactions-table-scroll"
          role="region"
          aria-label="Tabela de transações"
          tabIndex={0}
        >
          <table className={`transactions-table${ canWriteTransactions ? '' : ' transactions-table--read-only'}`}>
            <thead>
              <tr>
                <th scope="col">Descrição</th>
                <th scope="col">Categoria</th>
                <th scope="col">Data</th>
                <th scope="col">Tipo</th>

                <th
                  scope="col"
                  className="transaction-value-column"
                >
                  Valor
                </th>
                {canWriteTransactions && (
                  <th
                    scope="col"
                    className="transaction-actions-column"
                  >
                    Ações
                  </th>
                )}
              </tr>
            </thead>

            <tbody>
              {data.content.map(transaction => {
                const isIncome = transaction.type === 'INCOME'

                const typeClass = isIncome ? 'income' : 'expense'

                const categoryName = categoryNames.get(transaction.categoryId) ?? `Categoria #${transaction.categoryId}`

                return (
                  <tr key={transaction.id}>
                    <td>
                      <div className="transaction-description">
                        <span
                          className={`transaction-icon transaction-icon--${typeClass}`}
                        >
                          <TransactionIcon type={transaction.type} />
                        </span>

                        <span className="transaction-description-text">
                          {transaction.description}
                        </span>
                      </div>
                    </td>

                    <td className="transaction-category">
                      {categoryName}
                    </td>

                    <td className="transaction-date">
                      {formatDate(transaction.transactionDate)}
                    </td>

                    <td>
                      <span
                        className={`transaction-type transaction-type--${typeClass}`}
                      >
                        {isIncome ? 'Receita' : 'Despesa'}
                      </span>
                    </td>

                    <td
                      className={`transaction-value transaction-value--${typeClass}`}
                    >
                      {isIncome ? '+' : '−'}{' '}
                      {formatCurrency(transaction.amount)}
                    </td>
                    {canWriteTransactions && (
                      <td className="transaction-actions">
                        <button
                          className="transaction-action-button"
                          type="button"
                          disabled={actionsDisabled}
                          aria-label={`Editar transação: ${transaction.description}`}
                          onClick={() => onEdit(transaction)}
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
                            <path d="M12 20H20" />
                            <path d="M16 4L20 8L9 19L4 20L5 15L16 4Z" />
                          </svg>

                          <span>Editar</span>
                        </button>

                        <button
                          className="transaction-action-button transaction-action-button--danger"
                          type="button"
                          disabled={actionsDisabled}
                          aria-label={`Excluir transação: ${transaction.description}`}
                          onClick={() => onDelete(transaction)}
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
                            <path d="M3 6H21" />
                            <path d="M8 6V4H16V6" />
                            <path d="M5 6L6 20H18L19 6" />
                            <path d="M10 10V16M14 10V16" />
                          </svg>

                          <span>Excluir</span>
                        </button>
                      </td>
                    )}
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>

        <div
          className="transactions-pagination"
          aria-label="Paginação de transações"
        >
          <p>
            Página {data.page + 1} de {data.totalPages}
          </p>

          <div className="transactions-pagination-actions">
            <button
              className="transactions-pagination-button"
              type="button"
              disabled={data.page === 0}
              onClick={() => handlePageChange(data.page - 1)}
            >
              Anterior
            </button>

            <button
              className="transactions-pagination-button"
              type="button"
              disabled={data.last}
              onClick={() => handlePageChange(data.page + 1)}
            >
              Próxima
            </button>
          </div>
        </div>
      </div>
    </section>
  )
}

function TransactionsPanel({
  walletId,
  categories,
  isTransactionActionOpen,
  onTransactionActionChange,
  ownerId,
}: TransactionActionPanelProps) {
  const [draftFilters, setDraftFilters] = useState<TransactionFilters>(EMPTY_FILTERS)

  const [appliedQuery, setAppliedQuery] = useState({
    filters: EMPTY_FILTERS,
    revision: 0,
  })

  const [filterError, setFilterError] = useState('')
  const [walletAccess, setWalletAccess] = useState<WalletAccessState>({status: 'loading',})
  const [accessAttempt, setAccessAttempt] = useState(0)
  const [successMessage, setSuccessMessage] = useState('')
  const [editingTransaction, setEditingTransaction] = useState<Transaction | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<Transaction | null>(null)
  const [deleteError, setDeleteError] = useState('')
  const [isDeleting, setIsDeleting] = useState(false)
  const deleteCancelRef = useRef<HTMLButtonElement>(null)
  const deleteControllerRef = useRef<AbortController | null>(null)
  const navigate = useNavigate()
  const appliedFilters = appliedQuery.filters
  const canWriteTransactions = walletAccess.status === 'success' && (walletAccess.role === 'OWNER' || walletAccess.role === 'EDITOR')

  useEffect(() => {
    if (deleteTarget !== null) {
      deleteCancelRef.current?.focus()
    }
  }, [deleteTarget])

  useEffect(() => {
    return () => {
      deleteControllerRef.current?.abort()
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    getCurrentWalletRole(walletId, ownerId, controller.signal,)
      .then(role => {
        if (controller.signal.aborted) {
          return
        }

        setWalletAccess({
          status: 'success',
          role,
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

        setWalletAccess({
          status: 'error',
          message: error instanceof Error ? error.message : 'Não foi possível verificar suas permissões.',
        })
      })

    return () => {
      controller.abort()
    }
  }, [walletId, ownerId, accessAttempt, navigate])

  function handleAccessRetry() {
    setWalletAccess({ status: 'loading' })

    setAccessAttempt(value => value + 1)
  }

  function handleApplyFilters(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    setFilterError('')

    const { startDate, endDate } = draftFilters

    if (Boolean(startDate) !== Boolean(endDate)) {
      setFilterError('Informe a data inicial e a data final.')
      return
    }

    if (startDate && endDate && startDate > endDate) {
      setFilterError('A data inicial não pode ser posterior à data final.')
      return
    }

    setAppliedQuery(previous => ({
      filters: { ...draftFilters },
      revision: previous.revision + 1,
    }))
  }

  function handleClearFilters() {
    setDraftFilters(EMPTY_FILTERS)
    setFilterError('')

    setAppliedQuery(previous => ({
      filters: EMPTY_FILTERS,
      revision: previous.revision + 1,
    }))
  }

  function handleOpenCreateForm() {
    if (!canWriteTransactions || isTransactionActionOpen) {
      return
    }

    setEditingTransaction(null)
    setSuccessMessage('')
    onTransactionActionChange(true)
  }

  function handleOpenEditForm(transaction: Transaction) {
    if (!canWriteTransactions || isTransactionActionOpen) {
      return
    }

    setEditingTransaction(transaction)
    setSuccessMessage('')
    onTransactionActionChange(true)
  }

  function handleCloseTransactionForm() {
    setEditingTransaction(null)
    onTransactionActionChange(false)
  }

  function handleTransactionSaved() {
    setSuccessMessage(editingTransaction ? 'Transação atualizada com sucesso!' : 'Transação cadastrada com sucesso!',)

    handleCloseTransactionForm()

    handleClearFilters()
  }

  function handleOpenDeleteConfirmation(transaction: Transaction) {
    if (!canWriteTransactions || isTransactionActionOpen || deleteControllerRef.current) {
      return
    }

    setEditingTransaction(null)
    setDeleteTarget(transaction)
    setDeleteError('')
    setSuccessMessage('')

    onTransactionActionChange(true)
  }

  function handleCancelDelete() {
    if (deleteControllerRef.current) {
      return
    }

    if (deleteError) {
      setAppliedQuery(previous => ({
        ...previous,
        revision: previous.revision + 1,
      }))
    }

    setDeleteTarget(null)
    setDeleteError('')

    onTransactionActionChange(false)
  }

  async function handleDeleteTransaction() {
    if (!canWriteTransactions || !deleteTarget || deleteControllerRef.current) {
      return
    }

    setDeleteError('')
    setSuccessMessage('')

    const controller = new AbortController()

    deleteControllerRef.current = controller
    setIsDeleting(true)

    try {
      await deleteTransaction(deleteTarget.id, controller.signal,)

      if (controller.signal.aborted) {
        return
      }

      setDeleteTarget(null)
      setSuccessMessage('Transação excluída com sucesso!')

      onTransactionActionChange(false)

      handleClearFilters()
    } catch (error: unknown) {
      if (controller.signal.aborted) {
        return
      }

      if (error instanceof TransactionSessionExpiredError) {
        clearSession()
        navigate('/login', { replace: true })
        return
      }

      setDeleteError(error instanceof Error ? error.message : 'Não foi possível excluir a transação.',)
    } finally {
      deleteControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsDeleting(false)
      }
    }
  }

  return (
    <>
      {walletAccess.status === 'loading' && (
        <div
          className="transactions-permission-panel"
          role="status"
        >
          Verificando suas permissões nesta carteira...
        </div>
      )}

      {walletAccess.status === 'error' && (
        <div className="transactions-permission-panel">
          <p role="alert">
            {walletAccess.message}
            {' '}
            As ações de alteração estão indisponíveis.
          </p>

          <button
            className="transactions-pagination-button"
            type="button"
            onClick={handleAccessRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {walletAccess.status === 'success' && (
        <div className="transactions-permission-panel">
          <p>
            Seu papel nesta carteira:{' '}

            <strong>
              {walletRoleLabels[walletAccess.role]}
            </strong>
          </p>

          {walletAccess.role === 'VIEWER' && (
            <span>
              Seu acesso a esta carteira é somente para consulta.
            </span>
          )}
        </div>
      )}
      {canWriteTransactions && (
        <div className="transactions-create-toolbar">
          <button
            className="transactions-primary-button transactions-create-button"
            type="button"
            disabled={isTransactionActionOpen}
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

            <span>Nova transação</span>
          </button>
        </div>
      )}

      {successMessage && (
        <p
          className="auth-form-success transactions-success"
          role="status"
        >
          {successMessage}
        </p>
      )}

      {canWriteTransactions && deleteTarget && (
        <section
          className="transactions-filter-panel transaction-delete-panel"
          aria-labelledby="transaction-delete-title"
          aria-busy={isDeleting}
        >
          <div className="transaction-delete-icon">
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M3 6H21" />
              <path d="M8 6V4H16V6" />
              <path d="M5 6L6 20H18L19 6" />
              <path d="M10 10V16M14 10V16" />
            </svg>
          </div>

          <div className="transactions-filter-heading">
            <h2 id="transaction-delete-title">
              Excluir transação?
            </h2>

            <p>
              Tem certeza de que deseja excluir esta movimentação?
            </p>
          </div>

          <dl className="transaction-delete-details">
            <div>
              <dt>Descrição</dt>
              <dd>{deleteTarget.description}</dd>
            </div>

            <div>
              <dt>Tipo</dt>
              <dd>
                {deleteTarget.type === 'INCOME' ? 'Receita' : 'Despesa'}
              </dd>
            </div>

            <div>
              <dt>Valor</dt>
              <dd className={`transaction-delete-amount transaction-delete-amount--${
                deleteTarget.type === 'INCOME' ? 'income' : 'expense'
              }`}>
                {deleteTarget.type === 'INCOME' ? '+' : '−'}{' '}
                {formatCurrency(deleteTarget.amount)}
              </dd>
            </div>

            <div>
              <dt>Data</dt>
              <dd>{formatDate(deleteTarget.transactionDate)}</dd>
            </div>
          </dl>

          <p className="transaction-delete-warning">
            Esta ação não poderá ser desfeita.
            O saldo e o resumo financeiro da carteira serão atualizados.
          </p>

          {deleteError && (
            <p className="auth-form-error" role="alert">
              {deleteError}
            </p>
          )}

          <div className="transactions-filter-actions">
            <button
              ref={deleteCancelRef}
              className="transactions-pagination-button"
              type="button"
              disabled={isDeleting}
              onClick={handleCancelDelete}
            >
              Cancelar
            </button>

            <button
              className="transactions-primary-button transaction-delete-button"
              type="button"
              disabled={isDeleting}
              onClick={handleDeleteTransaction}
            >
              {isDeleting ? 'Excluindo transação...' : 'Excluir transação'}
            </button>
          </div>
        </section>
      )}

      {canWriteTransactions && isTransactionActionOpen && !deleteTarget && (
        <TransactionCreateForm
          key={editingTransaction?.id ?? 'create'}
          walletId={walletId}
          categories={categories}
          transaction={editingTransaction ?? undefined}
          onSaved={handleTransactionSaved}
          onCancel={handleCloseTransactionForm}
        />
      )}

      <section
        className="transactions-filter-panel"
        aria-labelledby="transactions-filter-title"
      >
        <div className="transactions-filter-heading">
          <h2 id="transactions-filter-title">
            Filtros
          </h2>

          <p>
            Consulte suas movimentações por tipo e período.
          </p>
        </div>

        <form
          className="transactions-filter-form"
          onSubmit={handleApplyFilters}
        >
          <fieldset className="transactions-filter-type">
            <legend>Tipo de movimentação</legend>

            <div className="transactions-filter-options">
              {transactionTypeOptions.map(option => (
                <label
                  key={option.value}
                  className="transactions-filter-option"
                >
                  <input
                    type="radio"
                    name="transaction-filter-type"
                    value={option.value}
                    checked={draftFilters.type === option.value}
                    onChange={() => {
                      setDraftFilters(previous => ({
                        ...previous,
                        type: option.value,
                      }))

                      setFilterError('')
                    }}
                  />

                  <span>{option.label}</span>
                </label>
              ))}
            </div>
          </fieldset>

          <div className="transactions-filter-dates">
            <div className="form-field">
              <label htmlFor="transactions-start-date">
                Data inicial
              </label>

              <input
                id="transactions-start-date"
                type="date"
                min="0001-01-01"
                max="9999-12-31"
                value={draftFilters.startDate}
                onChange={event => {
                  setDraftFilters(previous => ({
                    ...previous,
                    startDate: event.target.value,
                  }))

                  setFilterError('')
                }}
              />
            </div>

            <div className="form-field">
              <label htmlFor="transactions-end-date">
                Data final
              </label>

              <input
                id="transactions-end-date"
                type="date"
                min="0001-01-01"
                max="9999-12-31"
                value={draftFilters.endDate}
                onChange={event => {
                  setDraftFilters(previous => ({
                    ...previous,
                    endDate: event.target.value,
                  }))

                  setFilterError('')
                }}
              />
            </div>
          </div>

          <p className="transactions-filter-hint">
            Deixe as duas datas vazias para consultar todos os períodos.
          </p>

          {filterError && (
            <p className="auth-form-error" role="alert">
              {filterError}
            </p>
          )}

          <div className="transactions-filter-actions">
            <button
              className="transactions-pagination-button transactions-clear-button"
              type="button"
              onClick={handleClearFilters}
            >
              Limpar filtros
            </button>

            <button
              className="transactions-primary-button"
              type="submit"
            >
              Aplicar filtros
            </button>
          </div>
        </form>
      </section>

      <p className="transactions-applied-filters">
        <strong>Filtros aplicados: </strong>

        {appliedFilters.type === 'INCOME'
          ? 'Receitas'
          : appliedFilters.type === 'EXPENSE'
            ? 'Despesas'
            : 'Todas as movimentações'}

        {' · '}

        {appliedFilters.startDate && appliedFilters.endDate
          ? `${formatDate(appliedFilters.startDate)} até ${formatDate(appliedFilters.endDate)}`
          : 'Todos os períodos'}
      </p>

      <TransactionResults
        key={appliedQuery.revision}
        walletId={walletId}
        categories={categories}
        filters={appliedFilters}
        onEdit={handleOpenEditForm}
        onDelete={handleOpenDeleteConfirmation}
        actionsDisabled={isTransactionActionOpen}
        canWriteTransactions={canWriteTransactions}
      />
    </>
  )
}

export default function TransactionsPage() {
  const [wallets, setWallets] = useState<Wallet[]>([])
  const [categories, setCategories] = useState<Category[]>([])
  const [selectedWalletId, setSelectedWalletId] = useState<number | null>(null)
  const [isTransactionActionOpen, setIsTransactionActionOpen] = useState(false)
  const [status, setStatus] = useState<PageStatus>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Transações | FinLM'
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
              : 'Não foi possível carregar suas carteiras e categorias.',
        )

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  const selectedWallet = wallets.find(wallet => wallet.id === selectedWalletId) ?? wallets[0]

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  return (
    <div className="transactions-page">
      <div className="dashboard-heading">
        <div>
          <h1>Transações</h1>

          <p>
            Acompanhe suas receitas e despesas
            em um só lugar.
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
          <span className="transactions-empty-icon">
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
          </span>

          <h2>Nenhuma carteira encontrada</h2>

          <p>
            Crie sua primeira carteira para começar
            a registrar suas movimentações financeiras.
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
              <label htmlFor="transactions-wallet">
                Carteira selecionada
              </label>

              <select
                id="transactions-wallet"
                value={selectedWallet.id}
                disabled={isTransactionActionOpen}
                onChange={event => {
                  setSelectedWalletId(Number(event.target.value))
                }}
              >
                {wallets.map(wallet => (
                  <option key={wallet.id} value={wallet.id}>
                    {wallet.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <TransactionsPanel
            key={selectedWallet.id}
            walletId={selectedWallet.id}
            categories={categories}
            isTransactionActionOpen={isTransactionActionOpen}
            onTransactionActionChange={setIsTransactionActionOpen}
            ownerId={selectedWallet.ownerId}
          />
        </>
      )}
    </div>
  )
}