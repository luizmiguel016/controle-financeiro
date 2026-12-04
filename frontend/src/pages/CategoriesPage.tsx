import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'
import { createCategory, listCategories, CategorySessionExpiredError, type Category, type TransactionType, } from '../services/categoryService'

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

  const [isCreateFormOpen, setIsCreateFormOpen] = useState(false)
  const [categoryName, setCategoryName] = useState('')
  const [categoryType, setCategoryType] = useState<TransactionType | ''>('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [createError, setCreateError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')

  const nameInputRef = useRef<HTMLInputElement>(null)
  const creationControllerRef = useRef<AbortController | null>(null)

  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Categorias | FinLM'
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

  function handleOpenCreateForm() {
  setCategoryName('')
  setCategoryType('')
  setCreateError('')
  setSuccessMessage('')
  setIsCreateFormOpen(true)
}

function handleCancelCreateForm() {
  if (creationControllerRef.current) {
    return
  }

  setCategoryName('')
  setCategoryType('')
  setCreateError('')
  setIsCreateFormOpen(false)
}

async function handleCreateCategory(event: FormEvent<HTMLFormElement>) {
  event.preventDefault()

  if (creationControllerRef.current) {
    return
  }

  const name = categoryName.trim()

  setCreateError('')
  setSuccessMessage('')

  if (!name) {
    setCreateError('O nome da categoria é obrigatório.')
    nameInputRef.current?.focus()
    return
  }

  if (name.length > 80) {
    setCreateError('O nome da categoria deve ter no máximo 80 caracteres.')
    return
  }

  if (categoryType !== 'INCOME' && categoryType !== 'EXPENSE') {
    setCreateError('Selecione o tipo da categoria.')
    return
  }

  const controller = new AbortController()

  creationControllerRef.current = controller
  setIsSubmitting(true)

  try {
    await createCategory(name, categoryType, controller.signal)

    if (controller.signal.aborted) {
      return
    }

    setCategoryName('')
    setCategoryType('')
    setIsCreateFormOpen(false)
    setSuccessMessage('Categoria criada com sucesso!')

    handleRetry()
  } catch (error: unknown) {
    if (controller.signal.aborted) {
      return
    }

    if (error instanceof CategorySessionExpiredError) {
      clearSession()
      navigate('/login', { replace: true })
      return
    }

    setCreateError(error instanceof Error ? error.message : 'Não foi possível criar a categoria.', )
  } finally {
    creationControllerRef.current = null

    if (!controller.signal.aborted) {
      setIsSubmitting(false)
    }
  }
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

        {status === 'success' && !isCreateFormOpen && (
          <button
            className="categories-primary-button"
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

            <span>Nova categoria</span>
          </button>
        )}
      </div>

      {successMessage && (
        <p className="auth-form-success categories-success" role="status">
          {successMessage}
        </p>
      )}

      {isCreateFormOpen && (
        <section
          className="category-create-panel"
          aria-labelledby="category-create-title"
        >
          <div className="category-create-heading">
            <h2 id="category-create-title">Criar categoria</h2>

            <p>
              Classifique suas movimentações financeiras.
            </p>
          </div>

          <form
            className="category-create-form"
            onSubmit={handleCreateCategory}
            aria-busy={isSubmitting}
          >
            <div className="form-field">
              <label htmlFor="category-name">
                Nome da categoria
              </label>

              <input
                ref={nameInputRef}
                id="category-name"
                name="name"
                type="text"
                placeholder={
                  categoryType === 'INCOME'
                    ? 'Ex.: Salário'
                    : categoryType === 'EXPENSE'
                      ? 'Ex.: Alimentação'
                      : 'Digite o nome da categoria'
                }
                value={categoryName}
                maxLength={80}
                disabled={isSubmitting}
                required
                aria-describedby="category-name-hint"
                onChange={event => {
                  setCategoryName(event.target.value)
                  setCreateError('')
                }}
              />

              <p className="category-input-hint" id="category-name-hint">
                Até 80 caracteres.
              </p>
            </div>

            <fieldset
              className="category-type-field"
              disabled={isSubmitting}
            >
              <legend>Tipo de categoria</legend>

              <div className="category-type-options">
                <label className="category-type-option category-type-option--income">
                  <input
                    type="radio"
                    name="type"
                    value="INCOME"
                    checked={categoryType === 'INCOME'}
                    onChange={() => {
                      setCategoryType('INCOME')
                      setCreateError('')
                    }}
                    required
                  />

                  <span className="category-type-content">
                    <CategoryIcon type="INCOME" />
                    <span>Receita</span>
                  </span>
                </label>

                <label className="category-type-option category-type-option--expense">
                  <input
                    type="radio"
                    name="type"
                    value="EXPENSE"
                    checked={categoryType === 'EXPENSE'}
                    onChange={() => {
                      setCategoryType('EXPENSE')
                      setCreateError('')
                    }}
                    required
                  />

                  <span className="category-type-content">
                    <CategoryIcon type="EXPENSE" />
                    <span>Despesa</span>
                  </span>
                </label>
              </div>
            </fieldset>

            {createError && (
              <p className="auth-form-error" role="alert">
                {createError}
              </p>
            )}

            <div className="category-form-actions">
              <button
                className="categories-secondary-button"
                type="button"
                disabled={isSubmitting}
                onClick={handleCancelCreateForm}
              >
                Cancelar
              </button>

              <button
                className="categories-primary-button"
                type="submit"
                disabled={isSubmitting}
              >
                {isSubmitting ? 'Criando categoria...' : 'Criar categoria'}
              </button>
            </div>
          </form>
        </section>
      )}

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