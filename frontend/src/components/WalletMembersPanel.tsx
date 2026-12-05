import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { clearSession, getCurrentUser } from '../services/authService'
import { WalletSessionExpiredError, type Wallet, } from '../services/walletService'
import { listWalletMembers,  addWalletMember, type WalletMember,type WalletRole,  type AssignableWalletRole,} from '../services/walletMemberService'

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

  const canInviteMembers =  state.status === 'success' && state.currentUserId === wallet.ownerId && state.members.some(member =>
      member.userId === state.currentUserId &&
      member.role === 'OWNER',
    )

  async function handleAddMember(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault()

    if (!canInviteMembers || submissionControllerRef.current) {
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

      {canInviteMembers && (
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
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  )
}