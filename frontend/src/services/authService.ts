const API_BASE_URL = '/api/v1/auth'

const TOKEN_KEY = 'finlm:access-token'

interface TokenResponse {
  accessToken: string
  tokenType: string
}

interface RegisterRequest {
  name: string
  email: string
  password: string
}

export function getAccessToken(): string | null {
  return sessionStorage.getItem(TOKEN_KEY)
}

export function clearSession(): void {
  sessionStorage.removeItem(TOKEN_KEY)
}

export async function register(
  request: RegisterRequest,
): Promise<void> {
  let response: Response

  try {
    response = await fetch(`${API_BASE_URL}/register`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        name: request.name.trim(),
        email: request.email.trim(),
        password: request.password,
      }),
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.',)
  }

  if (response.status === 409) {
    throw new Error('Este e-mail já está cadastrado.')
  }

  if (response.status === 400 || response.status === 422) {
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
    throw new Error('Não foi possível criar sua conta. Tente novamente.',)
  }
}

export async function login(
  email: string,
  password: string,
): Promise<void> {
  let response: Response

  try {
    response = await fetch(`${API_BASE_URL}/login`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        email: email.trim(),
        password,
      }),
    })
  } catch {
    throw new Error('Não foi possível conectar ao servidor. Tente novamente.',)
  }

  if (
    response.status === 400 ||
    response.status === 401 ||
    response.status === 403
  ) {
    throw new Error('E-mail ou senha inválidos.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível entrar na sua conta. Tente novamente.',)
  }

  let data: TokenResponse

  try {
    data = (await response.json()) as TokenResponse
  } catch {
    throw new Error('O servidor retornou uma resposta inválida.',)
  }

  if (
    !data ||
    typeof data.accessToken !== 'string' ||
    !data.accessToken ||
    data.tokenType?.toLowerCase() !== 'bearer'
  ) {
    throw new Error('O servidor retornou uma resposta inválida.',)
  }

  sessionStorage.setItem(TOKEN_KEY, data.accessToken)
}

export async function checkSession(
  signal?: AbortSignal,
): Promise<boolean> {
  const token = getAccessToken()

  if (!token) {
    return false
  }

  const response = await fetch(`${API_BASE_URL}/me`, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
    },
    signal,
  })

  if (
    response.status === 401 ||
    response.status === 403
  ) {
    clearSession()
    return false
  }

  if (!response.ok) {
    throw new Error('Não foi possível verificar sua sessão.',)
  }

  return true
}