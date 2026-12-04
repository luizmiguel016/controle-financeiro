import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'
import { listCategories, CategorySessionExpiredError, type Category, type TransactionType, } from '../services/categoryService'

import './CategoriesPage.css'

type CategoriesStatus = 'loading' | 'success' | 'error'

interface CategoryGroupProps {
  title: string
  type: TransactionType
  categories: Category[]
}

function CategoryIcon({ type }: { type: TransactionType }) {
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

function CategoryGroup({
  title,
  type,
  categories,
}: CategoryGroupProps) {
  const groupClass = type === 'INCOME' ? 'income' : 'expense'

  return (
    <section
      className={`category-group category-group--${groupClass}`}
      aria-labelledby={`category-group-${groupClass}`}
    >
      <div className="category-group-header">
        <span className="category-group-icon">
          <CategoryIcon type={type} />
        </span>

        <div>
          <h2 id={`category-group-${groupClass}`}>
            {title}
          </h2>

          <p>
            {categories.length === 1
              ? '1 categoria'
              : `${categories.length} categorias`}
          </p>
        </div>
      </div>

      {categories.length === 0 ? (
        <div className="category-group-empty">
          <p>
            {type === 'INCOME'
              ? 'Nenhuma categoria de receita cadastrada.'
              : 'Nenhuma categoria de despesa cadastrada.'}
          </p>
        </div>
      ) : (
        <ul className="category-list">
          {categories.map(category => (
            <li
              key={category.id}
              className="category-item"
            >
              <span
                className="category-item-indicator"
                aria-hidden="true"
              />

              <span className="category-item-name">
                {category.name}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

export default function CategoriesPage() {
  const [categories, setCategories] = useState<Category[]>([])
  const [status, setStatus] = useState<CategoriesStatus>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Categorias | FinLM'
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    listCategories(controller.signal)
      .then(data => {
        if (controller.signal.aborted) {
          return
        }

        setCategories(data)
        setStatus('success')
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) {
          return
        }

        if (error instanceof CategorySessionExpiredError) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setErrorMessage(
          error instanceof Error
            ? error.message
            : 'Não foi possível carregar suas categorias.',
        )

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  const incomeCategories = categories
    .filter(category => category.type === 'INCOME')
    .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'))

  const expenseCategories = categories
    .filter(category => category.type === 'EXPENSE')
    .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'))

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  return (
    <div className="categories-page">
      <div className="dashboard-heading">
        <div>
          <h1>Categorias</h1>

          <p>
            Organize suas movimentações financeiras
            em categorias de receitas e despesas.
          </p>
        </div>
      </div>

      {status === 'loading' && (
        <div className="categories-state" role="status">
          <span
            className="categories-spinner"
            aria-hidden="true"
          />

          <p>Carregando suas categorias...</p>
        </div>
      )}

      {status === 'error' && (
        <div className="categories-state">
          <h2>Não foi possível carregar suas categorias</h2>

          <p role="alert">{errorMessage}</p>

          <button
            className="categories-retry-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {status === 'success' && (
        <>
          <p className="categories-count">
            {categories.length === 1
              ? '1 categoria cadastrada'
              : `${categories.length} categorias cadastradas`}
          </p>

          <div className="categories-grid">
            <CategoryGroup
              title="Receitas"
              type="INCOME"
              categories={incomeCategories}
            />

            <CategoryGroup
              title="Despesas"
              type="EXPENSE"
              categories={expenseCategories}
            />
          </div>
        </>
      )}
    </div>
  )
}