import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useAuth } from '../auth/AuthContext'
import { fieldErrorsFrom, globalErrorFrom, type AuthDisplayError, type AuthFormErrors } from '../auth/authFormErrors'
import type { SafeUser } from '../auth/auth.types'
import { ProjectFeedback } from './ProjectFeedback'

function profileInitials(fullName: string) {
  return fullName
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('') || 'U'
}

function formatProfileDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date(value))
}

function ProfileAvatar({ user }: { user: SafeUser }) {
  const [imageFailed, setImageFailed] = useState(false)

  if (user.avatar_url && !imageFailed) {
    return (
      <img
        alt=""
        className="profile-avatar-image"
        onError={() => setImageFailed(true)}
        src={user.avatar_url}
      />
    )
  }

  return <span aria-hidden="true">{profileInitials(user.full_name)}</span>
}

export function ProfilePage() {
  const { refreshCurrentUser, state, updateCurrentUser } = useAuth()
  const [profileError, setProfileError] = useState<AuthDisplayError | null>(null)
  const [isRefreshing, setIsRefreshing] = useState(true)
  const [isEditing, setIsEditing] = useState(false)
  const [isSaving, setIsSaving] = useState(false)
  const [fullName, setFullName] = useState('')
  const [avatarUrl, setAvatarUrl] = useState('')
  const [fieldErrors, setFieldErrors] = useState<AuthFormErrors>({})
  const [saveError, setSaveError] = useState<AuthDisplayError | null>(null)
  const [saveSuccess, setSaveSuccess] = useState<string | null>(null)

  const loadProfile = useCallback(async (signal?: AbortSignal) => {
    setIsRefreshing(true)
    setProfileError(null)
    try {
      await refreshCurrentUser(signal)
    } catch (error) {
      if (!signal?.aborted) {
        setProfileError(globalErrorFrom(error) ?? { message: 'We could not refresh your profile. Please try again.' })
      }
    } finally {
      if (!signal?.aborted) {
        setIsRefreshing(false)
      }
    }
  }, [refreshCurrentUser])

  useEffect(() => {
    const controller = new AbortController()

    void refreshCurrentUser(controller.signal)
      .then(() => {
        if (!controller.signal.aborted) {
          setProfileError(null)
        }
      })
      .catch((error) => {
        if (!controller.signal.aborted) {
          setProfileError(globalErrorFrom(error) ?? { message: 'We could not refresh your profile. Please try again.' })
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsRefreshing(false)
        }
      })

    return () => controller.abort()
  }, [refreshCurrentUser])

  const currentUser = state.currentUser

  function openEditForm() {
    if (!currentUser) {
      return
    }

    setFullName(currentUser.full_name)
    setAvatarUrl(currentUser.avatar_url ?? '')
    setFieldErrors({})
    setSaveError(null)
    setSaveSuccess(null)
    setIsEditing(true)
  }

  function cancelEditForm() {
    setFieldErrors({})
    setSaveError(null)
    setIsEditing(false)
  }

  async function saveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isSaving) {
      return
    }

    const normalizedFullName = fullName.trim()
    if (!normalizedFullName) {
      setFieldErrors({ full_name: 'Full name is required.' })
      setSaveError(null)
      return
    }

    setIsSaving(true)
    setFieldErrors({})
    setSaveError(null)
    setSaveSuccess(null)

    try {
      const updatedUser = await updateCurrentUser({
        avatar_url: avatarUrl.trim() || null,
        full_name: normalizedFullName,
      })
      setFullName(updatedUser.full_name)
      setAvatarUrl(updatedUser.avatar_url ?? '')
      setIsEditing(false)
      setSaveSuccess('Profile updated.')
    } catch (error) {
      setFieldErrors(fieldErrorsFrom(error))
      setSaveError(globalErrorFrom(error))
    } finally {
      setIsSaving(false)
    }
  }

  if (!currentUser) {
    if (isRefreshing) {
      return (
        <ProjectFeedback
          message="Loading your account information."
          title="Loading profile"
        />
      )
    }

    return (
      <ProjectFeedback
        action={{ label: 'Try again', onClick: () => void loadProfile() }}
        message={profileError?.message ?? 'We could not load your profile. Please try again.'}
        title="Profile unavailable"
        tone="error"
      />
    )
  }

  return (
    <section className="profile-page" aria-labelledby="profile-title">
      <div className="page-heading profile-heading">
        <div>
          <p className="page-context">Your account</p>
          <h1 id="profile-title">My profile</h1>
          <p>Review the account information currently stored for your signed-in session.</p>
        </div>
        <div className="profile-heading-actions">
          <button
            className="secondary-action"
            disabled={isEditing || isRefreshing || isSaving}
            onClick={() => void loadProfile()}
            type="button"
          >
            {isRefreshing ? 'Refreshing…' : 'Refresh profile'}
          </button>
          <button className="primary-action" disabled={isEditing || isSaving} onClick={openEditForm} type="button">
            Edit profile
          </button>
        </div>
      </div>

      {profileError ? (
        <div className="profile-refresh-error" role="alert">
          <p>{profileError.message}</p>
          {profileError.requestId ? <small>Support reference: {profileError.requestId}</small> : null}
        </div>
      ) : null}

      {saveSuccess ? (
        <div className="success-notice" role="status">
          {saveSuccess}
        </div>
      ) : null}

      <div className="profile-overview" aria-busy={isRefreshing}>
        <div className="profile-summary">
          <div className="profile-avatar" aria-hidden="true">
            <ProfileAvatar key={currentUser.avatar_url ?? 'profile-fallback'} user={currentUser} />
          </div>
          <div>
            <h2>{currentUser.full_name}</h2>
            <p>{currentUser.email}</p>
          </div>
        </div>

        <dl>
          <div>
            <dt>Email</dt>
            <dd>{currentUser.email}</dd>
          </div>
          <div>
            <dt>Account status</dt>
            <dd>{currentUser.is_active ? 'Active' : 'Inactive'}</dd>
          </div>
          <div>
            <dt>Account type</dt>
            <dd>{currentUser.system_role === 'ADMIN' ? 'Administrator' : 'Standard user'}</dd>
          </div>
          <div>
            <dt>Member since</dt>
            <dd>{formatProfileDate(currentUser.created_at)}</dd>
          </div>
          <div>
            <dt>Last updated</dt>
            <dd>{formatProfileDate(currentUser.updated_at)}</dd>
          </div>
        </dl>
      </div>

      {isEditing ? (
        <section className="settings-section profile-edit-section" aria-labelledby="profile-edit-title">
          <div className="settings-section-heading">
            <h2 id="profile-edit-title">Edit profile</h2>
            <p>Update the name and avatar shown to your teammates. Your email and account status cannot be changed here.</p>
          </div>
          <form className="project-form" noValidate onSubmit={(event) => void saveProfile(event)}>
            {saveError ? (
              <div className="form-alert" role="alert">
                <p>{saveError.message}</p>
                {saveError.requestId ? <small>Support reference: {saveError.requestId}</small> : null}
              </div>
            ) : null}
            <div className="form-field">
              <label htmlFor="profile-full-name">Full name</label>
              <input
                aria-describedby={fieldErrors.full_name ? 'profile-full-name-error' : 'profile-full-name-help'}
                aria-invalid={Boolean(fieldErrors.full_name)}
                autoComplete="name"
                autoFocus
                id="profile-full-name"
                maxLength={150}
                name="full_name"
                onChange={(event) => {
                  setFullName(event.target.value)
                  setFieldErrors((currentErrors) => ({ ...currentErrors, full_name: undefined }))
                }}
                required
                value={fullName}
              />
              {fieldErrors.full_name ? (
                <p className="field-error" id="profile-full-name-error">{fieldErrors.full_name}</p>
              ) : (
                <p className="field-help" id="profile-full-name-help">Use the name your teammates recognize.</p>
              )}
            </div>
            <div className="form-field">
              <div className="field-label-row">
                <label htmlFor="profile-avatar-url">Avatar URL</label>
                <span>Optional</span>
              </div>
              <input
                aria-describedby={fieldErrors.avatar_url ? 'profile-avatar-url-error' : 'profile-avatar-url-help'}
                aria-invalid={Boolean(fieldErrors.avatar_url)}
                autoComplete="url"
                id="profile-avatar-url"
                inputMode="url"
                name="avatar_url"
                onChange={(event) => {
                  setAvatarUrl(event.target.value)
                  setFieldErrors((currentErrors) => ({ ...currentErrors, avatar_url: undefined }))
                }}
                type="url"
                value={avatarUrl}
              />
              {fieldErrors.avatar_url ? (
                <p className="field-error" id="profile-avatar-url-error">{fieldErrors.avatar_url}</p>
              ) : (
                <p className="field-help" id="profile-avatar-url-help">Leave this blank to remove your current avatar.</p>
              )}
            </div>
            <div className="form-actions">
              <button className="secondary-action" disabled={isSaving} onClick={cancelEditForm} type="button">
                Cancel
              </button>
              <button className="primary-action" disabled={isSaving} type="submit">
                {isSaving ? 'Saving…' : 'Save changes'}
              </button>
            </div>
          </form>
        </section>
      ) : null}
    </section>
  )
}
