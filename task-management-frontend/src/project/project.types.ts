export type ProjectRole = 'OWNER' | 'EDITOR' | 'VIEWER'

export interface Project {
  id: string
  name: string
  description: string | null
  owner_id: string
  created_at: string
  updated_at: string
  deleted_at: string | null
}

export interface ProjectPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: Project[]
}

export interface ProjectListParams {
  keyword?: string
  start_at: number
  max_results: number
}

export interface ProjectInput {
  name: string
  description: string | null
}

export interface TransferProjectOwnershipInput {
  new_owner_id: string
}
