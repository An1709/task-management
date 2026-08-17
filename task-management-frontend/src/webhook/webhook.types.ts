export type WebhookProvider = 'SLACK'
export type WebhookEventType = 'TASK_DONE' | 'NEW_COMMENT'
export type WebhookEventStatus = 'PENDING' | 'PROCESSED' | 'FAILED'
export type WebhookDeliveryStatus = 'PENDING' | 'SUCCESS' | 'FAILED'

export interface WebhookSubscription {
  id: string
  project_id: string
  provider: WebhookProvider
  webhook_url: string
  event_type: WebhookEventType
  is_active: boolean
  created_by: string
  created_at: string
  updated_at: string
}

export interface CreateWebhookSubscriptionInput {
  event_type: WebhookEventType
  is_active: boolean
  webhook_url: string
}

export type UpdateWebhookSubscriptionInput = CreateWebhookSubscriptionInput

export interface WebhookEvent {
  id: string
  project_id: string
  event_type: WebhookEventType
  payload: unknown
  status: WebhookEventStatus
  created_at: string
  processed_at: string | null
}

export interface WebhookEventPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: WebhookEvent[]
}

export interface WebhookEventListParams {
  projectId: string
  start_at: number
  max_results: number
  event_type?: WebhookEventType
  status?: WebhookEventStatus
}

export interface WebhookDeliveryLog {
  id: string
  webhook_event_id: string
  webhook_subscription_id: string
  request_payload: unknown
  response_status: number | null
  response_body: string | null
  status: WebhookDeliveryStatus
  error_message: string | null
  attempt_count: number
  next_retry_at: string | null
  delivered_at: string | null
  created_at: string
}
