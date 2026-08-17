import type { ProjectRole } from '../project/project.types'

export type ManageableProjectRole = Exclude<ProjectRole, 'OWNER'>

export interface ProjectMember {
  id: string
  project_id: string
  user_id: string
  full_name: string
  avatar_url: string | null
  is_active: boolean
  role: ProjectRole
  invited_by: string | null
  created_at: string
  updated_at: string
  email?: string
}

export interface ProjectMemberPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: ProjectMember[]
}

export interface ProjectMemberListParams {
  projectId: string
  start_at: number
  max_results: number
}

export interface AddProjectMemberInput {
  email: string
  role: ManageableProjectRole
}

export interface UpdateProjectMemberRoleInput {
  projectId: string
  userId: string
  role: ManageableProjectRole
}
