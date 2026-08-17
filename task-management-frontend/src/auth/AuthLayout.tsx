import { type PropsWithChildren, type ReactNode } from 'react'

interface AuthLayoutProps extends PropsWithChildren {
  eyebrow: string
  title: string
  description: string
  footer: ReactNode
}

export function AuthLayout({
  eyebrow,
  title,
  description,
  footer,
  children,
}: AuthLayoutProps) {
  return (
    <main className="auth-shell">
      <section className="auth-panel" aria-labelledby="auth-title">
        <a className="auth-brand" href="/login" aria-label="Task Management sign in">
          <span className="auth-brand-mark" aria-hidden="true">T</span>
          <span>Task Management</span>
        </a>
        <div className="auth-intro">
          <p className="auth-eyebrow">{eyebrow}</p>
          <h1 id="auth-title">{title}</h1>
          <p>{description}</p>
        </div>
        {children}
        <footer className="auth-footer">{footer}</footer>
      </section>
    </main>
  )
}
