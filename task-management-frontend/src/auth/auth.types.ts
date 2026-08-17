export enum AuthStatus {
  CHECKING = 'checking',
  AUTHENTICATED = 'authenticated',
  UNAUTHENTICATED = 'unauthenticated',
}

export type SystemRole = 'USER' | 'ADMIN'

export interface SafeUser {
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

export interface RegisterRequest {
  email: string
  password: string
  full_name: string
}

export interface LoginRequest {
  email: string
  password: string
}

export interface AccessTokenResponse {
  access_token: string
  token_type: 'Bearer'
  expires_in_seconds: number
}

export interface LoginResponse extends AccessTokenResponse {
  user: SafeUser
}

export interface UpdateCurrentUserRequest {
  full_name: string
  avatar_url: string | null
}
