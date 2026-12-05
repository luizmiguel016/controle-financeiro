import { getAccessToken } from './authService'

const API_BASE_URL = '/api/v1/wallets'

export interface Wallet {
  id: number
  name: string
  ownerId: number
  createdAt: string
}

export interface WalletSummary {
  walletId: number
  totalIncome: number
  totalExpense: number
  balance: number
}

export interface MonthlyCashFlow {
  month: number
  totalIncome: number
  totalExpense: number
  balance: number
}

export interface WalletCashFlowTrend {
  walletId: number
  year: number
  months: MonthlyCashFlow[]
}

export class WalletSessionExpiredError extends Error {
  constructor() {
    super('Sua sessão expirou. Entre novamente.')
    this.name = 'WalletSessionExpiredError'
  }
}

function isWallet(value: unknown): value is Wallet {
  return (
    typeof value === 'object' &&
    value !== null &&
    'id' in value &&
    typeof value.id === 'number' &&
    'name' in value &&
    typeof value.name === 'string' &&
    'ownerId' in value &&
    typeof value.ownerId === 'number' &&
    'createdAt' in value &&
    typeof value.createdAt === 'string'
  )
}

export async function listWallets(
  signal?: AbortSignal,
): Promise<Wallet[]> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  const response = await fetch(API_BASE_URL, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
    },
    cache: 'no-store',
    signal,
  })

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para acessar suas carteiras.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar suas carteiras.')
  }

  const data: unknown = await response.json()

  if (!Array.isArray(data) || !data.every(isWallet)) {
    throw new Error('O servidor retornou uma resposta inválida.')
  }

  return data
}

export async function createWallet(
  name: string,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(API_BASE_URL, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        name: name.trim(),
      }),
      signal,
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para criar uma carteira.')
  }

  if (response.status === 400 || response.status === 422) {
    const errorBody: unknown = await response.json().catch(() => null)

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
    throw new Error('Não foi possível criar a carteira. Tente novamente.')
  }
}

export async function getWalletSummary(
  walletId: number,
  signal?: AbortSignal,
): Promise<WalletSummary> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(`${API_BASE_URL}/${walletId}/summary`, {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${token}`,
      },
      cache: 'no-store',
      signal,
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão de acesso.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar o resumo financeiro.')
  }

  const data: unknown = await response.json()

  if (typeof data !== 'object' || data === null || !('walletId' in data) || data.walletId !== walletId || !('totalIncome' in data) || 
    typeof data.totalIncome !== 'number' || !Number.isFinite(data.totalIncome) || !('totalExpense' in data) || 
    typeof data.totalExpense !== 'number' || !Number.isFinite(data.totalExpense) || !('balance' in data) || 
    typeof data.balance !== 'number' || !Number.isFinite(data.balance)
  ) {
    throw new Error('O servidor retornou um resumo financeiro inválido.')
  }

  return {
    walletId: data.walletId,
    totalIncome: data.totalIncome,
    totalExpense: data.totalExpense,
    balance: data.balance,
  }
}

export async function updateWallet(
  walletId: number,
  name: string,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}`,
      {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          name: name.trim(),
        }),
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível confirmar a atualização. Verifique sua conexão e consulte a listagem antes de tentar novamente.',)
  }

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão para editar.',)
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique os dados informados.')
  }

  if (response.status !== 200) {
    throw new Error('Não foi possível confirmar a atualização da carteira. Consulte a listagem antes de tentar novamente.',)
  }
}

export async function deleteWallet(
  walletId: number,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}`,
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
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão para excluir.',)
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    if (response.status === 409) {
      throw new Error('Não é possível excluir uma carteira que possui transações.',)
    }

    throw new Error('Não foi possível excluir a carteira devido às regras de negócio.')
  }

  if (response.status !== 204) {
    throw new Error('Não foi possível confirmar a exclusão da carteira. Consulte a listagem antes de tentar novamente.',)
  }
}

function isMonthlyCashFlow(value: unknown): value is MonthlyCashFlow {
  return (typeof value === 'object' && value !== null && 'month' in value && typeof value.month === 'number' &&
    Number.isInteger(value.month) && value.month >= 1 && value.month <= 12 && 'totalIncome' in value &&
    typeof value.totalIncome === 'number' && Number.isFinite(value.totalIncome) && value.totalIncome >= 0 &&
    'totalExpense' in value && typeof value.totalExpense === 'number' && Number.isFinite(value.totalExpense) &&
    value.totalExpense >= 0 && 'balance' in value && typeof value.balance === 'number' && Number.isFinite(value.balance)
  )
}

export async function getWalletCashFlowTrend(
  walletId: number,
  year: number,
  signal?: AbortSignal,
): Promise<WalletCashFlowTrend> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  const params = new URLSearchParams({
    year: String(year),
  })

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}/summary/trend?${params.toString()}`,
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
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.',)
  }

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão de acesso.',)
  }

  if (response.status === 400 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string'
    ) {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique o ano informado.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar a tendência financeira.',)
  }

  const data: unknown = await response.json().catch(() => null)

  if (typeof data !== 'object' || data === null || !('walletId' in data) || data.walletId !== walletId || !('year' in data) ||
    data.year !== year || !('months' in data) || !Array.isArray(data.months)) {
    throw new Error('O servidor retornou uma resposta inválida.')
  }

  const months: unknown[] = data.months

  if (months.length !== 12 || !months.every(isMonthlyCashFlow) || months.some((month, index) => month.month !== index + 1)) {
    throw new Error('O servidor retornou dados mensais inválidos.',)
  }

  return {
    walletId,
    year,
    months,
  }
}