import { ApiClientError } from '../api/types'

export type AuthFormErrors = Record<string, string | undefined>

export interface AuthDisplayError {
  message: string
  requestId?: string
}

export function fieldErrorsFrom(error: unknown): AuthFormErrors {
  if (!(error instanceof ApiClientError)) {
    return {}
  }

  return Object.fromEntries(
    (error.details.field_errors ?? []).map((fieldError) => [fieldError.field, fieldError.message]),
  )
}

export function globalErrorFrom(error: unknown) {
  if (!(error instanceof ApiClientError)) {
    return { message: 'We could not complete that request. Please try again.' }
  }

  if (error.code === 'VALIDATION_ERROR' && (error.details.field_errors?.length ?? 0) > 0) {
    return null
  }

  const messages: Record<string, string> = {
    ACCOUNT_INACTIVE: 'This account is inactive. Contact support if you need help.',
    EMAIL_ALREADY_EXISTS: 'An account already exists for this email address.',
    INVALID_CREDENTIALS: 'Email or password is incorrect.',
  }

  return {
    message: messages[error.code] ?? 'We could not complete that request. Please try again.',
    requestId: error.requestId,
  }
}

export function logoutErrorFrom(error: unknown): AuthDisplayError {
  if (!(error instanceof ApiClientError)) {
    return { message: 'Unable to sign out. Please try again.' }
  }

  if (error.code === 'NETWORK_ERROR' || error.code === 'REQUEST_FAILED') {
    return { message: 'Unable to sign out. Please try again.' }
  }

  return { message: error.message, requestId: error.requestId }
}
