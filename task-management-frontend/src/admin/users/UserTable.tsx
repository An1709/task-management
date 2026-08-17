import type { SafeUser } from '../../auth/auth.types'
import type { AdminUser, AdminUserAction } from '../adminUsers.types'

interface UserTableProps {
  currentUser: SafeUser
  onAction: (action: AdminUserAction) => void
  users: AdminUser[]
}

function formattedDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
  }).format(new Date(value))
}

export function UserTable({ currentUser, onAction, users }: UserTableProps) {
  return (
    <div className="admin-table-scroll" role="region" aria-label="User accounts" tabIndex={0}>
      <table className="admin-user-table">
        <thead>
          <tr>
            <th scope="col">Account</th>
            <th scope="col">Status</th>
            <th scope="col">Role</th>
            <th scope="col">Created</th>
            <th scope="col">Actions</th>
          </tr>
        </thead>
        <tbody>
          {users.map((user) => {
            const isSelf = user.id === currentUser.id
            const actorIsRoot = currentUser.is_root_admin
            const canManageRoot = !user.is_root_admin || actorIsRoot
            const canArchiveAdmin = user.system_role === 'USER' || actorIsRoot
            const canArchive = user.is_active && !user.is_root_admin && canArchiveAdmin && !isSelf
            const canReactivate = !user.is_active && !user.is_root_admin && canArchiveAdmin && !isSelf

            return (
              <tr key={user.id}>
                <td>
                  <div className="admin-account-cell">
                    <span className="admin-avatar" aria-hidden="true">
                      {user.full_name.slice(0, 1).toUpperCase()}
                    </span>
                    <span>
                      <strong>{user.full_name}</strong>
                      <small>{user.email}</small>
                      {isSelf ? <small className="admin-self-label">Current account</small> : null}
                    </span>
                  </div>
                </td>
                <td>
                  <span className={`admin-badge admin-badge-${user.is_active ? 'active' : 'inactive'}`}>
                    {user.is_active ? 'Active' : 'Archived (inactive)'}
                  </span>
                </td>
                <td>
                  <div className="admin-role-stack">
                    <span className={`admin-badge admin-badge-${user.system_role.toLowerCase()}`}>
                      {user.system_role === 'ADMIN' ? 'Admin' : 'User'}
                    </span>
                    {user.is_root_admin ? (
                      <span className="admin-root-badge">Root Admin</span>
                    ) : null}
                  </div>
                </td>
                <td>{formattedDate(user.created_at)}</td>
                <td>
                  <div className="admin-row-actions">
                    <button onClick={() => onAction({ type: 'view', user })} type="button">View</button>
                    {canManageRoot ? (
                      <button onClick={() => onAction({ type: 'edit', user })} type="button">Edit</button>
                    ) : null}
                    {canArchive ? (
                      <button
                        className="admin-row-danger"
                        onClick={() => onAction({ type: 'archive', user })}
                        type="button"
                      >
                        Archive
                      </button>
                    ) : null}
                    {canReactivate ? (
                      <button
                        onClick={() => onAction({ type: 'reactivate', user })}
                        type="button"
                      >
                        Reactivate
                      </button>
                    ) : null}
                  </div>
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}
