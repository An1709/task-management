import type { FieldError } from '../api/types'
import type { ProjectQueryError } from '../project/projectApi'

export type TaskFieldErrors = Partial<Record<
  'assignee_ids' | 'description' | 'priority' | 'status' | 'title',
  string
>>

export function isTaskQueryError(error: unknown): error is ProjectQueryError {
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

export function taskFieldErrorsFrom(error: unknown): TaskFieldErrors {
  if (!isTaskQueryError(error)) {
    return {}
  }

  const fieldErrors = error.data.details.field_errors
  if (!Array.isArray(fieldErrors)) {
    return {}
  }

  return fieldErrors.reduce<TaskFieldErrors>((errors, fieldError: FieldError) => {
    if (
      fieldError.field === 'assignee_ids' ||
      fieldError.field === 'description' ||
      fieldError.field === 'priority' ||
      fieldError.field === 'status' ||
      fieldError.field === 'title'
    ) {
      errors[fieldError.field] = fieldError.message
    }
    return errors
  }, {})
}

export function taskErrorMessage(error: unknown) {
  if (!isTaskQueryError(error)) {
    return 'We could not complete that request. Please try again.'
  }

  switch (error.data.code) {
    case 'PROJECT_NOT_FOUND':
      return 'This project could not be found or is no longer available.'
    case 'TASK_NOT_FOUND':
      return 'This task could not be found or is no longer available.'
    case 'INVALID_PAGINATION':
      return 'The requested task page is invalid.'
    case 'INVALID_FILTER_VALUE':
      return 'One of the selected task filters is invalid.'
    case 'INVALID_SEARCH_KEYWORD':
      return 'Search cannot contain control characters.'
    case 'FORBIDDEN':
      return 'Only the current project owner or task creator can perform this task action.'
    case 'ASSIGNEE_NOT_PROJECT_MEMBER':
      return 'One or more selected assignees are no longer active project members.'
    case 'INVALID_TASK_STATUS_TRANSITION': {
      const allowedStatuses = error.data.details.allowed_next_statuses
      return Array.isArray(allowedStatuses) && allowedStatuses.length > 0
        ? `That transition is no longer available. Allowed next statuses: ${allowedStatuses.join(', ')}.`
        : 'That task status transition is not allowed.'
    }
    case 'TASK_VERSION_CONFLICT':
      return 'This task changed in another session. The latest version has been reloaded; review it before trying again.'
		case 'TASK_STATUS_TRANSITION_REQUEST_ALREADY_PENDING':
			return 'You already have a matching status transition request pending.'
		case 'TASK_STATUS_TRANSITION_REQUEST_ALREADY_REVIEWED':
			return 'This status transition request has already been reviewed.'
		case 'TASK_STATUS_TRANSITION_REQUEST_STALE':
			return 'This request is stale because the task has changed. Refresh the task before trying again.'
		case 'TASK_STATUS_TRANSITION_REQUEST_NOT_FOUND':
			return 'This status transition request is no longer available.'
    case 'CONFLICT':
      return 'You are already watching this task.'
    case 'NOT_FOUND':
      return 'You are not currently watching this task.'
    default:
      return error.data.message
  }
}
