import { useEffect, useRef, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { clearSession } from '../services/authService'

import BrandLogo from '../components/BrandLogo'

import './AppLayout.css'

export default function AppLayout() {
  const [menuOpen, setMenuOpen] = useState(false)

  const navigate = useNavigate()

  const menuButtonRef = useRef<HTMLButtonElement>(null)
  const closeButtonRef = useRef<HTMLButtonElement>(null)
  const sidebarRef = useRef<HTMLElement>(null)

  function closeMenu() {
    setMenuOpen(false)
    menuButtonRef.current?.focus()
  }

  function handleLogout() {
    clearSession()
    setMenuOpen(false)

    navigate('/login', { replace: true })
  }

  useEffect(() => {
    if (!menuOpen) {
      return
    }

    const previousOverflow = document.body.style.overflow

    document.body.style.overflow = 'hidden'
    closeButtonRef.current?.focus()

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault()
        closeMenu()
        return
      }

      if (event.key !== 'Tab') {
        return
      }

      const focusableElements =
        sidebarRef.current?.querySelectorAll<HTMLElement>(
          'a[href], button:not([disabled])',
        )

      if (!focusableElements?.length) {
        return
      }

      const first = focusableElements[0]
      const last = focusableElements[focusableElements.length - 1]

      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (
        !event.shiftKey &&
        document.activeElement === last
      ) {
        event.preventDefault()
        first.focus()
      }
    }

    document.addEventListener('keydown', handleKeyDown)

    return () => {
      document.body.style.overflow = previousOverflow
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [menuOpen])

  return (
    <div className="app-shell">
      <a className="app-skip-link" href="#app-content">
        Pular para o conteúdo
      </a>

      {menuOpen && (
        <button
          className="app-backdrop"
          type="button"
          onClick={closeMenu}
          aria-label="Fechar menu"
          tabIndex={-1}
        />
      )}

      <aside
        ref={sidebarRef}
        id="app-navigation"
        className={`app-sidebar${menuOpen ? ' is-open' : ''}`}
      >
        <div className="app-sidebar-header">
          <NavLink
            to="/app/dashboard"
            className="app-brand-link"
            aria-label="FinLM — visão geral"
            onClick={() => setMenuOpen(false)}
          >
            <BrandLogo />
          </NavLink>

          <button
            ref={closeButtonRef}
            className="app-sidebar-close"
            type="button"
            onClick={closeMenu}
            aria-label="Fechar menu de navegação"
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              aria-hidden="true"
            >
              <path d="M6 6L18 18M18 6L6 18" />
            </svg>
          </button>
        </div>

        <nav
          className="app-navigation"
          aria-label="Navegação principal"
        >
          <NavLink
            to="/app/dashboard"
            end
            className={({ isActive }) =>
              `app-nav-link${isActive ? ' is-active' : ''}`
            }
            onClick={() => setMenuOpen(false)}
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
              <rect x="3" y="3" width="7" height="7" rx="1" />
              <rect x="14" y="3" width="7" height="7" rx="1" />
              <rect x="3" y="14" width="7" height="7" rx="1" />
              <rect x="14" y="14" width="7" height="7" rx="1" />
            </svg>

            <span>Visão geral</span>
          </NavLink>

          <NavLink
            to="/app/wallets"
            className={({ isActive }) =>
              `app-nav-link${isActive ? ' is-active' : ''}`
            }
            onClick={() => setMenuOpen(false)}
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
              <rect x="3" y="6" width="18" height="14" rx="2" />
              <path d="M3 10H21M7 6V4H18" />
              <path d="M16 15H18" />
            </svg>

            <span>Carteiras</span>
          </NavLink>

          <NavLink
            to="/app/transactions"
            className={({ isActive }) =>
              `app-nav-link${isActive ? ' is-active' : ''}`
            }
            onClick={() => setMenuOpen(false)}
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
              <path d="M4 7H20M16 3L20 7L16 11" />
              <path d="M20 17H4M8 13L4 17L8 21" />
            </svg>

            <span>Transações</span>
          </NavLink>

          <NavLink
            to="/app/statement"
            className={({ isActive }) =>
              `app-nav-link${isActive ? ' is-active' : ''}`
            }
            onClick={() => setMenuOpen(false)}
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
              <path d="M14 3H5V21H19V8L14 3Z" />
              <path d="M14 3V8H19" />
              <path d="M8 12H16M8 16H16" />
            </svg>

            <span>Extrato</span>
          </NavLink>

          <NavLink
            to="/app/categories"
            className={({ isActive }) =>
              `app-nav-link${isActive ? ' is-active' : ''}`
            }
            onClick={() => setMenuOpen(false)}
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
              <path d="M3 3H11L21 13L13 21L3 11V3Z" />
              <circle cx="7.5" cy="7.5" r="1" />
            </svg>

            <span>Categorias</span>
          </NavLink>
        </nav>

        <div className="app-sidebar-footer">
          <button
            className="app-nav-link app-logout-button"
            type="button"
            onClick={handleLogout}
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
              <path d="M10 4H4V20H10" />
              <path d="M9 12H21" />
              <path d="M17 8L21 12L17 16" />
            </svg>

            <span>Sair</span>
          </button>
        </div>
      </aside>

      <div className="app-main">
        <header className="app-topbar">
          <div className="app-topbar-leading">
            <button
              ref={menuButtonRef}
              className="app-menu-toggle"
              type="button"
              onClick={() => setMenuOpen(true)}
              aria-label="Abrir menu de navegação"
              aria-expanded={menuOpen}
              aria-controls="app-navigation"
            >
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                aria-hidden="true"
              >
                <path d="M4 6H20M4 12H20M4 18H20" />
              </svg>
            </button>

            <span className="app-topbar-label">
              Controle financeiro
            </span>
          </div>
        </header>

        <main
          id="app-content"
          className="app-content"
          tabIndex={-1}
        >
          <Outlet />
        </main>
      </div>
    </div>
  )
}
