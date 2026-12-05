import { getAccessToken } from './authService'
import { WalletSessionExpiredError } from './walletService'

const API_BASE_URL = '/api/v1/wallets'

export type WalletRole = 'OWNER' | 'EDITOR' | 'VIEWER'

export type AssignableWalletRole = Exclude<WalletRole, 'OWNER'>

export interface WalletMemberCreationRequest {
  email: string
  role: AssignableWalletRole
}

export interface WalletMember {
  id: number
  walletId: number
  userId: number
  userName: string
  userEmail: string
  role: WalletRole
  joinedAt: string
}

function isWalletMember(value: unknown): value is WalletMember {
  return (typeof value === 'object' && value !== null && 'id' in value && typeof value.id === 'number' && 'walletId' in value &&
    typeof value.walletId === 'number' && 'userId' in value && typeof value.userId === 'number' && 'userName' in value &&
    typeof value.userName === 'string' && 'userEmail' in value && typeof value.userEmail === 'string' && 'role' in value &&
    (
      value.role === 'OWNER' || value.role === 'EDITOR' || value.role === 'VIEWER' 
    ) &&
    'joinedAt' in value &&
    typeof value.joinedAt === 'string'
  )
}

export async function listWalletMembers(
  walletId: number,
  signal?: AbortSignal,
): Promise<WalletMember[]> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}/members`,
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
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403 || response.status === 404) {
    throw new Error('Carteira indisponível ou sem permissão de acesso.')
  }

  if (!response.ok) {
    throw new Error('Não foi possível carregar os membros da carteira.')
  }

  const data: unknown = await response.json()

  if (!Array.isArray(data) || !data.every(isWalletMember)) {
    throw new Error('O servidor retornou uma resposta inválida.')
  }

  const members: WalletMember[] = data

  if (members.some(member => member.walletId !== walletId)) {
    throw new Error('O servidor retornou membros de uma carteira inválida.')
  }

  const roleOrder: Record<WalletRole, number> = {
    OWNER: 0,
    EDITOR: 1,
    VIEWER: 2,
  }

  return members.sort((first, second) =>
    roleOrder[first.role] - roleOrder[second.role] ||
    first.userName.localeCompare(second.userName, 'pt-BR'),
  )
}

export async function addWalletMember(
  walletId: number,
  request: WalletMemberCreationRequest,
  signal?: AbortSignal,
): Promise<void> {
  const token = getAccessToken()

  if (!token) {
    throw new WalletSessionExpiredError()
  }

  let response: Response

  try {
    response = await fetch(
      `${API_BASE_URL}/${walletId}/members`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          email: request.email.trim().toLowerCase(),
          role: request.role,
        }),
        signal,
      },
    )
  } catch {
    throw new Error('Não foi possível confirmar a adição do membro. Verifique sua conexão e consulte a listagem antes de tentar novamente.',)
  }

  if (response.status === 401) {
    throw new WalletSessionExpiredError()
  }

  if (response.status === 403) {
    throw new Error('Somente o proprietário pode adicionar membros.')
  }

  if (response.status === 409) {
    throw new Error('O usuário já é membro da carteira ou houve um conflito nos dados.')
  }

  if (response.status === 400 || response.status === 404 || response.status === 422) {
    const errorBody: unknown = await response
      .json()
      .catch(() => null)

    if (typeof errorBody === 'object' && errorBody !== null && 'message' in errorBody && typeof errorBody.message === 'string') {
      throw new Error(errorBody.message)
    }

    throw new Error(response.status === 404 ? 'Usuário ou carteira não encontrado.' : 'Verifique os dados informados.',)
  }

  if (response.status !== 201) {
    throw new Error('Não foi possível confirmar a adição do membro. Consulte a listagem antes de tentar novamente.',)
  }
}