import { useState, type ChangeEvent, type FormEvent } from 'react'
import { AuthFormError } from './AuthFormError'
import { AuthLayout } from './AuthLayout'
import { useAuth } from './AuthContext'
import { fieldErrorsFrom, globalErrorFrom, type AuthFormErrors } from './authFormErrors'

interface RegisterPageProps {
  onNavigate: (path: '/login') => void
}

export function RegisterPage({ onNavigate }: RegisterPageProps) {
  const { register } = useAuth()
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [pending, setPending] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<AuthFormErrors>({})
  const [globalError, setGlobalError] = useState<{ message: string; requestId?: string } | null>(null)
  const [registered, setRegistered] = useState(false)

  function clearError(field: 'full_name' | 'email' | 'password') {
    setFieldErrors((errors) => ({ ...errors, [field]: undefined }))
    setGlobalError(null)
  }

  function handleChange(
    field: 'full_name' | 'email' | 'password',
    update: (value: string) => void,
  ) {
    return (event: ChangeEvent<HTMLInputElement>) => {
      update(event.target.value)
      clearError(field)
    }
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
      await register({ email, password, full_name: fullName })
      setRegistered(true)
    } catch (error) {
      setFieldErrors(fieldErrorsFrom(error))
      setGlobalError(globalErrorFrom(error))
    } finally {
      setPending(false)
    }
  }

  if (registered) {
    return (
      <AuthLayout
        eyebrow="Account created"
        title="You’re ready to sign in"
        description="Your account has been created. Sign in with the email and password you just chose."
        footer={<p>Task Management keeps your work and collaboration in one clear place.</p>}
      >
        <div className="auth-success" role="status">
          <p>Registration was successful.</p>
          <button className="primary-action" type="button" onClick={() => onNavigate('/login')}>
            Go to sign in
          </button>
        </div>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout
      eyebrow="Create your account"
      title="Start with a focused workspace"
      description="Create your Task Management account to organize work with clarity."
      footer={
        <p>
          Already have an account?{' '}
          <button className="auth-link" type="button" onClick={() => onNavigate('/login')}>
            Sign in
          </button>
        </p>
      }
    >
      <form className="auth-form" onSubmit={handleSubmit}>
        {globalError ? <AuthFormError {...globalError} /> : null}
        <div className="form-field">
          <label htmlFor="register-full-name">Full name</label>
          <input
            autoComplete="name"
            aria-describedby={fieldErrors.full_name ? 'register-full-name-error' : undefined}
            aria-invalid={Boolean(fieldErrors.full_name)}
            id="register-full-name"
            name="full_name"
            onChange={handleChange('full_name', setFullName)}
            required
            type="text"
            value={fullName}
          />
          {fieldErrors.full_name ? <p className="field-error" id="register-full-name-error">{fieldErrors.full_name}</p> : null}
        </div>
        <div className="form-field">
          <label htmlFor="register-email">Email address</label>
          <input
            autoComplete="email"
            aria-describedby={fieldErrors.email ? 'register-email-error' : undefined}
            aria-invalid={Boolean(fieldErrors.email)}
            id="register-email"
            name="email"
            onChange={handleChange('email', setEmail)}
            required
            type="email"
            value={email}
          />
          {fieldErrors.email ? <p className="field-error" id="register-email-error">{fieldErrors.email}</p> : null}
        </div>
        <div className="form-field">
          <label htmlFor="register-password">Password</label>
          <input
            autoComplete="new-password"
            aria-describedby={fieldErrors.password ? 'register-password-error' : undefined}
            aria-invalid={Boolean(fieldErrors.password)}
            id="register-password"
            name="password"
            onChange={handleChange('password', setPassword)}
            required
            type="password"
            value={password}
          />
          {fieldErrors.password ? <p className="field-error" id="register-password-error">{fieldErrors.password}</p> : null}
        </div>
        <button className="primary-action" disabled={pending} type="submit">
          {pending ? 'Creating account…' : 'Create account'}
        </button>
      </form>
    </AuthLayout>
  )
}
