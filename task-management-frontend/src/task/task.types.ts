export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE'
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH'
export type TaskStatusTransitionDecision = 'PENDING' | 'APPROVED' | 'REJECTED'

export interface TaskCreator {
  id: string
  full_name: string
  avatar_url: string | null
}

export interface TaskAssignee {
  user_id: string
  full_name: string
  avatar_url: string | null
  role: import('../project/project.types').ProjectRole
}

export interface Task {
  id: string
  project_id: string
  title: string
  description: string | null
  status: TaskStatus
  allowed_next_statuses: TaskStatus[]
  can_manage: boolean
  can_request_status_transition: boolean
  is_watching: boolean
  priority: TaskPriority
  assignees: TaskAssignee[]
  created_by: string
  creator?: TaskCreator
  created_at: string
  updated_at: string
  deleted_at: string | null
  version: number
}

export interface TaskPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: Task[]
}

export interface TaskListParams {
  projectId: string
  keyword?: string
  status?: TaskStatus
  priority?: TaskPriority
  assignee_id?: string
  start_at: number
  max_results: number
}

export interface TaskWatcher {
  id: string
  task_id: string
  user_id: string
  created_at: string
}

export interface TaskStatusTransitionRequest {
  id: string
  task_id: string
  requested_by: string
	requested_by_full_name: string
  from_status: TaskStatus
  requested_status: TaskStatus
  decision_status: TaskStatusTransitionDecision
  task_version: number
  reviewed_by: string | null
	reviewed_by_full_name: string | null
  reviewed_at: string | null
  rejection_reason: string | null
  created_at: string
  updated_at: string
}

export interface CreateTaskInput {
  title: string
  description?: string
  priority: TaskPriority
  assignee_ids?: string[]
}

export interface UpdateTaskInput {
  title: string
  description?: string
  priority: TaskPriority
}
