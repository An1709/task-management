import type { FieldError } from '../api/types'
import type { ProjectQueryError } from '../project/projectApi'

export type MemberFieldErrors = Partial<Record<'email' | 'role', string>>

export function isMemberQueryError(error: unknown): error is ProjectQueryError {
  if (typeof error !== 'object' || error === null) {
    return false
  }

  const candidate = error as Partial<ProjectQueryError>
  return (
    typeof candidate.status === 'number' &&
    typeof candidate.data === 'object' &&
    candidate.data !== null &&
    typeof candidate.data.code === 'string'
  )
}

export function memberFieldErrorsFrom(error: unknown): MemberFieldErrors {
  if (!isMemberQueryError(error)) {
    return {}
  }

  const fieldErrors = error.data.details.field_errors
  if (!Array.isArray(fieldErrors)) {
    return {}
  }

  return fieldErrors.reduce<MemberFieldErrors>((errors, fieldError: FieldError) => {
    if (fieldError.field === 'email' || fieldError.field === 'role') {
      errors[fieldError.field] = fieldError.message
    }
    return errors
  }, {})
}

export function memberErrorMessage(error: unknown) {
  if (!isMemberQueryError(error)) {
    return 'We could not complete that request. Please try again.'
  }

  switch (error.data.code) {
    case 'MEMBER_ALREADY_EXISTS':
      return 'This user is already a member of the project.'
    case 'USER_NOT_FOUND':
      return 'No Task Management account was found for that email address.'
    case 'MEMBER_NOT_FOUND':
      return 'This project member could not be found.'
    case 'OWNER_TRANSFER_REQUIRED':
      return 'Transfer project ownership before changing or removing the Owner.'
    case 'PROJECT_NOT_FOUND':
      return 'This project could not be found or is no longer available.'
    case 'FORBIDDEN':
      return 'Only the Project Owner can manage members.'
    case 'INVALID_PAGINATION':
      return 'The requested member page is invalid.'
    default:
      return error.data.message
  }
}
