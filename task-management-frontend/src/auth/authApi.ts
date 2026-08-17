import { apiRequest } from '../api/apiClient'
import type {
  AccessTokenResponse,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  SafeUser,
  UpdateCurrentUserRequest,
} from './auth.types'

export const authApi = {
  register: (request: RegisterRequest) =>
    apiRequest<SafeUser>('/auth/register', {
      method: 'POST',
      body: request,
      requiresAuth: false,
      skipAuthRefresh: true,
    }),

  login: (request: LoginRequest) =>
    apiRequest<LoginResponse>('/auth/login', {
      method: 'POST',
      body: request,
      requiresAuth: false,
      skipAuthRefresh: true,
    }),

  refresh: () =>
    apiRequest<AccessTokenResponse>('/auth/refresh', {
      method: 'POST',
      requiresAuth: false,
      skipAuthRefresh: true,
    }),

  logout: () =>
    apiRequest<void>('/auth/logout', {
      method: 'POST',
      requiresAuth: false,
      skipAuthRefresh: true,
    }),

  getCurrentUser: (signal?: AbortSignal) =>
    apiRequest<SafeUser>('/users/me', { signal }),

  updateCurrentUser: (request: UpdateCurrentUserRequest) =>
    apiRequest<SafeUser>('/users/me', {
      method: 'PUT',
      body: request,
    }),
}
