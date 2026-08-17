import { ApiClientError } from '../api/types'

export type AdminFieldErrors = Partial<
  Record<'email' | 'full_name' | 'password' | 'new_password' | 'avatar_url' | 'system_role', string>
>

export function adminFieldErrorsFrom(error: unknown): AdminFieldErrors {
  if (!(error instanceof ApiClientError)) {
    return {}
  }

  const fieldErrors = error.details.field_errors
  if (!Array.isArray(fieldErrors)) {
    return error.code === 'EMAIL_ALREADY_EXISTS'
      ? { email: 'An account with this email already exists.' }
      : {}
  }

  return fieldErrors.reduce<AdminFieldErrors>((errors, fieldError) => {
    if (
      fieldError.field === 'email' ||
      fieldError.field === 'full_name' ||
      fieldError.field === 'password' ||
      fieldError.field === 'new_password' ||
      fieldError.field === 'avatar_url' ||
      fieldError.field === 'system_role'
    ) {
      errors[fieldError.field] = fieldError.message
    }
    return errors
  }, {})
}

export function adminErrorMessage(error: unknown) {
  if (!(error instanceof ApiClientError)) {
    return 'We could not complete that request. Please try again.'
  }

  switch (error.code) {
    case 'EMAIL_ALREADY_EXISTS':
      return 'Use a different email address and try again.'
    case 'ROOT_ADMIN_PROTECTED':
      return 'The Root Admin account is protected from this action.'
    case 'LAST_ACTIVE_ADMIN_REQUIRED':
      return 'At least one active administrator must remain.'
    case 'CANNOT_MODIFY_OWN_ADMIN_STATUS':
      return 'You cannot remove your own administrative access.'
    case 'ADMIN_ACCOUNT_REQUIRED':
      return 'Only the Root Admin can perform this action.'
    case 'FORBIDDEN':
      return 'You do not have permission to manage user accounts.'
    case 'USER_NOT_FOUND':
      return 'This account could not be found.'
    case 'INVALID_PAGINATION':
      return 'The requested account page is invalid.'
    case 'NETWORK_ERROR':
      return 'Task Management is unreachable. Check your connection and retry.'
    default:
      return 'We could not complete that request. Please try again.'
  }
}
