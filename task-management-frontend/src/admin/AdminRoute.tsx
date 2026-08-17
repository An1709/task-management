import type { SafeUser } from '../auth/auth.types'
import { ProjectFeedback } from '../project/ProjectFeedback'
import { AdminUsersPage } from './users/AdminUsersPage'

interface AdminRouteProps {
  currentUser: SafeUser
  onNavigate: (path: string) => void
}

export function AdminRoute({ currentUser, onNavigate }: AdminRouteProps) {
  if (currentUser.system_role !== 'ADMIN' || !currentUser.is_active) {
    return (
      <ProjectFeedback
        action={{ label: 'Back to projects', onClick: () => onNavigate('/projects') }}
        message="Your account does not have global administrator access."
        title="Administrator access required"
        tone="error"
      />
    )
  }

  return <AdminUsersPage currentUser={currentUser} />
}
