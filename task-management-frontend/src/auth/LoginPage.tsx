import { useState, type ChangeEvent, type FormEvent } from 'react'
import { AuthFormError } from './AuthFormError'
import { AuthLayout } from './AuthLayout'
import { useAuth } from './AuthContext'
import { fieldErrorsFrom, globalErrorFrom, type AuthFormErrors } from './authFormErrors'

interface LoginPageProps {
  onNavigate: (path: '/register') => void
}

export function LoginPage({ onNavigate }: LoginPageProps) {
  const { login } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [pending, setPending] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<AuthFormErrors>({})
  const [globalError, setGlobalError] = useState<{ message: string; requestId?: string } | null>(null)
  function clearError(field: 'email' | 'password') {
    setFieldErrors((errors) => ({ ...errors, [field]: undefined }))
    setGlobalError(null)
  }

  function handleEmailChange(event: ChangeEvent<HTMLInputElement>) {
    setEmail(event.target.value)
    clearError('email')
  }

  function handlePasswordChange(event: ChangeEvent<HTMLInputElement>) {
    setPassword(event.target.value)
    clearError('password')
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) {
      return
    }

    setPending(true)
    setFieldErrors({})
    setGlobalError(null)

    try {
      await login({ email, password })
    } catch (error) {
      setFieldErrors(fieldErrorsFrom(error))
      setGlobalError(globalErrorFrom(error))
    } finally {
      setPending(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Welcome back"
      title="Sign in to your workspace"
      description="Continue where your team’s work is organized and moving forward."
      footer={
        <p>
          New to Task Management?{' '}
          <button className="auth-link" type="button" onClick={() => onNavigate('/register')}>
            Create an account
          </button>
        </p>
      }
    >
      <form className="auth-form" onSubmit={handleSubmit}>
        {globalError ? <AuthFormError {...globalError} /> : null}
        <div className="form-field">
          <label htmlFor="login-email">Email address</label>
          <input
            autoComplete="email"
            aria-describedby={fieldErrors.email ? 'login-email-error' : undefined}
            aria-invalid={Boolean(fieldErrors.email)}
            id="login-email"
            name="email"
            onChange={handleEmailChange}
            required
            type="email"
            value={email}
          />
          {fieldErrors.email ? <p className="field-error" id="login-email-error">{fieldErrors.email}</p> : null}
        </div>
        <div className="form-field">
          <label htmlFor="login-password">Password</label>
          <input
            autoComplete="current-password"
            aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
            aria-invalid={Boolean(fieldErrors.password)}
            id="login-password"
            name="password"
            onChange={handlePasswordChange}
            required
            type="password"
            value={password}
          />
          {fieldErrors.password ? <p className="field-error" id="login-password-error">{fieldErrors.password}</p> : null}
        </div>
        <button className="primary-action" disabled={pending} type="submit">
          {pending ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
    </AuthLayout>
  )
}
