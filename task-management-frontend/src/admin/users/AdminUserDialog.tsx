import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { SafeUser, SystemRole } from '../../auth/auth.types'
import { adminUsersApi } from '../adminUsersApi'
import {
  adminErrorMessage,
  adminFieldErrorsFrom,
  type AdminFieldErrors,
} from '../adminUsersErrors'
import type { AdminUserAction } from '../adminUsers.types'

interface AdminUserDialogProps {
  action: AdminUserAction
  currentUser: SafeUser
  onClose: () => void
  onSuccess: (message: string, completedAction: AdminUserAction) => void
}

const dialogTitles: Record<AdminUserAction['type'], string> = {
  archive: 'Archive account',
  create: 'Create account',
  edit: 'Edit account',
  reactivate: 'Reactivate account',
  view: 'Account details',
}

const dialogSubmitLabels: Record<AdminUserAction['type'], string> = {
  archive: 'Archive account',
  create: 'Create account',
  edit: 'Save changes',
  reactivate: 'Reactivate account',
  view: 'Close',
}

export function AdminUserDialog({
  action,
  currentUser,
  onClose,
  onSuccess,
}: AdminUserDialogProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const user = 'user' in action ? action.user : null
  const [detailUser, setDetailUser] = useState(user)
  const [email, setEmail] = useState(user?.email ?? '')
  const [fullName, setFullName] = useState(user?.full_name ?? '')
  const [avatarUrl, setAvatarUrl] = useState(user?.avatar_url ?? '')
  const [password, setPassword] = useState('')
  const [systemRole, setSystemRole] = useState<SystemRole>(user?.system_role ?? 'USER')
  const [active, setActive] = useState(user?.is_active ?? true)
  const [pending, setPending] = useState(action.type === 'view')
  const [fieldErrors, setFieldErrors] = useState<AdminFieldErrors>({})
  const [globalError, setGlobalError] = useState<string | null>(null)
  const canEditSystemRole = action.type === 'edit'
    && currentUser.is_root_admin
    && !action.user.is_root_admin
    && action.user.id !== currentUser.id

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog?.open) {
      dialog?.showModal()
    }
    return () => {
      if (dialog?.open) {
        dialog.close()
      }
    }
  }, [])

  useEffect(() => {
    if (action.type !== 'view') {
      return
    }

    let activeRequest = true
    adminUsersApi.get(action.user.id)
      .then((response) => {
        if (activeRequest) {
          setDetailUser(response)
        }
      })
      .catch((error) => {
        if (activeRequest) {
          setGlobalError(adminErrorMessage(error))
        }
      })
      .finally(() => {
        if (activeRequest) {
          setPending(false)
        }
      })

    return () => {
      activeRequest = false
    }
  }, [action])

  const clearError = (field: keyof AdminFieldErrors) => {
    if (fieldErrors[field]) {
      setFieldErrors((current) => ({ ...current, [field]: undefined }))
    }
    setGlobalError(null)
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (pending || action.type === 'view') {
      return
    }

    setPending(true)
    setFieldErrors({})
    setGlobalError(null)
    try {
      let successMessage = 'Account updated.'

      switch (action.type) {
        case 'create':
          await adminUsersApi.create({
            email,
            full_name: fullName,
            password,
            avatar_url: avatarUrl,
            system_role: currentUser.is_root_admin ? systemRole : 'USER',
            is_active: active,
          })
          successMessage = 'User account created.'
          break
        case 'edit':
          await adminUsersApi.update(action.user.id, {
            email,
            full_name: fullName,
            avatar_url: avatarUrl,
          })
          if (canEditSystemRole && systemRole !== action.user.system_role) {
            await adminUsersApi.updateSystemRole(action.user.id, systemRole)
            successMessage = 'Account profile and system role updated.'
          } else {
            successMessage = 'Account profile updated.'
          }
          break
        case 'archive':
          await adminUsersApi.archive(action.user.id)
          successMessage = 'Account archived and active sessions revoked.'
          break
        case 'reactivate':
          await adminUsersApi.updateStatus(action.user.id, true)
          successMessage = 'Account reactivated.'
          break
      }

      setPassword('')
      onSuccess(successMessage, action)
    } catch (error) {
      setPassword('')
      const nextFieldErrors = adminFieldErrorsFrom(error)
      setFieldErrors(nextFieldErrors)
      if (Object.keys(nextFieldErrors).length === 0) {
        setGlobalError(adminErrorMessage(error))
      }
    } finally {
      setPending(false)
    }
  }

  const closeDialog = () => {
    setPassword('')
    onClose()
  }

  return (
    <dialog
      aria-labelledby="admin-dialog-title"
      className="admin-dialog"
      onCancel={(event) => {
        event.preventDefault()
        closeDialog()
      }}
      ref={dialogRef}
    >
      <div className="admin-dialog-heading">
        <div>
          <h2 id="admin-dialog-title">{dialogTitles[action.type]}</h2>
          {user ? <p>{user.full_name} · {user.email}</p> : <p>Add a login-ready Task Management account.</p>}
        </div>
        <button
          aria-label="Close dialog"
          className="admin-dialog-close"
          disabled={pending && action.type !== 'view'}
          onClick={closeDialog}
          type="button"
        >
          ×
        </button>
      </div>

      {action.type === 'view' && detailUser ? (
        <>
          {pending ? <p className="admin-dialog-state" aria-live="polite">Loading account details…</p> : null}
          {globalError ? <div className="admin-dialog-alert admin-dialog-state" role="alert">{globalError}</div> : null}
          {!pending && !globalError ? (
            <dl className="admin-detail-list">
              <div><dt>Full name</dt><dd>{detailUser.full_name}</dd></div>
              <div><dt>Email</dt><dd>{detailUser.email}</dd></div>
              <div><dt>Status</dt><dd>{detailUser.is_active ? 'Active' : 'Inactive'}</dd></div>
              <div><dt>System role</dt><dd>{detailUser.system_role === 'ADMIN' ? 'Admin' : 'User'}</dd></div>
              <div><dt>Root administrator</dt><dd>{detailUser.is_root_admin ? 'Yes' : 'No'}</dd></div>
              <div><dt>Created</dt><dd>{new Date(detailUser.created_at).toLocaleString()}</dd></div>
              <div><dt>Last updated</dt><dd>{new Date(detailUser.updated_at).toLocaleString()}</dd></div>
            </dl>
          ) : null}
          <div className="admin-dialog-actions">
            <button className="secondary-action" onClick={closeDialog} type="button">Close</button>
          </div>
        </>
      ) : (
        <form className="admin-dialog-form" onSubmit={handleSubmit}>
          {globalError ? <div className="admin-dialog-alert" role="alert">{globalError}</div> : null}

          {action.type === 'create' || action.type === 'edit' ? (
            <>
              <div className="form-field">
                <label htmlFor="admin-user-email">Email</label>
                <input
                  aria-describedby={fieldErrors.email ? 'admin-user-email-error' : undefined}
                  aria-invalid={Boolean(fieldErrors.email)}
                  autoComplete="email"
                  id="admin-user-email"
                  onChange={(event) => {
                    setEmail(event.target.value)
                    clearError('email')
                  }}
                  required
                  type="email"
                  value={email}
                />
                {fieldErrors.email ? <p className="field-error" id="admin-user-email-error">{fieldErrors.email}</p> : null}
              </div>
              <div className="form-field">
                <label htmlFor="admin-user-full-name">Full name</label>
                <input
                  aria-describedby={fieldErrors.full_name ? 'admin-user-full-name-error' : undefined}
                  aria-invalid={Boolean(fieldErrors.full_name)}
                  autoComplete="name"
                  id="admin-user-full-name"
                  maxLength={150}
                  onChange={(event) => {
                    setFullName(event.target.value)
                    clearError('full_name')
                  }}
                  required
                  value={fullName}
                />
                {fieldErrors.full_name ? (
                  <p className="field-error" id="admin-user-full-name-error">{fieldErrors.full_name}</p>
                ) : null}
              </div>
              <div className="form-field">
                <label htmlFor="admin-user-avatar">Avatar URL <span>(optional)</span></label>
                <input
                  aria-describedby={fieldErrors.avatar_url ? 'admin-user-avatar-error' : undefined}
                  aria-invalid={Boolean(fieldErrors.avatar_url)}
                  id="admin-user-avatar"
                  onChange={(event) => {
                    setAvatarUrl(event.target.value)
                    clearError('avatar_url')
                  }}
                  placeholder="https://example.com/avatar.png"
                  type="url"
                  value={avatarUrl}
                />
                {fieldErrors.avatar_url ? (
                  <p className="field-error" id="admin-user-avatar-error">{fieldErrors.avatar_url}</p>
                ) : null}
              </div>
              {canEditSystemRole ? (
                <div className="form-field">
                  <label htmlFor="admin-user-edit-role">System role</label>
                  <select
                    aria-describedby={fieldErrors.system_role ? 'admin-user-edit-role-error' : undefined}
                    aria-invalid={Boolean(fieldErrors.system_role)}
                    id="admin-user-edit-role"
                    onChange={(event) => {
                      setSystemRole(event.target.value as SystemRole)
                      clearError('system_role')
                    }}
                    value={systemRole}
                  >
                    <option value="USER">User</option>
                    <option value="ADMIN">Admin</option>
                  </select>
                  <p className="field-help">
                    This changes global account access only. Project roles remain unchanged.
                  </p>
                  {fieldErrors.system_role ? (
                    <p className="field-error" id="admin-user-edit-role-error">{fieldErrors.system_role}</p>
                  ) : null}
                </div>
              ) : null}
            </>
          ) : null}

          {action.type === 'create' ? (
            <>
              <div className="form-field">
                <label htmlFor="admin-user-password">Temporary password</label>
                <input
                  aria-describedby={fieldErrors.password ? 'admin-user-password-error' : 'admin-user-password-help'}
                  aria-invalid={Boolean(fieldErrors.password)}
                  autoComplete="new-password"
                  id="admin-user-password"
                  minLength={8}
                  onChange={(event) => {
                    setPassword(event.target.value)
                    clearError('password')
                  }}
                  required
                  type="password"
                  value={password}
                />
                <p className="field-help" id="admin-user-password-help">At least 8 characters. It is never displayed after submission.</p>
                {fieldErrors.password ? (
                  <p className="field-error" id="admin-user-password-error">{fieldErrors.password}</p>
                ) : null}
              </div>
              {currentUser.is_root_admin ? (
                <div className="form-field">
                  <label htmlFor="admin-user-role">System role</label>
                  <select
                    id="admin-user-role"
                    onChange={(event) => setSystemRole(event.target.value as SystemRole)}
                    value={systemRole}
                  >
                    <option value="USER">User</option>
                    <option value="ADMIN">Admin</option>
                  </select>
                </div>
              ) : null}
              <label className="admin-checkbox">
                <input
                  checked={active}
                  onChange={(event) => setActive(event.target.checked)}
                  type="checkbox"
                />
                Create as an active account
              </label>
            </>
          ) : null}

          {action.type === 'archive' ? (
            <div className="admin-confirmation-copy admin-confirmation-danger">
              <strong>Archive this account?</strong>
              <p>
                {user?.full_name} will no longer be able to sign in. Active sessions will be revoked,
                while the account record, user history, and related work remain preserved.
              </p>
            </div>
          ) : null}
          {action.type === 'reactivate' ? (
            <div className="admin-confirmation-copy">
              <strong>Reactivate this account?</strong>
              <p>{user?.full_name} will be able to sign in again.</p>
            </div>
          ) : null}

          <div className="admin-dialog-actions">
            <button className="secondary-action" disabled={pending} onClick={closeDialog} type="button">
              Cancel
            </button>
            <button
              className={action.type === 'archive' ? 'danger-action' : 'primary-action'}
              disabled={pending}
              type="submit"
            >
              {pending ? 'Working…' : dialogSubmitLabels[action.type]}
            </button>
          </div>
        </form>
      )}
    </dialog>
  )
}
