export type NotificationType =
  | 'TASK_ASSIGNED'
  | 'TASK_STATUS_CHANGED'
  | 'NEW_COMMENT'
  | 'WEBHOOK_DELIVERY_FAILED'
  | 'COMMENT_MENTION'
  | 'TASK_STATUS_TRANSITION_REQUESTED'
  | 'TASK_STATUS_TRANSITION_APPROVED'
  | 'TASK_STATUS_TRANSITION_REJECTED'

export type EmailNotificationStatus = 'PENDING' | 'SENT' | 'FAILED'

export interface Notification {
  id: string
  recipient_id: string
  type: NotificationType
  title: string
  message: string
  related_project_id: string | null
  related_task_id: string | null
  related_comment_id: string | null
  is_read: boolean
  created_at: string
  read_at: string | null
}

export interface NotificationPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: Notification[]
}

export interface NotificationListParams {
  is_read?: boolean
  max_results: number
  start_at: number
}

export interface EmailNotification {
  id: string
  recipient_id: string
  notification_id: string | null
  task_id: string | null
  type: NotificationType
  subject: string
  content: string
  status: EmailNotificationStatus
  error_message: string | null
  sent_at: string | null
  created_at: string
  updated_at: string
}

export interface EmailNotificationPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: EmailNotification[]
}

export interface EmailNotificationListParams {
  max_results: number
  start_at: number
  status?: EmailNotificationStatus
}
