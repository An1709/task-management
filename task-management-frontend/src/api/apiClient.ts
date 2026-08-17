import {
  ApiClientError,
  type ApiErrorDetails,
  type FieldError,
} from './types'

const API_CONTEXT_PATH = '/api/v1'
const GENERIC_ERROR_CODE = 'REQUEST_FAILED'
const GENERIC_ERROR_MESSAGE = 'We could not complete that request. Please try again.'

export interface AuthSessionAdapter {
  getAccessToken: () => string | null
  renewAccessToken: () => Promise<string | null>
  clearSession: () => void
}

export interface ApiRequestOptions {
  body?: unknown
  headers?: HeadersInit
  method?: string
  requiresAuth?: boolean
  signal?: AbortSignal
  skipAuthRefresh?: boolean
}

let authSessionAdapter: AuthSessionAdapter | null = null
let inFlightRenewal: Promise<string | null> | null = null

export function configureAuthSession(adapter: AuthSessionAdapter | null) {
  authSessionAdapter = adapter
}

function apiBaseUrl() {
  const configuredBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim().replace(/\/+$/, '')

  if (!configuredBaseUrl) {
    return API_CONTEXT_PATH
  }

  return configuredBaseUrl.endsWith(API_CONTEXT_PATH)
    ? configuredBaseUrl
    : `${configuredBaseUrl}${API_CONTEXT_PATH}`
}

export function buildApiUrl(path: string) {
  const route = path.startsWith(API_CONTEXT_PATH)
    ? path.slice(API_CONTEXT_PATH.length)
    : path
  const normalizedRoute = route.startsWith('/') ? route : `/${route}`

  return `${apiBaseUrl()}${normalizedRoute}`
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function isFieldError(value: unknown): value is FieldError {
  return (
    isRecord(value) &&
    typeof value.field === 'string' &&
    typeof value.code === 'string' &&
    typeof value.message === 'string'
  )
}

function normalizeDetails(value: unknown): ApiErrorDetails {
  if (!isRecord(value)) {
    return {}
  }

  const fieldErrors = Array.isArray(value.field_errors)
    ? value.field_errors.filter(isFieldError)
    : undefined

  return fieldErrors ? { ...value, field_errors: fieldErrors } : { ...value }
}

function safeServerMessage(code: string, value: unknown) {
  if (
    typeof value !== 'string' ||
    value.length === 0 ||
    value.length > 240 ||
    !/^[A-Z][A-Z0-9_]*$/.test(code) ||
    /(exception|stack trace|select\s|insert\s|update\s|delete\s|\bat\s+\w+\.|authorization|cookie|token)/i.test(
      value,
    )
  ) {
    return GENERIC_ERROR_MESSAGE
  }

  return value
}

export function normalizeApiError(payload: unknown, status: number) {
  if (isRecord(payload) && payload.success === false && typeof payload.code === 'string') {
    return new ApiClientError({
      code: payload.code,
      message: safeServerMessage(payload.code, payload.message),
      status,
      details: normalizeDetails(payload.details),
      requestId: typeof payload.request_id === 'string' ? payload.request_id : undefined,
    })
  }

  return new ApiClientError({
    code: GENERIC_ERROR_CODE,
    message: GENERIC_ERROR_MESSAGE,
    status,
  })
}

async function responsePayload(response: Response): Promise<unknown> {
  if (response.status === 204) {
    return undefined
  }

  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) {
    return undefined
  }

  try {
    return await response.json()
  } catch {
    return undefined
  }
}

async function renewAccessToken() {
  if (!authSessionAdapter) {
    return null
  }

  if (!inFlightRenewal) {
    inFlightRenewal = authSessionAdapter
      .renewAccessToken()
      .catch(() => null)
      .finally(() => {
        inFlightRenewal = null
      })
  }

  return inFlightRenewal
}

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {},
  hasRetried = false,
): Promise<T> {
  const requiresAuth = options.requiresAuth ?? true
  const tokenUsedForRequest = requiresAuth ? authSessionAdapter?.getAccessToken() ?? null : null
  const headers = new Headers(options.headers)
  const isMultipartBody = options.body instanceof FormData

  if (options.body !== undefined && !isMultipartBody) {
    headers.set('Content-Type', 'application/json')
  }

  if (tokenUsedForRequest) {
    headers.set('Authorization', `Bearer ${tokenUsedForRequest}`)
  }

  let response: Response
  try {
    response = await fetch(buildApiUrl(path), {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined
        ? undefined
        : isMultipartBody
          ? (options.body as FormData)
          : JSON.stringify(options.body),
      credentials: 'include',
      signal: options.signal,
    })
  } catch {
    throw new ApiClientError({
      code: 'NETWORK_ERROR',
      message: 'Unable to reach Task Management. Please check your connection and try again.',
      status: 0,
    })
  }

  if (
    response.status === 401 &&
    requiresAuth &&
    !options.skipAuthRefresh &&
    !hasRetried
  ) {
    const currentToken = authSessionAdapter?.getAccessToken() ?? null
    const renewedToken =
      currentToken && currentToken !== tokenUsedForRequest
        ? currentToken
        : await renewAccessToken()

    if (renewedToken) {
      return apiRequest<T>(path, options, true)
    }

    authSessionAdapter?.clearSession()
  }

  const payload = await responsePayload(response)
  if (!response.ok) {
    throw normalizeApiError(payload, response.status)
  }

  if (response.status === 204) {
    return undefined as T
  }

  if (isRecord(payload) && payload.success === true && 'data' in payload) {
    return payload.data as T
  }

  throw new ApiClientError({
    code: GENERIC_ERROR_CODE,
    message: GENERIC_ERROR_MESSAGE,
    status: response.status,
  })
}
