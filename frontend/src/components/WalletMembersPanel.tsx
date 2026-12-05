import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'

import { clearSession } from '../services/authService'

import { WalletSessionExpiredError, type Wallet, } from '../services/walletService'

import { listWalletMembers, type WalletMember, type WalletRole, } from '../services/walletMemberService'

interface WalletMembersPanelProps {
  wallet: Wallet
  onClose: () => void
}

type MembersState = | { status: 'loading' } | { status: 'success'; members: WalletMember[] } | { status: 'error'; message: string }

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

  const closeButtonRef = useRef<HTMLButtonElement>(null)

  const navigate = useNavigate()

  useEffect(() => {
    closeButtonRef.current?.focus()
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    listWalletMembers(wallet.id, controller.signal)
      .then(members => {
        if (controller.signal.aborted) {
          return
        }

        setState({
          status: 'success',
          members,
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
          onClick={onClose}
        >
          Fechar
        </button>
      </div>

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