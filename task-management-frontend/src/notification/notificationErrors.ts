import type { ProjectQueryError } from '../project/projectApi'

export function isNotificationQueryError(error: unknown): error is ProjectQueryError {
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

export function notificationErrorMessage(
  error: unknown,
  action = 'complete that notification request',
) {
  if (!isNotificationQueryError(error)) {
    return 'We could not complete that notification request. Please try again.'
  }

  switch (error.data.code) {
    case 'NOTIFICATION_NOT_FOUND':
      return 'This notification is no longer available. Refresh the list and try again.'
    case 'NOTIFICATION_RECIPIENT_INVALID':
      return 'This notification could not be assigned to a valid recipient.'
    case 'INVALID_EMAIL_NOTIFICATION_STATUS':
      return 'Choose a valid email delivery status.'
    case 'EMAIL_DELIVERY_FAILED':
      return 'Email delivery failed. Check the delivery log for details.'
    case 'FORBIDDEN':
      return 'You do not have permission to perform this notification action.'
    case 'UNAUTHORIZED':
      return 'Your session has expired. Sign in again to view notifications.'
    case 'NETWORK_ERROR':
    case 'REQUEST_FAILED':
      return 'Unable to reach Task Management. Check your connection and try again.'
    case 'INTERNAL_SERVER_ERROR':
      return `The server could not ${action}. Please try again.`
    default:
      return error.data.message
  }
}

export function notificationErrorReference(error: unknown) {
  return isNotificationQueryError(error) ? error.data.request_id : undefined
}
