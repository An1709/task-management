import { useCallback, useEffect, useMemo, useState } from 'react'
import './App.css'
import './project/Project.css'
import './admin/Admin.css'
import './member/Member.css'
import './task/Task.css'
import { AdminRoute } from './admin/AdminRoute'
import { LoginPage } from './auth/LoginPage'
import { RegisterPage } from './auth/RegisterPage'
import { useAuth } from './auth/AuthContext'
import { AuthStatus } from './auth/auth.types'
import { logoutErrorFrom, type AuthDisplayError } from './auth/authFormErrors'
import { MemberManagementPage } from './member/MemberManagementPage'
import { CreateProjectPage } from './project/CreateProjectPage'
import { ProjectDetailPage } from './project/ProjectDetailPage'
import { ProjectListPage } from './project/ProjectListPage'
import { ProfilePage } from './project/ProfilePage'
import { ProjectSettingsPage } from './project/ProjectSettingsPage'
import { ProjectShell } from './project/ProjectShell'
import { NotificationCenterPage } from './notification/NotificationCenterPage'
import { TaskBoardPage } from './task/TaskBoardPage'
import { WebhookSettingsPage } from './webhook/WebhookSettingsPage'
import './webhook/Webhook.css'

type PublicPath = '/login' | '/register'

function appLocationFromWindow() {
  return {
    pathname: window.location.pathname,
    search: window.location.search,
  }
}

function useAppPath() {
  const [location, setLocation] = useState(appLocationFromWindow)

  useEffect(() => {
    const handlePopState = () => setLocation(appLocationFromWindow())
    window.addEventListener('popstate', handlePopState)
    return () => window.removeEventListener('popstate', handlePopState)
  }, [])

  const navigate = useCallback((nextPath: string, replace = false) => {
    if (`${window.location.pathname}${window.location.search}` !== nextPath) {
      window.history[replace ? 'replaceState' : 'pushState']({}, '', nextPath)
      setLocation(appLocationFromWindow())
      window.scrollTo({ top: 0 })
    }
  }, [])

  return { navigate, path: location.pathname, search: location.search }
}

function LoadingState({ message }: { message: string }) {
  return (
    <main className="app-loading" aria-live="polite">
      <span className="loading-mark" aria-hidden="true">T</span>
      <p>{message}</p>
    </main>
  )
}

function App() {
  const { logout, state } = useAuth()
  const { navigate, path, search } = useAppPath()
  const [signingOut, setSigningOut] = useState(false)
  const [logoutError, setLogoutError] = useState<AuthDisplayError | null>(null)

  const handleSignOut = useCallback(async () => {
    if (signingOut) {
      return
    }

    setLogoutError(null)
    setSigningOut(true)
    try {
      await logout()
    } catch (error) {
      setLogoutError(logoutErrorFrom(error))
    } finally {
      setSigningOut(false)
    }
  }, [logout, signingOut])

  useEffect(() => {
    if (
      state.status === AuthStatus.AUTHENTICATED &&
      (path === '/login' || path === '/register' || path === '/workspace' || path === '/')
    ) {
      navigate('/projects', true)
    }
    if (
      state.status === AuthStatus.UNAUTHENTICATED &&
      path !== '/login' &&
      path !== '/register'
    ) {
      navigate('/login', true)
    }
  }, [navigate, path, state.status])

  useEffect(() => {
    if (state.status === AuthStatus.AUTHENTICATED && path === '/admin') {
      navigate('/admin/users', true)
    }
  }, [navigate, path, state.status])

  const authenticatedPage = useMemo(() => {
    if (!state.currentUser) {
      return null
    }

    if (path === '/projects') {
      return <ProjectListPage onNavigate={navigate} />
    }

    if (path === '/notifications') {
      return <NotificationCenterPage onNavigate={navigate} />
    }

    if (path === '/profile') {
      return <ProfilePage />
    }

    if (path === '/admin/users') {
      return <AdminRoute currentUser={state.currentUser} onNavigate={navigate} />
    }

    if (path === '/projects/new') {
      return <CreateProjectPage onNavigate={navigate} />
    }

    const tasksMatch = path.match(/^\/projects\/([^/]+)\/tasks$/)
    if (tasksMatch) {
      return (
        <TaskBoardPage
          currentUserId={state.currentUser.id}
          onNavigate={navigate}
          initialTaskId={new URLSearchParams(search).get('task_id') ?? undefined}
          initialTaskTab={(() => {
            const tab = new URLSearchParams(search).get('tab')
            return tab === 'workflow' || tab === 'discussion' ? tab : undefined
          })()}
          projectId={tasksMatch[1]}
        />
      )
    }

    const membersMatch = path.match(/^\/projects\/([^/]+)\/members$/)
    if (membersMatch) {
      return (
        <MemberManagementPage
          currentUserId={state.currentUser.id}
          onNavigate={navigate}
          projectId={membersMatch[1]}
        />
      )
    }

    const settingsMatch = path.match(/^\/projects\/([^/]+)\/settings$/)
    if (settingsMatch) {
      return (
        <ProjectSettingsPage
          currentUserId={state.currentUser.id}
          onNavigate={navigate}
          projectId={settingsMatch[1]}
        />
      )
    }

    const webhooksMatch = path.match(/^\/projects\/([^/]+)\/webhooks$/)
    if (webhooksMatch) {
      return (
        <WebhookSettingsPage
          currentUserId={state.currentUser.id}
          onNavigate={navigate}
          projectId={webhooksMatch[1]}
        />
      )
    }

    const detailMatch = path.match(/^\/projects\/([^/]+)$/)
    if (detailMatch) {
      return (
        <ProjectDetailPage
          currentUserId={state.currentUser.id}
          onNavigate={navigate}
          projectId={detailMatch[1]}
        />
      )
    }

    return (
      <div className="project-feedback project-feedback-error">
        <div className="feedback-symbol" aria-hidden="true">!</div>
        <h2>Page not found</h2>
        <p>The page you requested does not exist.</p>
        <button className="secondary-action project-inline-action" onClick={() => navigate('/projects')} type="button">
          Back to projects
        </button>
      </div>
    )
  }, [navigate, path, search, state.currentUser])

  if (state.status === AuthStatus.CHECKING) {
    return <LoadingState message="Checking your session…" />
  }

  if (state.status === AuthStatus.AUTHENTICATED && state.currentUser) {
    if (
      path === '/login' ||
      path === '/register' ||
      path === '/workspace' ||
      path === '/admin' ||
      path === '/'
    ) {
      return <LoadingState message="Opening your projects…" />
    }

    return (
      <ProjectShell
        currentPath={path}
        currentUserEmail={state.currentUser.email}
        logoutError={logoutError}
        onNavigate={navigate}
        onSignOut={handleSignOut}
        signingOut={signingOut}
        showAdminNavigation={state.currentUser.system_role === 'ADMIN'}
      >
        {authenticatedPage}
      </ProjectShell>
    )
  }

  if (path !== '/login' && path !== '/register') {
    return <LoadingState message="Taking you to sign in…" />
  }

  return path === '/register'
    ? <RegisterPage onNavigate={(nextPath: PublicPath) => navigate(nextPath)} />
    : <LoginPage onNavigate={(nextPath: '/register') => navigate(nextPath)} />
}

export default App
