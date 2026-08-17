import { useRef, useState, type KeyboardEvent } from 'react'
import { notificationErrorMessage, notificationErrorReference } from './notificationErrors'
import {
  useGetEmailNotificationsQuery,
  useGetNotificationsQuery,
  useMarkNotificationReadMutation,
} from './notificationApi'
import type {
  EmailNotification,
  EmailNotificationStatus,
  Notification,
  NotificationType,
} from './notification.types'
import './Notification.css'

const PAGE_SIZE = 20

type NotificationFilter = 'ALL' | 'UNREAD' | 'READ'
type NotificationTab = 'IN_APP' | 'EMAIL'

function notificationTypeLabel(type: NotificationType) {
  switch (type) {
    case 'TASK_ASSIGNED':
      return 'Task assigned'
    case 'TASK_STATUS_CHANGED':
      return 'Task status changed'
    case 'NEW_COMMENT':
      return 'New comment'
    case 'WEBHOOK_DELIVERY_FAILED':
      return 'Webhook delivery failed'
    case 'COMMENT_MENTION':
      return 'Comment mention'
    case 'TASK_STATUS_TRANSITION_REQUESTED':
      return 'Task transition requested'
    case 'TASK_STATUS_TRANSITION_APPROVED':
      return 'Task transition approved'
    case 'TASK_STATUS_TRANSITION_REJECTED':
      return 'Task transition rejected'
  }
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

function emailStatusLabel(status: EmailNotificationStatus) {
  return status.charAt(0) + status.slice(1).toLowerCase()
}

function paginationSummary(startAt: number, itemCount: number, total: number) {
  if (total === 0) {
    return 'No records to show'
  }
  return `Showing ${startAt + 1}-${Math.min(startAt + itemCount, total)} of ${total}`
}

function NotificationSkeleton() {
  return (
    <div aria-busy="true" aria-label="Loading notifications" className="notification-list-skeleton">
      <div />
      <div />
      <div />
    </div>
  )
}

function NotificationRow({
  notification,
  markingRead,
  onMarkRead,
  onOpenTask,
}: {
  notification: Notification
  markingRead: boolean
  onMarkRead: (notification: Notification) => void
  onOpenTask: (notification: Notification) => void
}) {
  return (
    <li className={`notification-item${notification.is_read ? '' : ' notification-item-unread'}`}>
      <span aria-hidden="true" className="notification-type-indicator" />
      <div className="notification-item-copy">
        <div className="notification-item-heading">
          <strong>{notification.title}</strong>
          {!notification.is_read ? <span className="notification-unread-label">Unread</span> : null}
        </div>
        <p>{notification.message}</p>
        <div className="notification-item-meta">
          <span>{notificationTypeLabel(notification.type)}</span>
          <span>{formatDate(notification.created_at)}</span>
        </div>
      </div>
      <div className="notification-item-actions">
        {!notification.is_read ? (
          <button
            className="notification-mark-read"
            disabled={markingRead}
            onClick={() => onMarkRead(notification)}
            type="button"
          >
            {markingRead ? 'Marking...' : 'Mark as read'}
          </button>
        ) : null}
        {notification.related_project_id && notification.related_task_id ? (
          <button className="secondary-action" onClick={() => onOpenTask(notification)} type="button">
            Open task
          </button>
        ) : null}
      </div>
    </li>
  )
}

function EmailNotificationRow({ emailNotification }: { emailNotification: EmailNotification }) {
  return (
    <li className="email-notification-item">
      <div className="email-notification-item-heading">
        <strong>{emailNotification.subject}</strong>
        <span className={`email-status-badge email-status-${emailNotification.status.toLowerCase()}`}>
          {emailStatusLabel(emailNotification.status)}
        </span>
      </div>
      <p>{emailNotification.content}</p>
      <div className="notification-item-meta">
        <span>{notificationTypeLabel(emailNotification.type)}</span>
        <span>{emailNotification.sent_at ? `Sent ${formatDate(emailNotification.sent_at)}` : `Queued ${formatDate(emailNotification.created_at)}`}</span>
      </div>
      {emailNotification.error_message ? (
        <p className="email-notification-error" role="status">{emailNotification.error_message}</p>
      ) : null}
    </li>
  )
}

export function NotificationCenterPage({ onNavigate }: { onNavigate: (path: string) => void }) {
  const [activeTab, setActiveTab] = useState<NotificationTab>('IN_APP')
  const [notificationFilter, setNotificationFilter] = useState<NotificationFilter>('ALL')
  const [emailStatus, setEmailStatus] = useState<EmailNotificationStatus | 'ALL'>('ALL')
  const [notificationStartAt, setNotificationStartAt] = useState(0)
  const [emailStartAt, setEmailStartAt] = useState(0)
  const [actionError, setActionError] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const inAppTabRef = useRef<HTMLButtonElement>(null)
  const emailTabRef = useRef<HTMLButtonElement>(null)
  const notificationQuery = useGetNotificationsQuery({
    is_read: notificationFilter === 'ALL' ? undefined : notificationFilter === 'READ',
    max_results: PAGE_SIZE,
    start_at: notificationStartAt,
  }, { skip: activeTab !== 'IN_APP' })
  const emailQuery = useGetEmailNotificationsQuery({
    max_results: PAGE_SIZE,
    start_at: emailStartAt,
    status: emailStatus === 'ALL' ? undefined : emailStatus,
  }, { skip: activeTab !== 'EMAIL' })
  const [markNotificationRead, markReadResult] = useMarkNotificationReadMutation()

  const selectTab = (tab: NotificationTab) => {
    setActionError(null)
    setFeedback(null)
    setActiveTab(tab)
  }

  const handleTabKeyDown = (event: KeyboardEvent<HTMLButtonElement>) => {
    if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) {
      return
    }
    event.preventDefault()
    const nextTab = event.key === 'ArrowLeft' || event.key === 'Home' ? 'IN_APP' : 'EMAIL'
    selectTab(nextTab)
    if (nextTab === 'IN_APP') {
      inAppTabRef.current?.focus()
    } else {
      emailTabRef.current?.focus()
    }
  }

  const selectNotificationFilter = (filter: NotificationFilter) => {
    setActionError(null)
    setFeedback(null)
    setNotificationFilter(filter)
    setNotificationStartAt(0)
  }

  const selectEmailStatus = (status: EmailNotificationStatus | 'ALL') => {
    setActionError(null)
    setEmailStatus(status)
    setEmailStartAt(0)
  }

  const handleMarkRead = async (notification: Notification) => {
    setActionError(null)
    setFeedback(null)
    try {
      await markNotificationRead(notification.id).unwrap()
      setFeedback('Notification marked as read.')
    } catch (error) {
      setActionError(notificationErrorMessage(error, 'mark this notification as read'))
    }
  }

	const handleOpenTask = (notification: Notification) => {
		if (!notification.related_project_id || !notification.related_task_id) {
			return
		}
		const tab = notification.type === 'NEW_COMMENT' || notification.type === 'COMMENT_MENTION'
			? 'discussion'
			: 'workflow'
		onNavigate(`/projects/${notification.related_project_id}/tasks?task_id=${notification.related_task_id}&tab=${tab}`)
	}

  const notifications = notificationQuery.data?.items ?? []
  const emailNotifications = emailQuery.data?.items ?? []

  return (
    <section className="notification-center" aria-labelledby="notification-center-title">
      <div className="page-heading notification-page-heading">
        <div>
          <p className="page-context">Notification center</p>
          <h1 id="notification-center-title">Keep up with your work</h1>
          <p>Review your own task and discussion updates, then mark them as read when you are ready.</p>
        </div>
      </div>

      <div className="notification-tabs" role="tablist" aria-label="Notification views">
        <button
          aria-controls="in-app-notifications-panel"
          aria-selected={activeTab === 'IN_APP'}
          className={activeTab === 'IN_APP' ? 'notification-tab notification-tab-active' : 'notification-tab'}
          id="in-app-notifications-tab"
          onClick={() => selectTab('IN_APP')}
          onKeyDown={handleTabKeyDown}
          ref={inAppTabRef}
          role="tab"
          tabIndex={activeTab === 'IN_APP' ? 0 : -1}
          type="button"
        >
          In-app notifications
        </button>
        <button
          aria-controls="email-notifications-panel"
          aria-selected={activeTab === 'EMAIL'}
          className={activeTab === 'EMAIL' ? 'notification-tab notification-tab-active' : 'notification-tab'}
          id="email-notifications-tab"
          onClick={() => selectTab('EMAIL')}
          onKeyDown={handleTabKeyDown}
          ref={emailTabRef}
          role="tab"
          tabIndex={activeTab === 'EMAIL' ? 0 : -1}
          type="button"
        >
          Email delivery log
        </button>
      </div>

      {feedback ? <p className="notification-feedback" role="status">{feedback}</p> : null}
      {actionError ? <p className="notification-action-error" role="alert">{actionError}</p> : null}

      {activeTab === 'IN_APP' ? (
        <div
          aria-labelledby="in-app-notifications-tab"
          className="notification-surface"
          id="in-app-notifications-panel"
          role="tabpanel"
        >
          <div className="notification-surface-heading">
            <div>
              <h2>In-app notifications</h2>
              <p>{notificationQuery.data ? `${notificationQuery.data.total} notification${notificationQuery.data.total === 1 ? '' : 's'}` : 'Your updates appear here.'}</p>
            </div>
            <label className="notification-filter-label">
              <span>Show</span>
              <select
                onChange={(event) => selectNotificationFilter(event.target.value as NotificationFilter)}
                value={notificationFilter}
              >
                <option value="ALL">All notifications</option>
                <option value="UNREAD">Unread only</option>
                <option value="READ">Read only</option>
              </select>
            </label>
          </div>

          {notificationQuery.isFetching && !notificationQuery.data ? <NotificationSkeleton /> : null}
          {notificationQuery.error && !notificationQuery.data ? (
            <div className="notification-load-error" role="alert">
              <p>{notificationErrorMessage(notificationQuery.error, 'load notifications')}</p>
              {notificationErrorReference(notificationQuery.error) ? (
                <p className="notification-error-reference">
                  Reference: {notificationErrorReference(notificationQuery.error)}
                </p>
              ) : null}
              <button className="secondary-action" onClick={() => void notificationQuery.refetch()} type="button">Try again</button>
            </div>
          ) : null}
          {!notificationQuery.isFetching && !notificationQuery.error && notifications.length === 0 ? (
            <p className="notification-empty-state">You have no {notificationFilter === 'ALL' ? '' : notificationFilter.toLowerCase() + ' '}notifications right now.</p>
          ) : null}
          {notifications.length > 0 ? (
            <ul aria-label="Your notifications" className="notification-list">
              {notifications.map((notification) => (
                <NotificationRow
                  key={notification.id}
                  markingRead={markReadResult.isLoading}
                  notification={notification}
                  onMarkRead={(target) => void handleMarkRead(target)}
					onOpenTask={handleOpenTask}
                />
              ))}
            </ul>
          ) : null}
          {notificationQuery.data ? (
            <div className="notification-pagination" aria-label="Notification pagination">
              <button
                className="secondary-action"
                disabled={notificationStartAt === 0 || notificationQuery.isFetching}
                onClick={() => setNotificationStartAt((current) => Math.max(0, current - PAGE_SIZE))}
                type="button"
              >
                Previous
              </button>
              <span>{paginationSummary(notificationStartAt, notifications.length, notificationQuery.data.total)}</span>
              <button
                className="secondary-action"
                disabled={notificationQuery.data.is_last || notificationQuery.isFetching}
                onClick={() => setNotificationStartAt((current) => current + PAGE_SIZE)}
                type="button"
              >
                Next
              </button>
            </div>
          ) : null}
        </div>
      ) : (
        <div
          aria-labelledby="email-notifications-tab"
          className="notification-surface"
          id="email-notifications-panel"
          role="tabpanel"
        >
          <div className="notification-surface-heading">
            <div>
              <h2>Email delivery log</h2>
              <p>{emailQuery.data ? `${emailQuery.data.total} delivery record${emailQuery.data.total === 1 ? '' : 's'}` : 'Your email delivery records appear here.'}</p>
            </div>
            <label className="notification-filter-label">
              <span>Status</span>
              <select
                onChange={(event) => selectEmailStatus(event.target.value as EmailNotificationStatus | 'ALL')}
                value={emailStatus}
              >
                <option value="ALL">All statuses</option>
                <option value="PENDING">Pending</option>
                <option value="SENT">Sent</option>
                <option value="FAILED">Failed</option>
              </select>
            </label>
          </div>

          {emailQuery.isFetching && !emailQuery.data ? <NotificationSkeleton /> : null}
          {emailQuery.error && !emailQuery.data ? (
            <div className="notification-load-error" role="alert">
              <p>{notificationErrorMessage(emailQuery.error, 'load the email delivery log')}</p>
              {notificationErrorReference(emailQuery.error) ? (
                <p className="notification-error-reference">
                  Reference: {notificationErrorReference(emailQuery.error)}
                </p>
              ) : null}
              <button className="secondary-action" onClick={() => void emailQuery.refetch()} type="button">Try again</button>
            </div>
          ) : null}
          {!emailQuery.isFetching && !emailQuery.error && emailNotifications.length === 0 ? (
            <p className="notification-empty-state">You have no {emailStatus === 'ALL' ? '' : emailStatus.toLowerCase() + ' '}email delivery records right now.</p>
          ) : null}
          {emailNotifications.length > 0 ? (
            <ul aria-label="Your email delivery records" className="email-notification-list">
              {emailNotifications.map((emailNotification) => (
                <EmailNotificationRow emailNotification={emailNotification} key={emailNotification.id} />
              ))}
            </ul>
          ) : null}
          {emailQuery.data ? (
            <div className="notification-pagination" aria-label="Email delivery log pagination">
              <button
                className="secondary-action"
                disabled={emailStartAt === 0 || emailQuery.isFetching}
                onClick={() => setEmailStartAt((current) => Math.max(0, current - PAGE_SIZE))}
                type="button"
              >
                Previous
              </button>
              <span>{paginationSummary(emailStartAt, emailNotifications.length, emailQuery.data.total)}</span>
              <button
                className="secondary-action"
                disabled={emailQuery.data.is_last || emailQuery.isFetching}
                onClick={() => setEmailStartAt((current) => current + PAGE_SIZE)}
                type="button"
              >
                Next
              </button>
            </div>
          ) : null}
        </div>
      )}
    </section>
  )
}
