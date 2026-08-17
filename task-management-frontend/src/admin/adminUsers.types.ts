import type { SystemRole } from '../auth/auth.types'

export interface AdminUser {
  id: string
  email: string
  full_name: string
  avatar_url: string | null
  is_active: boolean
  system_role: SystemRole
  is_root_admin: boolean
  created_at: string
  updated_at: string
}

export interface AdminUserPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: AdminUser[]
}

export interface AdminUserListParams {
  search?: string
  is_active?: boolean
  system_role?: SystemRole
  is_root_admin?: boolean
  start_at: number
  max_results: number
  sort_by: 'created_at' | 'updated_at' | 'email' | 'full_name'
  sort_direction: 'ASC' | 'DESC'
}

export interface CreateAdminUserRequest {
  email: string
  full_name: string
  password: string
  avatar_url?: string | null
  system_role?: SystemRole
  is_active?: boolean
}

export interface UpdateAdminUserRequest {
  email?: string
  full_name?: string
  avatar_url?: string | null
}

export type AdminUserAction =
  | { type: 'create' }
  | { type: 'view'; user: AdminUser }
  | { type: 'edit'; user: AdminUser }
  | { type: 'archive'; user: AdminUser }
  | { type: 'reactivate'; user: AdminUser }
