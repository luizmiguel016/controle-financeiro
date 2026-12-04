import { getAccessToken } from './authService'

const API_BASE_URL = '/api/v1/categories'

export type TransactionType = 'INCOME' | 'EXPENSE'

export interface Category {
  id: number
  name: string
  type: TransactionType
  userId: number
}

export class CategorySessionExpiredError extends Error {
  constructor() {
    super('Sua sessão expirou. Entre novamente.')
    this.name = 'CategorySessionExpiredError'
  }
}

function isCategory(value: unknown): value is Category {
  return (typeof value === 'object' && value !== null &&
    'id' in value && typeof value.id === 'number' &&
    'name' in value && typeof value.name === 'string' &&
    'type' in value && (value.type === 'INCOME' || value.type === 'EXPENSE') &&
    'userId' in value && typeof value.userId === 'number'
  )
}

export async function listCategories(
  signal?: AbortSignal,
): Promise<Category[]> {
  const token = getAccessToken()

  if (!token) {
    throw new CategorySessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(API_BASE_URL, {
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
    throw new CategorySessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para acessar suas categorias.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar suas categorias.')
  }

  const data: unknown = await response.json()

  if (!Array.isArray(data) || !data.every(isCategory)) {
    throw new Error('O servidor retornou uma resposta inválida.')
  }

  return data
}

export async function createCategory(
  name: string,
  type: TransactionType,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new CategorySessionExpiredError()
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
        type,
      }),
      signal,
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new CategorySessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Você não possui permissão para criar uma categoria.')
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response.json().catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    throw new Error('Verifique os dados informados.')
  }

  if (response.status !== 201) {
    throw new Error('Não foi possível criar a categoria. Tente novamente.')
  }
}

export async function updateCategory(
  categoryId: number,
  name: string,
  type: TransactionType,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new CategorySessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(`${API_BASE_URL}/${categoryId}`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        name: name.trim(),
        type,
      }),
      signal,
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new CategorySessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Categoria indisponível ou sem permissão de acesso.')
  }

  if (response.status === 400 || response.status === 409 || response.status === 422) {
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

  if (response.status !== 200) {
    throw new Error('Não foi possível atualizar a categoria. Tente novamente.')
  }
}

export async function deleteCategory(
  categoryId: number,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new CategorySessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(`${API_BASE_URL}/${categoryId}`, {
      method: 'DELETE',
      headers: {
        Authorization: `Bearer ${token}`,
      },
      signal,
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.')
  }

  if (response.status === 401) {
    throw new CategorySessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Categoria indisponível ou sem permissão de acesso.')
  }

  if (response.status === 409 || response.status === 422) {
    const errorBody: unknown = await response.json().catch(() => null)

    if (
      typeof errorBody === 'object' &&
      errorBody !== null &&
      'message' in errorBody &&
      typeof errorBody.message === 'string'
    ) {
      throw new Error(errorBody.message)
    }

    throw new Error('Não foi possível excluir a categoria devido às regras de negócio.')
  }

  if (response.status !== 204) {
    throw new Error('Não foi possível excluir a categoria. Tente novamente.')
  }
}