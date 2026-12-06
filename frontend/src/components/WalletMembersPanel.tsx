import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { clearSession, getCurrentUser } from '../services/authService'
import { WalletSessionExpiredError, type Wallet, } from '../services/walletService'
import { listWalletMembers,  addWalletMember, updateWalletMemberRole, removeWalletMember,type WalletMember,type WalletRole,  type AssignableWalletRole,} from '../services/walletMemberService'

interface WalletMembersPanelProps {
  wallet: Wallet
  onClose: () => void
}

type MembersState = 
  | { status: 'loading' }
  | {
      status: 'success'
      members: WalletMember[]
      currentUserId: number
    }
  | { status: 'error'; message: string }

type MemberAction =
  | {
      kind: 'role'
      member: WalletMember
      role: AssignableWalletRole
    }
  | {
      kind: 'remove'
      member: WalletMember
    }

const roleLabels: Record<WalletRole, string> = {
  OWNER: 'Proprietário',
  EDITOR: 'Editor',
  VIEWER: 'Visualizador',
}

function formatDate(value: string): string {
  const date = new Date(value)

  if (Number.isNaN(date.getTime())) {
    return 'Data indisponível'
  }

  return new Intl.DateTimeFormat('pt-BR').format(date)
}

function getInitials(name: string): string {
  return name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map(part => part.charAt(0).toUpperCase())
    .join('')
}

export default function WalletMembersPanel({
  wallet,
  onClose,
}: WalletMembersPanelProps) {
  const [state, setState] = useState<MembersState>({
    status: 'loading',
  })

  const [attempt, setAttempt] = useState(0)
  const [memberEmail, setMemberEmail] = useState('')

  const [memberRole, setMemberRole] = useState<AssignableWalletRole>('VIEWER')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [memberAction, setMemberAction] = useState<MemberAction | null>(null)
  const [actionError, setActionError] = useState('')
  const submissionControllerRef = useRef<AbortController | null>(null)

  const closeButtonRef = useRef<HTMLButtonElement>(null)

  const navigate = useNavigate()

  useEffect(() => {
    closeButtonRef.current?.focus()
    }, [])

  useEffect(() => {
    return () => {
      submissionControllerRef.current?.abort()
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    Promise.all([
      listWalletMembers(wallet.id, controller.signal),
      getCurrentUser(controller.signal),
    ])
      .then(([members, currentUser]) => {
        if (controller.signal.aborted) {
          return
        }

        if (!currentUser) {
          clearSession()
          navigate('/login', { replace: true })
          return
        }

        setState({
          status: 'success',
          members,
          currentUserId: currentUser.id,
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

        setState({status: 'error', message: error instanceof Error ? error.message : 'Não foi possível carregar os membros da carteira.',})
      })

    return () => {
      controller.abort()
    }
  }, [wallet.id, attempt, navigate])

  function handleRetry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  const canManageMembers = state.status === 'success' && state.currentUserId === wallet.ownerId && state.members.some(member =>
    member.userId === state.currentUserId &&
    member.role === 'OWNER',
  )

  async function handleAddMember(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault()

    if (!canManageMembers || memberAction !== null || submissionControllerRef.current ) {
      return
    }

    const email = memberEmail.trim()

    setFormError('')
    setSuccessMessage('')

    if (!email) {
      setFormError('Informe o e-mail do usuário.')
      return
    }

    const controller = new AbortController()

    submissionControllerRef.current = controller
    setIsSubmitting(true)

    try {
      await addWalletMember(
        wallet.id,
        {
          email,
          role: memberRole,
        },
        controller.signal,
      )

      if (controller.signal.aborted) {
        return
      }

      setMemberEmail('')
      setMemberRole('VIEWER')
      setSuccessMessage('Membro adicionado com sucesso!')

      handleRetry()
    } catch (error: unknown) {
      if (controller.signal.aborted) {
        return
      }

      if (error instanceof WalletSessionExpiredError) {
        clearSession()
        navigate('/login', { replace: true })
        return
      }

      setFormError(error instanceof Error ? error.message : 'Não foi possível adicionar o membro.',)
    } finally {
      submissionControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  function handleOpenMemberAction(
    member: WalletMember,
    kind: MemberAction['kind'],
  ) {
    if (
      !canManageMembers ||
      memberAction !== null ||
      submissionControllerRef.current ||
      member.role === 'OWNER' ||
      member.userId === wallet.ownerId
    ) {
      return
    }

    setFormError('')
    setActionError('')
    setSuccessMessage('')

    if (kind === 'role') {
      setMemberAction({
        kind: 'role',
        member,
        role: member.role,
      })
    } else {
      setMemberAction({
        kind: 'remove',
        member,
      })
    }
  }

  function handleCancelMemberAction() {
    if (submissionControllerRef.current) {
      return
    }

    if (actionError) {
      handleRetry()
    }

    setMemberAction(null)
    setActionError('')
  }

  async function handleConfirmMemberAction() {
    if (!canManageMembers || !memberAction || submissionControllerRef.current || memberAction.member.role === 'OWNER' || 
      memberAction.member.userId === wallet.ownerId
    ) {
      return
    }

    if (memberAction.kind === 'role' && memberAction.role === memberAction.member.role ) {
      return
    }

    setActionError('')
    setSuccessMessage('')

    const controller = new AbortController()

    submissionControllerRef.current = controller
    setIsSubmitting(true)

    try {
      if (memberAction.kind === 'role') {
        await updateWalletMemberRole(
          wallet.id,
          memberAction.member.userId,
          memberAction.role,
          controller.signal,
        )
      } else {
        await removeWalletMember(
          wallet.id,
          memberAction.member.userId,
          controller.signal,
        )
      }

      if (controller.signal.aborted) {
        return
      }

      setSuccessMessage(memberAction.kind === 'role' ? 'Papel alterado com sucesso!' : 'Membro removido com sucesso!',)

      setMemberAction(null)

      handleRetry()
    } catch (error: unknown) {
      if (controller.signal.aborted) {
        return
      }

      if (error instanceof WalletSessionExpiredError) {
        clearSession()
        navigate('/login', { replace: true })
        return
      }

      setActionError(error instanceof Error ? error.message : 'Não foi possível concluir a operação.',)
    } finally {
      submissionControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  return (
    <section
      className="wallet-create-panel wallet-members-panel"
      aria-labelledby="wallet-members-title"
    >
      <div className="wallet-members-header">
        <div className="wallet-create-heading">
          <h2 id="wallet-members-title">
            Membros da carteira
          </h2>

          <p>
            Confira quem possui acesso à carteira{' '}
            <strong>{wallet.name}</strong>.
          </p>
        </div>

        <button
          ref={closeButtonRef}
          className="wallets-secondary-button"
          type="button"
          disabled={isSubmitting}
          onClick={onClose}
        >
          Fechar
        </button>
      </div>

      {successMessage && (
        <p
          className="auth-form-success wallets-success"
          role="status"
        >
          {successMessage}
        </p>
      )}

      {canManageMembers && memberAction && (
        <section
          className={`wallet-member-management-panel${
            memberAction.kind === 'remove'
              ? ' wallet-member-management-panel--danger'
              : ''
          }`}
          aria-labelledby="wallet-member-management-title"
          aria-busy={isSubmitting}
        >
          <div className="wallet-create-heading">
            <h2 id="wallet-member-management-title">
              {memberAction.kind === 'role'
                ? 'Alterar papel do membro'
                : 'Remover membro?'}
            </h2>

            <p>
              {memberAction.member.userName}
              {' · '}
              {memberAction.member.userEmail}
            </p>
          </div>

          <p className="wallet-member-current-role">
            Papel atual:{' '}

            <strong>
              {roleLabels[memberAction.member.role]}
            </strong>
          </p>

          {memberAction.kind === 'role' ? (
            <div className="wallet-create-form">
              <div className="wallet-member-invite-fields wallet-member-role-field">
                <div className="form-field">
                  <label htmlFor="wallet-member-new-role">
                    Novo papel
                  </label>

                  <select
                    id="wallet-member-new-role"
                    value={memberAction.role}
                    disabled={isSubmitting}
                    onChange={event => {
                      setMemberAction({
                        ...memberAction,
                        role: event.target.value === 'EDITOR'
                          ? 'EDITOR'
                          : 'VIEWER',
                      })

                      setActionError('')
                    }}
                  >
                    <option value="EDITOR">
                      Editor
                    </option>

                    <option value="VIEWER">
                      Visualizador
                    </option>
                  </select>
                </div>
              </div>

              <p className="wallet-input-hint">
                {memberAction.role === 'EDITOR'
                  ? 'O membro poderá consultar e gerenciar transações.'
                  : 'O membro poderá apenas consultar as informações financeiras.'}
              </p>
            </div>
          ) : (
            <p className="wallet-delete-warning">
              Ao remover este membro, ele perderá o acesso
              a esta carteira e às suas informações financeiras.
              As transações existentes serão preservadas.
            </p>
          )}

          {actionError && (
            <p className="auth-form-error" role="alert">
              {actionError}
            </p>
          )}

          <div className="wallet-form-actions wallet-member-management-confirm">
            <button
              className="wallets-secondary-button"
              type="button"
              disabled={isSubmitting}
              onClick={handleCancelMemberAction}
            >
              Cancelar
            </button>

            <button
              className={`wallets-primary-button${
                memberAction.kind === 'remove'
                  ? ' wallets-danger-button'
                  : ''
              }`}
              type="button"
              disabled={
                isSubmitting ||
                (
                  memberAction.kind === 'role' &&
                  memberAction.role === memberAction.member.role
                )
              }
              onClick={handleConfirmMemberAction}
            >
              {memberAction.kind === 'role'
                ? isSubmitting
                  ? 'Salvando alterações...'
                  : 'Salvar papel'
                : isSubmitting
                  ? 'Removendo membro...'
                  : 'Remover membro'}
            </button>
          </div>
        </section>
      )}

      {canManageMembers && memberAction === null && (
        <section
          className="wallet-member-invite-panel"
          aria-labelledby="wallet-member-invite-title"
        >
          <div className="wallet-create-heading">
            <h2 id="wallet-member-invite-title">
              Adicionar membro
            </h2>

            <p>
              Compartilhe sua carteira com outro usuário cadastrado no FinLM.
            </p>
          </div>

          <form
            className="wallet-create-form"
            onSubmit={handleAddMember}
            aria-busy={isSubmitting}
          >
            <div className="wallet-member-invite-fields">
              <div className="form-field">
                <label htmlFor="wallet-member-email">
                  E-mail do usuário
                </label>

                <input
                  id="wallet-member-email"
                  type="email"
                  placeholder="usuario@exemplo.com"
                  autoComplete="off"
                  value={memberEmail}
                  disabled={isSubmitting}
                  required
                  onChange={event => {
                    setMemberEmail(event.target.value)
                    setFormError('')
                    setSuccessMessage('')
                  }}
                />
              </div>

              <div className="form-field">
                <label htmlFor="wallet-member-role">
                  Papel do membro
                </label>

                <select
                  id="wallet-member-role"
                  value={memberRole}
                  disabled={isSubmitting}
                  onChange={event => {
                    setMemberRole(event.target.value === 'EDITOR' ? 'EDITOR' : 'VIEWER',)

                    setFormError('')
                    setSuccessMessage('')
                  }}
                >
                  <option value="VIEWER">
                    Visualizador
                  </option>

                  <option value="EDITOR">
                    Editor
                  </option>
                </select>
              </div>
            </div>

            <p className="wallet-input-hint">
              {memberRole === 'EDITOR'
                ? 'Editores podem consultar e gerenciar as transações da carteira.'
                : 'Visualizadores podem consultar as informações financeiras da carteira.'}
            </p>

            {formError && (
              <p className="auth-form-error" role="alert">
                {formError}
              </p>
            )}

            <div className="wallet-form-actions">
              <button
                className="wallets-primary-button"
                type="submit"
                disabled={isSubmitting}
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
                  <circle cx="9" cy="7" r="4" />
                  <path d="M2 21V18A6 6 0 0 1 8 12H10A6 6 0 0 1 16 18V21" />
                  <path d="M20 8V16M16 12H24" />
                </svg>

                <span>
                  {isSubmitting
                    ? 'Adicionando membro...'
                    : 'Adicionar membro'}
                </span>
              </button>
            </div>
          </form>
        </section>
      )}

      {state.status === 'loading' && (
        <div className="wallets-state" role="status">
          <span
            className="wallets-spinner"
            aria-hidden="true"
          />

          <p>Carregando membros da carteira...</p>
        </div>
      )}

      {state.status === 'error' && (
        <div className="wallets-state">
          <h2>Não foi possível carregar os membros</h2>

          <p role="alert">{state.message}</p>

          <button
            className="wallets-retry-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {state.status === 'success' && (
        <>
          <p className="wallet-members-count">
            {state.members.length === 1
              ? '1 membro encontrado'
              : `${state.members.length} membros encontrados`}
          </p>

          {state.members.length === 0 ? (
            <div className="wallets-state">
              <h2>Nenhum membro encontrado</h2>

              <p>
                Não foram encontrados membros
                para esta carteira.
              </p>
            </div>
          ) : (
            <ul
              className="wallet-members-list"
              aria-label="Membros da carteira"
            >
              {state.members.map(member => (
                <li
                  key={member.id}
                  className="wallet-member-item"
                >
                  <span
                    className="wallet-member-avatar"
                    aria-hidden="true"
                  >
                    {getInitials(member.userName)}
                  </span>

                  <div className="wallet-member-information">
                    <h3>{member.userName}</h3>

                    <p>{member.userEmail}</p>

                    <span className="wallet-member-joined">
                      Ingressou em {formatDate(member.joinedAt)}
                    </span>
                  </div>

                  <span
                    className={`wallet-member-role wallet-member-role--${member.role.toLowerCase()}`}
                  >
                    {roleLabels[member.role]}
                  </span>

                  {canManageMembers &&
                    member.role !== 'OWNER' &&
                    member.userId !== wallet.ownerId && (
                      <div className="wallet-member-actions">
                        <button
                          className="wallets-secondary-button wallet-card-action-button"
                          type="button"
                          disabled={isSubmitting || memberAction !== null}
                          aria-label={`Alterar papel de ${member.userName}`}
                          onClick={() => handleOpenMemberAction(member, 'role')}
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

                          <span>Alterar papel</span>
                        </button>

                        <button
                          className="wallets-secondary-button wallet-card-action-button wallet-card-action-button--danger"
                          type="button"
                          disabled={isSubmitting || memberAction !== null}
                          aria-label={`Remover ${member.userName} da carteira`}
                          onClick={() => handleOpenMemberAction(member, 'remove')}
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
                            <circle cx="9" cy="7" r="4" />
                            <path d="M2 21V18A6 6 0 0 1 8 12H10A6 6 0 0 1 16 18V21" />
                            <path d="M17 12H23" />
                          </svg>

                          <span>Remover</span>
                        </button>
                      </div>
                    )}
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  )
}