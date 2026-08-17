import type { FieldError } from '../api/types'
import { isProjectQueryError } from '../project/projectErrors'

export type WebhookFieldErrors = Partial<Record<'event_type' | 'webhook_url', string>>

export function webhookFieldErrorsFrom(error: unknown): WebhookFieldErrors {
  if (!isProjectQueryError(error) || !Array.isArray(error.data.details.field_errors)) {
    return {}
  }

  return error.data.details.field_errors.reduce<WebhookFieldErrors>((errors, fieldError: FieldError) => {
    if (fieldError.field === 'event_type' || fieldError.field === 'webhook_url') {
      errors[fieldError.field] = fieldError.message
    }
    return errors
  }, {})
}

export function webhookErrorMessage(error: unknown, action: string) {
  if (!isProjectQueryError(error)) {
    return `We could not ${action}. Please check your connection and try again.`
  }

  switch (error.data.code) {
    case 'FORBIDDEN':
      return 'You do not have permission to manage webhooks for this project.'
    case 'WEBHOOK_SUBSCRIPTION_ALREADY_EXISTS':
      return 'This project already has a Slack webhook for that event.'
    case 'WEBHOOK_URL_INVALID':
      return 'Enter a valid HTTPS webhook URL.'
    case 'SLACK_WEBHOOK_URL_INVALID':
      return 'Enter a valid Slack incoming webhook URL.'
    case 'INVALID_WEBHOOK_EVENT_TYPE':
      return 'Choose a supported event type.'
    case 'WEBHOOK_RETRY_NOT_ALLOWED':
      return 'This delivery cannot be retried yet.'
    case 'NETWORK_ERROR':
    case 'REQUEST_FAILED':
      return 'We could not reach Task Management. Check your connection and try again.'
    default:
      return error.data.message
  }
}
