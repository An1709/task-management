import { apiRequest } from '../api/apiClient'
import type {
  AdminUser,
  AdminUserListParams,
  AdminUserPage,
  CreateAdminUserRequest,
  UpdateAdminUserRequest,
} from './adminUsers.types'
import type { SystemRole } from '../auth/auth.types'

function listQuery(params: AdminUserListParams) {
  const query = new URLSearchParams({
    start_at: String(params.start_at),
    max_results: String(params.max_results),
    sort_by: params.sort_by,
    sort_direction: params.sort_direction,
  })

  if (params.search) query.set('search', params.search)
  if (params.is_active !== undefined) query.set('is_active', String(params.is_active))
  if (params.system_role) query.set('system_role', params.system_role)
  if (params.is_root_admin !== undefined) query.set('is_root_admin', String(params.is_root_admin))

  return query.toString()
}

export const adminUsersApi = {
  list: (params: AdminUserListParams, signal?: AbortSignal) =>
    apiRequest<AdminUserPage>(`/admin/users?${listQuery(params)}`, { signal }),

  get: (userId: string, signal?: AbortSignal) =>
    apiRequest<AdminUser>(`/admin/users/${userId}`, { signal }),

  create: (request: CreateAdminUserRequest) =>
    apiRequest<AdminUser>('/admin/users', {
      method: 'POST',
      body: request,
    }),

  update: (userId: string, request: UpdateAdminUserRequest) =>
    apiRequest<AdminUser>(`/admin/users/${userId}`, {
      method: 'PATCH',
      body: request,
    }),

  updateStatus: (userId: string, isActive: boolean) =>
    apiRequest<AdminUser>(`/admin/users/${userId}/status`, {
      method: 'PATCH',
      body: { is_active: isActive },
    }),

  updateSystemRole: (userId: string, systemRole: SystemRole) =>
    apiRequest<AdminUser>(`/admin/users/${userId}/system-role`, {
      method: 'PATCH',
      body: { system_role: systemRole },
    }),

  resetPassword: (userId: string, newPassword: string) =>
    apiRequest<void>(`/admin/users/${userId}/password`, {
      method: 'PATCH',
      body: { new_password: newPassword },
    }),

  archive: (userId: string) =>
    apiRequest<void>(`/admin/users/${userId}`, {
      method: 'DELETE',
    }),
}
