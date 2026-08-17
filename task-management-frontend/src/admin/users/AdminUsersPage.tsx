import { useCallback, useEffect, useState } from 'react'
import type { SafeUser, SystemRole } from '../../auth/auth.types'
import { ProjectFeedback } from '../../project/ProjectFeedback'
import { adminUsersApi } from '../adminUsersApi'
import { adminErrorMessage } from '../adminUsersErrors'
import type {
  AdminUserAction,
  AdminUserListParams,
  AdminUserPage,
} from '../adminUsers.types'
import { AdminUserDialog } from './AdminUserDialog'
import { UserFilters } from './UserFilters'
import { UserTable } from './UserTable'

interface AdminUsersPageProps {
  currentUser: SafeUser
}

const initialQuery: AdminUserListParams = {
  is_active: true,
  start_at: 0,
  max_results: 20,
  sort_by: 'created_at',
  sort_direction: 'DESC',
}

function UserTableSkeleton() {
  return (
    <div className="admin-table-skeleton" aria-hidden="true">
      {Array.from({ length: 6 }, (_, index) => (
        <div key={index}>
          <span />
          <span />
          <span />
          <span />
        </div>
      ))}
    </div>
  )
}

export function AdminUsersPage({ currentUser }: AdminUsersPageProps) {
  const [query, setQuery] = useState<AdminUserListParams>(initialQuery)
  const [page, setPage] = useState<AdminUserPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [refreshKey, setRefreshKey] = useState(0)
  const [action, setAction] = useState<AdminUserAction | null>(null)
  const [successMessage, setSuccessMessage] = useState<string | null>(null)

  useEffect(() => {
    let active = true

    adminUsersApi.list(query)
      .then((response) => {
        if (active) {
          setPage(response)
        }
      })
      .catch((requestError) => {
        if (active) {
          setError(adminErrorMessage(requestError))
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false)
        }
      })

    return () => {
      active = false
    }
  }, [query, refreshKey])

  const refresh = useCallback(() => {
    setLoading(true)
    setError(null)
    setRefreshKey((value) => value + 1)
  }, [])

  const handleSuccess = (message: string, completedAction: AdminUserAction) => {
    setAction(null)
    setSuccessMessage(message)
    const shouldRemoveFromCurrentView = 'user' in completedAction && (
      (completedAction.type === 'archive' && query.is_active === true)
      || (completedAction.type === 'reactivate' && query.is_active === false)
    )

    if (shouldRemoveFromCurrentView) {
      setPage((current) => current ? {
        ...current,
        items: current.items.filter((user) => user.id !== completedAction.user.id),
        total: Math.max(0, current.total - 1),
      } : current)
    }

    if (shouldRemoveFromCurrentView && page?.items.length === 1 && query.start_at > 0) {
      setLoading(true)
      setError(null)
      setQuery((current) => ({
        ...current,
        start_at: Math.max(0, current.start_at - current.max_results),
      }))
      return
    }

    refresh()
  }

  const applyFilters = (filters: {
    search?: string
    is_active?: boolean
    system_role?: SystemRole
  }) => {
    setSuccessMessage(null)
    setLoading(true)
    setError(null)
    setQuery((current) => ({
      ...current,
      ...filters,
      start_at: 0,
    }))
  }

  const hasFilters = Boolean(query.search || query.is_active !== true || query.system_role)

  return (
    <section className="admin-page" aria-labelledby="admin-users-title">
      <div className="page-heading admin-page-heading">
        <div>
          <p className="page-context">System administration</p>
          <h1 id="admin-users-title">User accounts</h1>
          <p>Manage login access and global roles without changing Project membership.</p>
        </div>
        <div className="admin-heading-actions">
          <button className="secondary-action" disabled={loading} onClick={refresh} type="button">
            Refresh
          </button>
          <button className="primary-action" onClick={() => setAction({ type: 'create' })} type="button">
            <span aria-hidden="true">+</span>
            Create account
          </button>
        </div>
      </div>

      {successMessage ? (
        <div className="success-notice admin-success-notice" aria-live="polite">
          {successMessage}
        </div>
      ) : null}

      <UserFilters
        active={query.is_active}
        disabled={loading}
        key={`${query.search ?? ''}-${String(query.is_active)}-${query.system_role ?? ''}`}
        onApply={applyFilters}
        role={query.system_role}
        search={query.search}
      />

      {loading && !page ? <UserTableSkeleton /> : null}

      {error && !page ? (
        <ProjectFeedback
          action={{ label: 'Retry', onClick: refresh }}
          message={error}
          title="Accounts could not be loaded"
          tone="error"
        />
      ) : null}

      {page ? (
        <div className="admin-results" aria-busy={loading}>
          <div className="admin-results-summary">
            <span>
              {page.total === 0
                ? 'No accounts'
                : `${page.start_at + 1}–${Math.min(page.start_at + page.items.length, page.total)} of ${page.total}`}
            </span>
            {loading ? <span aria-live="polite">Refreshing…</span> : null}
          </div>

          {error ? (
            <div className="admin-inline-error" role="alert">
              <span>{error}</span>
              <button onClick={refresh} type="button">Retry</button>
            </div>
          ) : null}

          {page.items.length > 0 ? (
            <UserTable currentUser={currentUser} onAction={setAction} users={page.items} />
          ) : (
            <ProjectFeedback
              action={hasFilters
                ? {
                    label: 'Clear filters',
                    onClick: () => {
                      setLoading(true)
                      setError(null)
                      setQuery(initialQuery)
                    },
                  }
                : undefined}
              message={hasFilters
                ? 'Try a different name, email, status, or role.'
                : 'Use the status filter to view archived accounts or create an active account.'}
              title={hasFilters ? 'No matching accounts' : 'No active accounts'}
            />
          )}

          {page.total > page.max_results ? (
            <nav className="pagination" aria-label="User account pages">
              <button
                className="secondary-action"
                disabled={loading || page.start_at === 0}
                onClick={() => {
                  setLoading(true)
                  setError(null)
                  setQuery((current) => ({
                    ...current,
                    start_at: Math.max(0, current.start_at - current.max_results),
                  }))
                }}
                type="button"
              >
                Previous
              </button>
              <span>Offset {page.start_at}</span>
              <button
                className="secondary-action"
                disabled={loading || page.is_last}
                onClick={() => {
                  setLoading(true)
                  setError(null)
                  setQuery((current) => ({
                    ...current,
                    start_at: current.start_at + current.max_results,
                  }))
                }}
                type="button"
              >
                Next
              </button>
            </nav>
          ) : null}
        </div>
      ) : null}

      {action ? (
        <AdminUserDialog
          action={action}
          currentUser={currentUser}
          key={`${action.type}-${'user' in action ? action.user.id : 'new'}`}
          onClose={() => setAction(null)}
          onSuccess={handleSuccess}
        />
      ) : null}
    </section>
  )
}
