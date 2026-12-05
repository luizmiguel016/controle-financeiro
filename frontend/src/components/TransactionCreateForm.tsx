import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'

import { clearSession } from '../services/authService'

import type { Category, TransactionType, } from '../services/categoryService'

import { createTransaction, updateTransaction, TransactionSessionExpiredError, type Transaction, type TransactionCreationRequest, } from '../services/transactionService'

interface TransactionCreateFormProps {
  walletId: number
  categories: Category[]
  transaction?: Transaction
  onSaved: () => void
  onCancel: () => void
}

function getTodayDate(): string {
  const today = new Date()

  const year = today.getFullYear()
  const month = String(today.getMonth() + 1).padStart(2, '0')
  const day = String(today.getDate()).padStart(2, '0')

  return `${year}-${month}-${day}`
}

function isValidTransactionDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value) || value < '1000-01-01' || value > '9999-12-31') {
    return false
  }

  const date = new Date(`${value}T00:00:00Z`)

  return (Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value)
}

export default function TransactionCreateForm({
  walletId,
  categories,
  transaction,
  onSaved,
  onCancel,
}: TransactionCreateFormProps) {
  const isEditing = transaction !== undefined
  const [description, setDescription] = useState(transaction?.description ?? '',)

  const [amount, setAmount] = useState(transaction? transaction.amount.toFixed(2).replace('.', ',') : '',)

  const [type, setType] = useState<TransactionType | ''>(transaction?.type ?? '',)

  const [transactionDate, setTransactionDate] = useState(() => 
    transaction?.transactionDate ?? getTodayDate(),
  )

  const [categoryId, setCategoryId] = useState(() => {
    if (!transaction) {
      return ''
    }

    const categoryExists = categories.some(
      category =>
        category.id === transaction.categoryId &&
        category.type === transaction.type,
    )

    return categoryExists ? String(transaction.categoryId) : ''
  })
  const [formError, setFormError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  const descriptionInputRef = useRef<HTMLInputElement>(null)

  const submissionControllerRef = useRef<AbortController | null>(null)

  const navigate = useNavigate()

  useEffect(() => {
    descriptionInputRef.current?.focus()

    return () => {
      submissionControllerRef.current?.abort()
    }
  }, [])

  const availableCategories = categories .filter(category => category.type === type) .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'))

  function handleTypeChange(nextType: TransactionType) {
    setType(nextType)
    setCategoryId('')
    setFormError('')
  }

  function handleCancel() {
    if (submissionControllerRef.current) {
      return
    }

    onCancel()
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    if (submissionControllerRef.current) {
      return
    }

    setFormError('')

    const normalizedDescription = description.trim()
    const normalizedAmount = amount.trim().replace(',', '.')

    if (!normalizedDescription) {
      setFormError('A descrição da transação é obrigatória.')
      descriptionInputRef.current?.focus()
      return
    }

    if (normalizedDescription.length > 255) {
      setFormError('A descrição deve ter no máximo 255 caracteres.')
      return
    }

    if (type !== 'INCOME' && type !== 'EXPENSE') {
      setFormError('Selecione o tipo da transação.')
      return
    }

    if (!normalizedAmount) {
      setFormError('Informe o valor da transação.')
      return
    }

    if (!/^\d{1,13}(\.\d{1,2})?$/.test(normalizedAmount)) {
      setFormError('Informe um valor positivo com até 13 dígitos inteiros e duas casas decimais, sem separador de milhares.',)
      return
    }

    const numericAmount = Number(normalizedAmount)

    if (!Number.isFinite(numericAmount) || numericAmount < 0.01) {
      setFormError('O valor deve ser de no mínimo R$ 0,01.')
      return
    }

    if (!isValidTransactionDate(transactionDate)) {
      setFormError('Informe uma data válida para a transação.')
      return
    }

    const selectedCategory = availableCategories.find(
      category => category.id === Number(categoryId),
    )

    if (!selectedCategory) {
      setFormError('Selecione uma categoria compatível com o tipo da transação.')
      return
    }

    const controller = new AbortController()

    submissionControllerRef.current = controller
    setIsSubmitting(true)

    try {
      const request: TransactionCreationRequest = {
        description: normalizedDescription,
        amount: numericAmount,
        type,
        transactionDate,
        walletId,
        categoryId: selectedCategory.id,
      }

      if (transaction) {
        await updateTransaction(
          transaction.id,
          request,
          controller.signal,
        )
      } else {
        await createTransaction(
          request,
          controller.signal,
        )
      }

      if (controller.signal.aborted) {
        return
      }

      onSaved()
    } catch (error: unknown) {
      if (controller.signal.aborted) {
        return
      }

      if (error instanceof TransactionSessionExpiredError) {
        clearSession()
        navigate('/login', { replace: true })
        return
      }

      setFormError(error instanceof Error ? error.message : isEditing ? 'Não foi possível atualizar a transação.' : 'Não foi possível cadastrar a transação.',)
    } finally {
      submissionControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  return (
    <section
      className="transactions-filter-panel transaction-create-panel"
      aria-labelledby="transaction-create-title"
    >
      <div className="transactions-filter-heading">
        <h2 id="transaction-create-title">
          {isEditing ? 'Editar transação' : 'Nova transação'}
        </h2>

        <p>
          {isEditing? 'Atualize as informações da movimentação selecionada.' : 'Registre uma receita ou despesa na carteira selecionada.'}
        </p>
      </div>

      <form
        className="transactions-filter-form"
        onSubmit={handleSubmit}
        onChange={() => setFormError('')}
        aria-busy={isSubmitting}
        noValidate
      >
        <fieldset
          className="transaction-create-fields"
          disabled={isSubmitting}
        >
          <div className="form-field transaction-create-full-width">
            <label htmlFor="transaction-description">
              Descrição
            </label>

            <input
              ref={descriptionInputRef}
              id="transaction-description"
              type="text"
              placeholder="Ex.: Salário, supermercado ou aluguel"
              maxLength={255}
              value={description}
              onChange={event => setDescription(event.target.value)}
              required
            />
          </div>

          <fieldset className="transactions-filter-type transaction-create-full-width">
            <legend>Tipo de transação</legend>

            <div className="transactions-filter-options transaction-create-type-options">
              <label className="transactions-filter-option">
                <input
                  type="radio"
                  name="transaction-create-type"
                  value="INCOME"
                  checked={type === 'INCOME'}
                  onChange={() => handleTypeChange('INCOME')}
                  required
                />

                <span>Receita</span>
              </label>

              <label className="transactions-filter-option">
                <input
                  type="radio"
                  name="transaction-create-type"
                  value="EXPENSE"
                  checked={type === 'EXPENSE'}
                  onChange={() => handleTypeChange('EXPENSE')}
                  required
                />

                <span>Despesa</span>
              </label>
            </div>
          </fieldset>

          <div className="form-field">
            <label htmlFor="transaction-amount">
              Valor (R$)
            </label>

            <input
              id="transaction-amount"
              type="text"
              inputMode="decimal"
              placeholder="Ex.: 150,00"
              value={amount}
              onChange={event => setAmount(event.target.value)}
              aria-describedby="transaction-amount-hint"
              required
            />

            <p
              className="transactions-filter-hint"
              id="transaction-amount-hint"
            >
              Utilize um valor positivo, sem separador de milhares.
            </p>
          </div>

          <div className="form-field">
            <label htmlFor="transaction-date">
              Data da transação
            </label>

            <input
              id="transaction-date"
              type="date"
              min="1000-01-01"
              max="9999-12-31"
              value={transactionDate}
              onChange={event => setTransactionDate(event.target.value)}
              required
            />
          </div>

          <div className="form-field transaction-create-full-width">
            <label htmlFor="transaction-category">
              Categoria
            </label>

            <select
              id="transaction-category"
              value={categoryId}
              disabled={!type || availableCategories.length === 0}
              onChange={event => setCategoryId(event.target.value)}
              required
            >
              <option value="">
                {!type
                  ? 'Selecione primeiro o tipo da transação'
                  : 'Selecione uma categoria'}
              </option>

              {availableCategories.map(category => (
                <option
                  key={category.id}
                  value={category.id}
                >
                  {category.name}
                </option>
              ))}
            </select>
            {transaction &&
              type === transaction.type &&
              !categoryId &&
              !availableCategories.some(
                category => category.id === transaction.categoryId,
              ) && (
                <p className="transactions-filter-hint">
                  A categoria original não está disponível.
                  Selecione uma categoria compatível para continuar.
                </p>
              )}

            {type && availableCategories.length === 0 && (
              <p className="transactions-filter-hint">
                Você ainda não possui categorias deste tipo.{' '}

                <Link
                  className="transaction-create-category-link"
                  to="/app/categories"
                >
                  Criar categoria
                </Link>
              </p>
            )}
          </div>
        </fieldset>

        {formError && (
          <p className="auth-form-error" role="alert">
            {formError}
          </p>
        )}

        <div className="transactions-filter-actions">
          <button
            className="transactions-pagination-button"
            type="button"
            disabled={isSubmitting}
            onClick={handleCancel}
          >
            Cancelar
          </button>

          <button
            className="transactions-primary-button"
            type="submit"
            disabled={isSubmitting}
          >
            {isEditing
              ? isSubmitting
                ? 'Salvando alterações...'
                : 'Salvar alterações'
              : isSubmitting
                ? 'Cadastrando transação...'
                : 'Cadastrar transação'}
          </button>
        </div>
      </form>
    </section>
  )
}