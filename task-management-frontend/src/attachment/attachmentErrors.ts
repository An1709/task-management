import type { ProjectQueryError } from '../project/projectApi'

export function isAttachmentQueryError(error: unknown): error is ProjectQueryError {
  if (typeof error !== 'object' || error === null) {
    return false
  }

  const candidate = error as Partial<ProjectQueryError>
  return (
    typeof candidate.status === 'number'
    && typeof candidate.data === 'object'
    && candidate.data !== null
    && typeof candidate.data.code === 'string'
  )
}

export function attachmentErrorMessage(error: unknown) {
  if (!isAttachmentQueryError(error)) {
    return 'We could not complete that attachment request. Please try again.'
  }

  switch (error.data.code) {
    case 'FILE_REQUIRED':
      return 'Choose a file before uploading.'
    case 'FILE_SIZE_EXCEEDED':
      return 'Files must be 10 MB or smaller.'
    case 'FILE_TYPE_NOT_ALLOWED':
      return 'Choose a JPG, PNG, PDF, or DOCX file.'
    case 'ATTACHMENT_LIMIT_EXCEEDED':
      return 'This task already has the maximum of 5 active attachments.'
    case 'TASK_NOT_FOUND':
      return 'This task could not be found or is no longer available.'
    case 'FORBIDDEN':
      return 'You do not have permission to perform this attachment action.'
    case 'STORAGE_DELETE_FAILED':
      return 'The file could not be deleted from storage. Its attachment remains available.'
    case 'STORAGE_UNAVAILABLE':
      return 'Attachment storage is temporarily unavailable. Your file was not uploaded. Please try again shortly.'
    case 'NETWORK_ERROR':
      return 'Unable to reach Task Management. Check your connection and try again.'
    default:
      return error.data.message
  }
}
