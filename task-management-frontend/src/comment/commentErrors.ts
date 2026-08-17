import type { FieldError } from '../api/types'
import type { ProjectQueryError } from '../project/projectApi'

export function isCommentQueryError(error: unknown): error is ProjectQueryError {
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

export function commentFieldError(error: unknown, field: string) {
  if (!isCommentQueryError(error)) {
    return null
  }

  const fieldErrors = error.data.details.field_errors
  if (!Array.isArray(fieldErrors)) {
    return null
  }

  return fieldErrors.find((fieldError: FieldError) => fieldError.field === field)?.message ?? null
}

export function commentContentError(error: unknown) {
  return commentFieldError(error, 'content')
}

export function commentErrorMessage(error: unknown) {
  if (!isCommentQueryError(error)) {
    return 'We could not complete that comment request. Please try again.'
  }

  switch (error.data.code) {
    case 'COMMENT_NOT_FOUND':
      return 'This comment could not be found or has already been deleted.'
    case 'COMMENT_PARENT_NOT_FOUND':
      return 'The comment you replied to is no longer available. Refresh the discussion and try again.'
    case 'COMMENT_REPLY_DEPTH_EXCEEDED':
      return 'This reply could not be attached to the thread. Refresh the discussion and try again.'
    case 'COMMENT_PARENT_TASK_MISMATCH':
      return 'That reply belongs to a different task and cannot be added here.'
    case 'COMMENT_MENTION_NOT_PROJECT_MEMBER':
      return 'One or more mentioned people are no longer active project members.'
    case 'TASK_NOT_FOUND':
      return 'This task could not be found or is no longer available.'
    case 'INVALID_PAGINATION':
      return 'The requested comment page is invalid.'
    case 'COMMENT_CREATE_FORBIDDEN':
      return 'Only project Owners and Editors can add comments.'
    case 'COMMENT_UPDATE_FORBIDDEN':
      return 'Only the comment author can edit this comment.'
    case 'COMMENT_DELETE_FORBIDDEN':
      return 'Only the comment author or project Owner can delete this comment.'
    case 'FORBIDDEN':
      return 'You do not have permission to perform this comment action.'
    case 'NETWORK_ERROR':
      return 'Unable to reach Task Management. Check your connection and try again.'
    default:
      return error.data.message
  }
}
