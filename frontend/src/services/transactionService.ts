import { getAccessToken } from './authService'
import type { TransactionType } from './categoryService'

const API_BASE_URL = '/api/v1/wallets'
const TRANSACTIONS_API_URL = '/api/v1/transactions'
const PAGE_SIZE = 10

export interface Transaction {
  id: number
  description: string
  amount: number
  type: TransactionType
  transactionDate: string
  walletId: number
  categoryId: number
  createdById: number
  createdAt: string
}

export interface PagedTransactions {
  content: Transaction[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
}

export interface TransactionFilters {
  type: TransactionType | ''
  startDate: string
  endDate: string
}

export interface TransactionCreationRequest {
  description: string
  amount: number
  type: TransactionType
  transactionDate: string
  walletId: number
  categoryId: number
}

export type TransactionUpdateRequest = TransactionCreationRequest

export class TransactionSessionExpiredError extends Error {
  constructor() {
    super('Sua sessão expirou. Entre novamente.')
    this.name = 'TransactionSessionExpiredError'
  }
}

function isTransaction(value: unknown): value is Transaction {
  return (typeof value === 'object' && value !== null && 'id' in value && typeof value.id === 'number' && 'description' in value &&
    typeof value.description === 'string' && 'amount' in value && typeof value.amount === 'number' && Number.isFinite(value.amount) &&
    value.amount > 0 && 'type' in value && (value.type === 'INCOME' || value.type === 'EXPENSE') && 'transactionDate' in value &&
    typeof value.transactionDate === 'string' && 'walletId' in value && typeof value.walletId === 'number' && 'categoryId' in value &&
    typeof value.categoryId === 'number' && 'createdById' in value && typeof value.createdById === 'number' && 'createdAt' in value &&
    typeof value.createdAt === 'string'
  )
}

function isPagedTransactions(value: unknown): value is PagedTransactions {
  return (typeof value === 'object' && value !== null && 'content' in value && Array.isArray(value.content) && 
    value.content.every(isTransaction) && 'page' in value && typeof value.page === 'number' && Number.isSafeInteger(value.page) &&
    value.page >= 0 && 'size' in value && typeof value.size === 'number' && Number.isSafeInteger(value.size) && value.size > 0 &&
    'totalElements' in value && typeof value.totalElements === 'number' && Number.isSafeInteger(value.totalElements) &&
    value.totalElements >= 0 && 'totalPages' in value && typeof value.totalPages === 'number' && 
    Number.isSafeInteger(value.totalPages) && value.totalPages >= 0 && 'last' in value && typeof value.last === 'boolean'
  )
}

export async function listTransactions(
  walletId: number,
  page: number,
  filters: TransactionFilters,
  signal?: AbortSignal,
): Promise<PagedTransactions> {
  const token = getAccessToken()

  if (!token) {
    throw new TransactionSessionExpiredError()
  }

  const params = new URLSearchParams({
    page: String(page),
    size: String(PAGE_SIZE),
    sortBy: 'transactionDate',
    direction: 'DESC',
  })

  if (filters.type) {
    params.set('type', filters.type)
  }

  if (filters.startDate && filters.endDate) {
    params.set('startDate', filters.startDate)
    params.set('endDate', filters.endDate)
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}/transactions?${params.toString()}`,
      {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${token}`,
        },
        cache: 'no-store',
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new TransactionSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão de acesso.')
  }

  if (response.status === 400 || response.status === 422) {
    const errorBody: unknown = await response.json().catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string'
    ) {
      throw new Error(errorBody.message)
    }

    throw new Error('Não foi possível consultar as transações informadas.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar suas transações.')
  }

  const data: unknown = await response.json()

  if (!isPagedTransactions(data) || data.page !== page || data.size !== PAGE_SIZE || 
    data.content.some(transaction => transaction.walletId !== walletId)
  ) {
    throw new Error('O servidor retornou uma resposta inválida.')
  }

  return data
}

export async function listStatementTransactions(
  walletId: number,
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<Transaction[]> {
  const token = getAccessToken()

  if (!token) {
    throw new TransactionSessionExpiredError()
  }

  const params = new URLSearchParams({startDate, endDate,})

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}/transactions?${params.toString()}`,
      {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${token}`,
        },
        cache: 'no-store',
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new TransactionSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão de acesso.')
  }

  if (response.status === 400 || response.status === 422) {
    const errorBody: unknown = await response.json().catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique o período informado.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar o extrato financeiro.')
  }

  const data: unknown = await response.json()

  if (!Array.isArray(data) || !data.every(isTransaction)) {
    throw new Error('O servidor retornou um extrato inválido.')
  }

  const transactions: Transaction[] = data

  if (transactions.some(transaction => transaction.walletId !== walletId || !/^\d{4}-\d{2}-\d{2}$/.test(transaction.transactionDate) ||
      transaction.transactionDate < startDate || transaction.transactionDate > endDate,
    )
  ) {
    throw new Error('O servidor retornou um extrato inválido.')
  }

  return transactions.sort((first, second) =>
    second.transactionDate.localeCompare(first.transactionDate) ||
    second.id - first.id,
  )
}

export async function createTransaction(
  request: TransactionCreationRequest,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new TransactionSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${request.walletId}/transactions`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          ...request,
          description: request.description.trim(),
        }),
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível confirmar o cadastro. Verifique sua conexão e consulte a listagem antes de tentar novamente.',)
  }

  if (response.status === 401) {
    throw new TransactionSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error(
      'Você não possui permissão para criar transações nesta carteira.',
    )
  }

  if (response.status === 404) {
    throw new Error(
      'Carteira ou categoria indisponível.',
    )
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (
      typeof errorBody === 'object' &&
      errorBody !== null &&
      'message' in errorBody &&
      typeof errorBody.message === 'string'
    ) {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique os dados informados.')
  }

  if (response.status !== 201) {
    throw new Error('Não foi possível confirmar o cadastro da transação. Consulte a listagem antes de tentar novamente.',)
  }
}

export async function updateTransaction(
  transactionId: number,
  request: TransactionUpdateRequest,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new TransactionSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${TRANSACTIONS_API_URL}/${transactionId}`,
      {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          ...request,
          description: request.description.trim(),
        }),
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível confirmar a atualização. Verifique sua conexão e consulte a listagem antes de tentar novamente.',)
  }

  if (response.status === 401) {
    throw new TransactionSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para editar esta transação.',)
  }

  if (response.status === 404) {
    throw new Error('Transação, carteira ou categoria indisponível.',)
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (
      typeof errorBody === 'object' &&
      errorBody !== null &&
      'message' in errorBody &&
      typeof errorBody.message === 'string'
    ) {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique os dados informados.')
  }

  if (response.status !== 200) {
    throw new Error('Não foi possível confirmar a atualização da transação. Consulte a listagem antes de tentar novamente.',)
  }
}

export async function deleteTransaction(
  transactionId: number,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new TransactionSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${TRANSACTIONS_API_URL}/${transactionId}`,
      {
        method: 'DELETE',
        headers: {
          Authorization: `Bearer ${token}`,
        },
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível confirmar a exclusão. Verifique sua conexão e consulte a listagem antes de tentar novamente.',)
  }

  if (response.status === 401) {
    throw new TransactionSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para excluir esta transação.',)
  }

  if (response.status === 404) {
    throw new Error('Transação indisponível ou sem permissão de acesso.',)
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    throw new Error('Não foi possível excluir a transação devido às regras de negócio.')
  }

  if (response.status !== 204) {
    throw new Error('Não foi possível confirmar a exclusão da transação. Consulte a listagem antes de tentar novamente.',)
  }
}