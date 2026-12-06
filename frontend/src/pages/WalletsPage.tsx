import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'

import { clearSession, getCurrentUser } from '../services/authService'
import WalletMembersPanel from '../components/WalletMembersPanel'
import { createWallet, deleteWallet, updateWallet, listWallets, WalletSessionExpiredError, type Wallet, } from '../services/walletService'


import './WalletsPage.css'

type WalletsStatus = 'loading' | 'success' | 'error'

function formatDate(value: string): string {
  const date = new Date(value)

  if (Number.isNaN(date.getTime())) {
    return 'Data indisponível'
  }

  return new Intl.DateTimeFormat('pt-BR').format(date)
}

function WalletIcon() {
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
      <rect x="3" y="6" width="18" height="14" rx="2" />
      <path d="M3 10H21M7 6V4H18" />
      <path d="M16 15H18" />
    </svg>
  )
}

export default function WalletsPage() {
  const [wallets, setWallets] = useState<Wallet[]>([])
  const [currentUserId, setCurrentUserId] = useState<number | null>(null)
  const [status, setStatus] = useState<WalletsStatus>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [isFormOpen, setIsFormOpen] = useState(false)
  const [walletName, setWalletName] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [formError, setFormError] = useState('')
  const [successMessage, setSuccessMessage] = useState('')
  const [editingWalletId, setEditingWalletId] = useState<number | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<Wallet | null>(null)
  const [membersTarget, setMembersTarget] = useState<Wallet | null>(null)
  const membersTriggerRef = useRef<HTMLButtonElement | null>(null)
  const [deleteError, setDeleteError] = useState('')
  const isEditing = editingWalletId !== null
  const actionsDisabled = isFormOpen || deleteTarget !== null || membersTarget !== null || isSubmitting
  const nameInputRef = useRef<HTMLInputElement>(null)
  const deleteCancelRef = useRef<HTMLButtonElement>(null)
  const submissionControllerRef = useRef<AbortController | null>(null)
  const navigate = useNavigate()

  useEffect(() => {
    document.title = 'Minhas carteiras | FinLM'
  }, [])

  useEffect(() => {
    if (isFormOpen) {
      nameInputRef.current?.focus()
    }
  }, [isFormOpen])

  useEffect(() => {
    if (deleteTarget !== null) {
      deleteCancelRef.current?.focus()
    }
  }, [deleteTarget])

  useEffect(() => {
    if (membersTarget === null) {
      membersTriggerRef.current?.focus()
      membersTriggerRef.current = null
    }
  }, [membersTarget])

  useEffect(() => {
    return () => {
      submissionControllerRef.current?.abort()
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()

    Promise.all([
      listWallets(controller.signal),
      getCurrentUser(controller.signal),
    ])
      .then(([data, currentUser]) => {
        if (controller.signal.aborted) {
          return
        }

        if (!currentUser) {
          throw new WalletSessionExpiredError()
        }

        setCurrentUserId(currentUser.id)
        setWallets(data)
        setStatus('success')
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

        setErrorMessage(error instanceof Error ? error.message : 'Não foi possível carregar suas carteiras.',)

        setStatus('error')
      })

    return () => {
      controller.abort()
    }
  }, [attempt, navigate])

  function isWalletOwner(wallet: Wallet): boolean {
    return currentUserId !== null && wallet.ownerId === currentUserId
  }

  function handleRetry() {
    setErrorMessage('')
    setStatus('loading')
    setAttempt(value => value + 1)
  }

  function handleOpenMembers(
    wallet: Wallet,
    trigger: HTMLButtonElement,
  ) {
    if (actionsDisabled || submissionControllerRef.current) {
      return
    }

    membersTriggerRef.current = trigger

    setSuccessMessage('')
    setMembersTarget(wallet)
  }

  function handleCloseMembers() {
    setMembersTarget(null)
  }

  function handleOpenCreateForm() {
    if (actionsDisabled || submissionControllerRef.current) {
      return
    }

    setEditingWalletId(null)
    setWalletName('')
    setFormError('')
    setSuccessMessage('')
    setIsFormOpen(true)
  }

  function handleOpenEditForm(wallet: Wallet) {
    if (!isWalletOwner(wallet) || actionsDisabled || submissionControllerRef.current) {
      return
    }

    setEditingWalletId(wallet.id)
    setWalletName(wallet.name)
    setFormError('')
    setSuccessMessage('')
    setIsFormOpen(true)
  }

  function handleCancelWalletForm() {
    if (submissionControllerRef.current) {
      return
    }

    setEditingWalletId(null)
    setWalletName('')
    setFormError('')
    setIsFormOpen(false)
  }

  async function handleSaveWallet(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()

    if (submissionControllerRef.current) {
      return
    }

    if (editingWalletId !== null && !wallets.some(wallet => wallet.id === editingWalletId && isWalletOwner(wallet),)) {
      setFormError('Somente o proprietário pode editar esta carteira.',)

      return
    }

    const name = walletName.trim()

    setFormError('')
    setSuccessMessage('')

    if (!name) {
      setFormError('O nome da carteira é obrigatório.')
      nameInputRef.current?.focus()
      return
    }

    if (name.length > 100) {
      setFormError('O nome da carteira deve ter no máximo 100 caracteres.')
      return
    }

    const controller = new AbortController()

    submissionControllerRef.current = controller
    setIsSubmitting(true)

    try {
      if (editingWalletId !== null) {
        await updateWallet(editingWalletId, name, controller.signal,)
      } else {
        await createWallet(name, controller.signal,)
      }

      if (controller.signal.aborted) {
        return
      }

      setSuccessMessage(isEditing ? 'Carteira atualizada com sucesso!' : 'Carteira criada com sucesso!',)
      setEditingWalletId(null)
      setWalletName('')
      setIsFormOpen(false)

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

      setFormError(error instanceof Error ? error.message : isEditing ? 'Não foi possível atualizar a carteira.' : 'Não foi possível criar a carteira.',)
    } finally {
      submissionControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  function handleOpenDeleteConfirmation(wallet: Wallet) {
    if (!isWalletOwner(wallet) || actionsDisabled || submissionControllerRef.current) {
      return
    }

    setDeleteTarget(wallet)
    setDeleteError('')
    setSuccessMessage('')
  }

  function handleCancelDelete() {
    if (submissionControllerRef.current) {
      return
    }

    if (deleteError) {
      handleRetry()
    }

    setDeleteTarget(null)
    setDeleteError('')
  }

  async function handleDeleteWallet() {
    if (!deleteTarget || !isWalletOwner(deleteTarget) || submissionControllerRef.current) {
      return
    }

    setDeleteError('')
    setSuccessMessage('')

    const controller = new AbortController()

    submissionControllerRef.current = controller
    setIsSubmitting(true)

    try {
      await deleteWallet(deleteTarget.id, controller.signal,)

      if (controller.signal.aborted) {
        return
      }

      setDeleteTarget(null)
      setSuccessMessage('Carteira excluída com sucesso!')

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

      setDeleteError(error instanceof Error ? error.message : 'Não foi possível excluir a carteira.',)
    } finally {
      submissionControllerRef.current = null

      if (!controller.signal.aborted) {
        setIsSubmitting(false)
      }
    }
  }

  return (
    <div className="wallets-page">
      <div className="dashboard-heading">
        <div>
          <h1>Minhas carteiras</h1>

          <p>
            Acompanhe suas carteiras pessoais e compartilhadas.
          </p>
        </div>

        {status === 'success' && wallets.length > 0 && !actionsDisabled && (
            <button
              className="wallets-primary-button"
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

              <span>Nova carteira</span>
            </button>
          )}

      </div>

      {successMessage && (
        <p className="auth-form-success wallets-success" role="status">
          {successMessage}
        </p>
      )}

      {membersTarget && (
        <WalletMembersPanel
          key={membersTarget.id}
          wallet={membersTarget}
          onClose={handleCloseMembers}
        />
      )}

      {deleteTarget && (
        <section
          className="wallet-create-panel wallet-delete-panel"
          aria-labelledby="wallet-delete-title"
          aria-busy={isSubmitting}
        >
          <div className="wallet-delete-icon">
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M3 6H21" />
              <path d="M8 6V4H16V6" />
              <path d="M5 6L6 20H18L19 6" />
              <path d="M10 10V16M14 10V16" />
            </svg>
          </div>

          <div className="wallet-create-heading">
            <h2 id="wallet-delete-title">
              Excluir carteira?
            </h2>

            <p>
              Tem certeza de que deseja excluir a carteira{' '}
              <strong>{deleteTarget.name}</strong>?
              Essa ação não poderá ser desfeita.
            </p>
          </div>

          <p className="wallet-delete-warning">
            Carteiras que possuem transações não podem ser excluídas.
            Exclua as transações vinculadas antes, caso realmente
            deseje remover a carteira.
          </p>

          <p className="wallet-delete-hint">
            Se a carteira for compartilhada, seus membros
            também perderão o acesso a ela.
          </p>

          {deleteError && (
            <p className="auth-form-error" role="alert">
              {deleteError}
            </p>
          )}

          <div className="wallet-form-actions">
            <button
              ref={deleteCancelRef}
              className="wallets-secondary-button"
              type="button"
              disabled={isSubmitting}
              onClick={handleCancelDelete}
            >
              Cancelar
            </button>

            <button
              className="wallets-primary-button wallets-danger-button"
              type="button"
              disabled={isSubmitting}
              onClick={handleDeleteWallet}
            >
              {isSubmitting
                ? 'Excluindo carteira...'
                : 'Excluir carteira'}
            </button>
          </div>
        </section>
      )}

      {isFormOpen && (
        <section
          className="wallet-create-panel"
          aria-labelledby="wallet-create-title"
        >
          <div className="wallet-create-heading">
            <h2 id="wallet-create-title">
              {isEditing ? 'Editar carteira' : 'Criar carteira'}
            </h2>

            <p>
              {isEditing? 'Atualize o nome da carteira selecionada.' : 'Organize suas finanças em uma nova carteira.'}
            </p>
          </div>

          <form
            className="wallet-create-form"
            onSubmit={handleSaveWallet}
            aria-busy={isSubmitting}
          >
            <div className="form-field">
              <label htmlFor="wallet-name">Nome da carteira</label>

              <input
                ref={nameInputRef}
                id="wallet-name"
                name="name"
                type="text"
                placeholder="Ex.: Finanças pessoais"
                value={walletName}
                maxLength={100}
                disabled={isSubmitting}
                required
                aria-describedby="wallet-name-hint"
                onChange={event => {
                  setWalletName(event.target.value)
                  setFormError('')
                }}
              />

              <p className="wallet-input-hint" id="wallet-name-hint">
                Até 100 caracteres.
              </p>
            </div>

            {formError && (
              <p className="auth-form-error" role="alert">
                {formError}
              </p>
            )}

            <div className="wallet-form-actions">
              <button
                className="wallets-secondary-button"
                type="button"
                disabled={isSubmitting}
                onClick={handleCancelWalletForm}
              >
                Cancelar
              </button>

              <button
                className="wallets-primary-button"
                type="submit"
                disabled={isSubmitting}
              >
                {isEditing ? isSubmitting ? 'Salvando alterações...' : 'Salvar alterações' : isSubmitting ? 'Criando carteira...' : 'Criar carteira'}
              </button>
            </div>
          </form>
        </section>
      )}

      {status === 'loading' && (
        <div className="wallets-state" role="status">
          <span
            className="wallets-spinner"
            aria-hidden="true"
          />

          <p>Carregando suas carteiras...</p>
        </div>
      )}

      {status === 'error' && (
        <div className="wallets-state">
          <h2>Não foi possível carregar suas carteiras</h2>

          <p role="alert">{errorMessage}</p>

          <button
            className="wallets-retry-button"
            type="button"
            onClick={handleRetry}
          >
            Tentar novamente
          </button>
        </div>
      )}

      {status === 'success' && wallets.length === 0 && !actionsDisabled && (
          <div className="wallets-state">
            <span className="wallets-empty-icon">
              <WalletIcon />
            </span>

            <h2>Nenhuma carteira encontrada</h2>

            <p>
              Crie sua primeira carteira para começar
              a organizar suas finanças.
            </p>

            <button
              className="wallets-primary-button"
              type="button"
              onClick={handleOpenCreateForm}
            >
              Criar minha primeira carteira
            </button>
          </div>
        )}

      {status === 'success' && wallets.length > 0 && (
        <>
          <p className="wallets-count">
            {wallets.length === 1
              ? '1 carteira encontrada'
              : `${wallets.length} carteiras encontradas`}
          </p>

          <section
            className="wallets-grid"
            aria-label="Carteiras disponíveis"
          >
            {wallets.map(wallet => (
              <article
                key={wallet.id}
                className="wallet-card"
              >
                <span className="wallet-card-icon">
                  <WalletIcon />
                </span>

                <div className="wallet-card-information">
                  <h2>{wallet.name}</h2>

                  <p>
                    {isWalletOwner(wallet) ? 'Sua carteira' : 'Compartilhada com você'}
                  </p>

                  <p>
                    Criada em {formatDate(wallet.createdAt)}
                  </p>
                </div>

                <div className="wallet-card-actions">
                  <button
                    className="wallets-secondary-button wallet-card-action-button"
                    type="button"
                    disabled={actionsDisabled}
                    aria-label={`Consultar membros da carteira: ${wallet.name}`}
                    onClick={event => handleOpenMembers(
                      wallet,
                      event.currentTarget,
                    )}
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

                      <path d="M17 3A4 4 0 0 1 17 11" />

                      <path d="M22 21V18A6 6 0 0 0 18 12.5" />
                    </svg>

                    <span>Membros</span>
                  </button>

                  {isWalletOwner(wallet) && (
                    <>
                      <button
                        className="wallets-secondary-button wallet-card-action-button"
                        type="button"
                        disabled={actionsDisabled}
                        aria-label={`Editar carteira: ${wallet.name}`}
                        onClick={() => handleOpenEditForm(wallet)}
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
                        <span>Editar</span>
                      </button>
                      <button
                        className="wallets-secondary-button wallet-card-action-button wallet-card-action-button--danger"
                        type="button"
                        disabled={actionsDisabled}
                        aria-label={`Excluir carteira: ${wallet.name}`}
                        onClick={() => handleOpenDeleteConfirmation(wallet)}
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
                          <path d="M3 6H21" />
                          <path d="M8 6V4H16V6" />
                          <path d="M5 6L6 20H18L19 6" />
                          <path d="M10 10V16M14 10V16" />
                        </svg>

                        <span>Excluir</span>
                      </button>
                    </>
                  )}
                </div>
              </article>
            ))}
          </section>
        </>
      )}
    </div>
  )
}