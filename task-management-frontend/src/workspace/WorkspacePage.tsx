import { AuthFormError } from '../auth/AuthFormError'
import type { AuthDisplayError } from '../auth/authFormErrors'
import './WorkspacePage.css'

interface WorkspacePageProps {
  currentUserEmail: string | null
  signingOut: boolean
  logoutError: AuthDisplayError | null
  onSignOut: () => Promise<void> | void
}

export function WorkspacePage({
  currentUserEmail,
  signingOut,
  logoutError,
  onSignOut,
}: WorkspacePageProps) {
  return (
    <main className="workspace-placeholder">
      <div>
        <span className="auth-brand-mark" aria-hidden="true">T</span>
        <p className="auth-eyebrow">Signed in</p>
        <h1>Your Task Management workspace is ready.</h1>
        <p>
          {currentUserEmail
            ? `You are signed in as ${currentUserEmail}.`
            : 'Your authenticated session is active.'}
        </p>
        <p>Project workspace screens will appear here in the next milestone.</p>
        {logoutError ? <AuthFormError {...logoutError} /> : null}
        <button
          className="secondary-action"
          disabled={signingOut}
          onClick={() => void onSignOut()}
          type="button"
        >
          {signingOut ? 'Signing out…' : 'Sign out'}
        </button>
      </div>
    </main>
  )
}
