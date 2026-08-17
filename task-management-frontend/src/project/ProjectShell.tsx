import type { PropsWithChildren, ReactNode } from 'react'
import { AuthFormError } from '../auth/AuthFormError'
import type { AuthDisplayError } from '../auth/authFormErrors'

interface ProjectShellProps extends PropsWithChildren {
  currentPath: string
  currentUserEmail: string | null
  logoutError: AuthDisplayError | null
  onNavigate: (path: string) => void
  onSignOut: () => Promise<void> | void
  signingOut: boolean
  showAdminNavigation: boolean
  toolbar?: ReactNode
}

export function ProjectShell({
  children,
  currentPath,
  currentUserEmail,
  logoutError,
  onNavigate,
  onSignOut,
  signingOut,
  showAdminNavigation,
  toolbar,
}: ProjectShellProps) {
  return (
    <div className="project-app">
      <header className="project-topbar">
        <button
          className="project-brand"
          onClick={() => onNavigate('/projects')}
          type="button"
        >
          <span className="auth-brand-mark" aria-hidden="true">T</span>
          <span>Task Management</span>
        </button>
        <div className="project-account">
          <span className="project-account-email">{currentUserEmail}</span>
          <button
            className="text-action"
            disabled={signingOut}
            onClick={() => void onSignOut()}
            type="button"
          >
            {signingOut ? 'Signing out…' : 'Sign out'}
          </button>
        </div>
      </header>
      <div className="project-layout">
        <aside className="project-sidebar" aria-label="Workspace navigation">
          <nav>
            <button
              className={`sidebar-link${currentPath.startsWith('/projects') ? ' sidebar-link-active' : ''}`}
              onClick={() => onNavigate('/projects')}
              type="button"
            >
              <span aria-hidden="true">⌂</span>
              Projects
            </button>
            <button
              className={`sidebar-link${currentPath.startsWith('/notifications') ? ' sidebar-link-active' : ''}`}
              onClick={() => onNavigate('/notifications')}
              type="button"
            >
              <span aria-hidden="true">●</span>
              Notifications
            </button>
            <button
              className={`sidebar-link${currentPath === '/profile' ? ' sidebar-link-active' : ''}`}
              onClick={() => onNavigate('/profile')}
              type="button"
            >
              <span aria-hidden="true">◉</span>
              My profile
            </button>
            {showAdminNavigation ? (
              <button
                className={`sidebar-link${currentPath.startsWith('/admin') ? ' sidebar-link-active' : ''}`}
                onClick={() => onNavigate('/admin/users')}
                type="button"
              >
                <span aria-hidden="true">◎</span>
                User accounts
              </button>
            ) : null}
          </nav>
          <p>Organize work into focused team spaces.</p>
        </aside>
        <main className="project-main">
          {logoutError ? (
            <div className="project-logout-error">
              <AuthFormError {...logoutError} />
            </div>
          ) : null}
          {toolbar}
          {children}
        </main>
      </div>
    </div>
  )
}
