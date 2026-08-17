import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useReducer,
  useRef,
  type PropsWithChildren,
} from 'react'
import { useDispatch } from 'react-redux'
import { configureAuthSession } from '../api/apiClient'
import type { AppDispatch } from '../app/store'
import { projectApi } from '../project/projectApi'
import { authApi } from './authApi'
import { AuthStatus } from './auth.types'
import type {
  LoginRequest,
  RegisterRequest,
  SafeUser,
  UpdateCurrentUserRequest,
} from './auth.types'

export interface AuthState {
  status: AuthStatus
  accessToken: string | null
  currentUser: SafeUser | null
}

type AuthAction =
  | { type: 'ACCESS_TOKEN_RECEIVED'; accessToken: string }
  | { type: 'AUTHENTICATED'; accessToken: string; currentUser: SafeUser }
  | { type: 'CURRENT_USER_UPDATED'; currentUser: SafeUser }
  | { type: 'CLEARED' }

const initialState: AuthState = {
  status: AuthStatus.CHECKING,
  accessToken: null,
  currentUser: null,
}

function authReducer(state: AuthState, action: AuthAction): AuthState {
  switch (action.type) {
    case 'ACCESS_TOKEN_RECEIVED':
      return { ...state, accessToken: action.accessToken }
    case 'AUTHENTICATED':
      return {
        status: AuthStatus.AUTHENTICATED,
        accessToken: action.accessToken,
        currentUser: action.currentUser,
      }
    case 'CURRENT_USER_UPDATED':
      return { ...state, currentUser: action.currentUser }
    case 'CLEARED':
      return { status: AuthStatus.UNAUTHENTICATED, accessToken: null, currentUser: null }
  }
}

interface AuthContextValue {
  state: AuthState
  login: (request: LoginRequest) => Promise<void>
  logout: () => Promise<void>
  refreshCurrentUser: (signal?: AbortSignal) => Promise<SafeUser>
  register: (request: RegisterRequest) => ReturnType<typeof authApi.register>
  updateCurrentUser: (request: UpdateCurrentUserRequest) => Promise<SafeUser>
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: PropsWithChildren) {
  const [state, dispatch] = useReducer(authReducer, initialState)
  const storeDispatch = useDispatch<AppDispatch>()
  const accessTokenRef = useRef<string | null>(null)
  const restorationStartedRef = useRef(false)

  const clearSession = useCallback(() => {
    accessTokenRef.current = null
    storeDispatch(projectApi.util.resetApiState())
    dispatch({ type: 'CLEARED' })
  }, [storeDispatch])

  const rememberAccessToken = useCallback((accessToken: string) => {
    accessTokenRef.current = accessToken
    dispatch({ type: 'ACCESS_TOKEN_RECEIVED', accessToken })
  }, [])

  const resolveCurrentUser = useCallback(async (accessToken: string) => {
    const currentUser = await authApi.getCurrentUser()
    storeDispatch(projectApi.util.resetApiState())
    dispatch({ type: 'AUTHENTICATED', accessToken, currentUser })
  }, [storeDispatch])

  const renewAccessToken = useCallback(async () => {
    try {
      const response = await authApi.refresh()
      rememberAccessToken(response.access_token)
      return response.access_token
    } catch {
      clearSession()
      return null
    }
  }, [clearSession, rememberAccessToken])

  useEffect(() => {
    configureAuthSession({
      getAccessToken: () => accessTokenRef.current,
      renewAccessToken,
      clearSession,
    })

    return () => configureAuthSession(null)
  }, [clearSession, renewAccessToken])

  const restoreSession = useCallback(async () => {
    try {
      const response = await authApi.refresh()
      rememberAccessToken(response.access_token)
      await resolveCurrentUser(response.access_token)
    } catch {
      clearSession()
    }
  }, [clearSession, rememberAccessToken, resolveCurrentUser])

  useEffect(() => {
    if (restorationStartedRef.current) {
      return
    }

    restorationStartedRef.current = true
    void restoreSession()
  }, [restoreSession])

  const login = useCallback(
    async (request: LoginRequest) => {
      try {
        const response = await authApi.login(request)
        rememberAccessToken(response.access_token)
        await resolveCurrentUser(response.access_token)
      } catch (error) {
        clearSession()
        throw error
      }
    },
    [clearSession, rememberAccessToken, resolveCurrentUser],
  )

  const logout = useCallback(async () => {
    await authApi.logout()
    clearSession()
  }, [clearSession])

  const register = useCallback((request: RegisterRequest) => authApi.register(request), [])

  const refreshCurrentUser = useCallback(async (signal?: AbortSignal) => {
    const currentUser = await authApi.getCurrentUser(signal)
    dispatch({ type: 'CURRENT_USER_UPDATED', currentUser })
    return currentUser
  }, [])

  const updateCurrentUser = useCallback(async (request: UpdateCurrentUserRequest) => {
    const currentUser = await authApi.updateCurrentUser(request)
    dispatch({ type: 'CURRENT_USER_UPDATED', currentUser })
    return currentUser
  }, [])

  const value = useMemo(
    () => ({ state, login, logout, refreshCurrentUser, register, updateCurrentUser }),
    [login, logout, refreshCurrentUser, register, state, updateCurrentUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const context = useContext(AuthContext)

  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider.')
  }

  return context
}
