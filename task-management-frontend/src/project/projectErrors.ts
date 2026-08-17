import type { FieldError } from '../api/types'
import type { ProjectQueryError } from './projectApi'

export type ProjectFieldErrors = Partial<Record<'description' | 'name', string>>

export interface ProjectRouteFeedback {
  message: string
  retryable: boolean
  title: string
}

export function isProjectQueryError(error: unknown): error is ProjectQueryError {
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

export function projectFieldErrorsFrom(error: unknown): ProjectFieldErrors {
  if (!isProjectQueryError(error)) {
    return {}
  }

  const fieldErrors = error.data.details.field_errors
  if (!Array.isArray(fieldErrors)) {
    return {}
  }

  return fieldErrors.reduce<ProjectFieldErrors>((errors, fieldError: FieldError) => {
    if (fieldError.field === 'name' || fieldError.field === 'description') {
      errors[fieldError.field] = fieldError.message
    }
    return errors
  }, {})
}

export function projectErrorMessage(error: unknown) {
  if (!isProjectQueryError(error)) {
    return 'We could not complete that request. Please try again.'
  }

  switch (error.data.code) {
    case 'PROJECT_NOT_FOUND':
      return 'This project could not be found or is no longer available.'
    case 'FORBIDDEN':
      return 'You do not have permission to perform this project action.'
    case 'INVALID_PAGINATION':
      return 'The requested project page is invalid.'
    default:
      return error.data.message
  }
}

export function projectRouteFeedback(error: unknown): ProjectRouteFeedback {
  if (!isProjectQueryError(error)) {
    return {
      message: 'We could not reach Task Management. Check your connection and try again.',
      retryable: true,
      title: 'Connection problem',
    }
  }

  switch (error.data.code) {
    case 'PROJECT_NOT_FOUND':
      return {
        message: 'You may not have access to this project, or it may have been removed.',
        retryable: false,
        title: 'Project unavailable',
      }
    case 'UNAUTHORIZED':
      return {
        message: 'Your session has expired. Please sign in again.',
        retryable: false,
        title: 'Session expired',
      }
    case 'FORBIDDEN':
      return {
        message: 'You do not have permission to perform this action.',
        retryable: false,
        title: 'Permission denied',
      }
    case 'NETWORK_ERROR':
    case 'REQUEST_FAILED':
      return {
        message: 'We could not reach Task Management. Check your connection and try again.',
        retryable: true,
        title: 'Connection problem',
      }
    case 'INTERNAL_SERVER_ERROR':
      return {
        message: 'Task Management encountered an unexpected error. Please try again.',
        retryable: true,
        title: 'Something went wrong',
      }
    default:
      return {
        message: error.data.message,
        retryable: error.status >= 500,
        title: 'Project unavailable',
      }
  }
}
