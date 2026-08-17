import { useMemo, useState } from 'react'
import { ProjectFeedback } from '../project/ProjectFeedback'
import { useGetProjectQuery } from '../project/projectApi'
import { projectRouteFeedback } from '../project/projectErrors'
import { ProjectSkeleton } from '../project/ProjectSkeleton'
import {
  useCreateWebhookSubscriptionMutation,
  useDeleteWebhookSubscriptionMutation,
  useGetWebhookDeliveryLogsQuery,
  useGetWebhookEventsQuery,
  useGetWebhookSubscriptionsQuery,
  useRetryWebhookDeliveryMutation,
  useUpdateWebhookSubscriptionMutation,
} from './webhookApi'
import { webhookErrorMessage, webhookFieldErrorsFrom, type WebhookFieldErrors } from './webhookErrors'
import type {
  WebhookDeliveryLog,
  WebhookDeliveryStatus,
  WebhookEvent,
  WebhookEventStatus,
  WebhookEventType,
  WebhookSubscription,
} from './webhook.types'

type FeedbackScope = 'history' | 'subscriptions'

interface WebhookFeedbackState {
  message: string
  scope: FeedbackScope
}

interface WebhookSettingsPageProps {
  currentUserId: string
  onNavigate: (path: string) => void
  projectId: string
}

interface WebhookFormState {
  eventType: WebhookEventType
  isActive: boolean
  webhookUrl: string
}

const initialFormState: WebhookFormState = {
  eventType: 'TASK_DONE',
  isActive: true,
  webhookUrl: '',
}

const WEBHOOK_EVENT_PAGE_SIZE = 20

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

function eventTypeLabel(eventType: WebhookEventType) {
  return eventType === 'TASK_DONE' ? 'Task completed' : 'New comment'
}

function eventStatusLabel(status: WebhookEventStatus | WebhookDeliveryStatus) {
  return status.charAt(0) + status.slice(1).toLowerCase()
}

function jsonPreview(value: unknown) {
  if (value === null || value === undefined) {
    return 'No payload recorded.'
  }

  try {
    return JSON.stringify(value, null, 2)
  } catch {
    return 'Payload could not be displayed.'
  }
}

function retryAvailability(log: WebhookDeliveryLog, currentSubscriptions?: WebhookSubscription[]) {
  if (log.status !== 'FAILED') {
    return { allowed: false, reason: 'Only failed deliveries can be retried.' }
  }
  if (log.error_message === 'Webhook destination is no longer active.') {
    return { allowed: false, reason: 'Webhook destination is no longer active.' }
  }
  if (currentSubscriptions) {
    const subscription = currentSubscriptions.find((item) => item.id === log.webhook_subscription_id)
    if (!subscription) {
      return { allowed: false, reason: 'Webhook destination is no longer active.' }
    }
    if (!subscription.is_active) {
      return { allowed: false, reason: 'Webhook destination is inactive.' }
    }
  }
  if (log.next_retry_at && new Date(log.next_retry_at).getTime() > Date.now()) {
    return {
      allowed: false,
      reason: `Retry available after ${formatDate(log.next_retry_at)}.`,
    }
  }
  return { allowed: true, reason: '' }
}

function validateWebhookUrl(value: string) {
  const normalized = value.trim()
  if (!normalized) {
    return 'Webhook URL is required.'
  }

  try {
    const url = new URL(normalized)
    if (url.protocol !== 'https:') {
      return 'Webhook URL must use HTTPS.'
    }
    if (url.hostname !== 'hooks.slack.com' || !/^\/services\/[^/]+\/[^/]+\/[^/]+\/?$/.test(url.pathname)) {
      return 'Enter a valid Slack incoming webhook URL.'
    }
  } catch {
    return 'Enter a valid HTTPS webhook URL.'
  }

  return undefined
}

function WebhookSkeleton() {
  return (
    <div aria-busy="true" aria-label="Loading webhook settings" className="webhook-skeleton">
      <div />
      <div />
      <div />
    </div>
  )
}

function RefreshWarning({
  isFetching,
  message,
  onRetry,
}: {
  isFetching: boolean
  message: string
  onRetry: () => void
}) {
  return (
    <div className="webhook-refresh-warning" role="status">
      <p>{message}</p>
      <button className="secondary-action" disabled={isFetching} onClick={onRetry} type="button">
        {isFetching ? 'Refreshing…' : 'Try refresh again'}
      </button>
    </div>
  )
}

function SubscriptionRow({
  disabled,
  onDelete,
  onEdit,
  subscription,
}: {
  disabled: boolean
  onDelete: (subscription: WebhookSubscription) => void
  onEdit: (subscription: WebhookSubscription) => void
  subscription: WebhookSubscription
}) {
  return (
    <li className="webhook-subscription-row">
      <div className="webhook-row-copy">
        <div className="webhook-row-heading">
          <strong>{eventTypeLabel(subscription.event_type)}</strong>
          <span className={`webhook-status-badge webhook-status-${subscription.is_active ? 'active' : 'inactive'}`}>
            {subscription.is_active ? 'Active' : 'Inactive'}
          </span>
        </div>
        <code className="webhook-url" title="The server masks webhook URLs in responses.">
          {subscription.webhook_url}
        </code>
        <span>Updated {formatDate(subscription.updated_at)}</span>
      </div>
      <div className="webhook-row-actions">
        <button className="secondary-action" disabled={disabled} onClick={() => onEdit(subscription)} type="button">
          Edit
        </button>
        <button className="danger-action webhook-delete-action" disabled={disabled} onClick={() => onDelete(subscription)} type="button">
          Delete
        </button>
      </div>
    </li>
  )
}

function EventRow({ event, isSelected, onSelect }: {
  event: WebhookEvent
  isSelected: boolean
  onSelect: (eventId: string) => void
}) {
  return (
    <li>
      <button
        aria-pressed={isSelected}
        className={`webhook-event-row${isSelected ? ' webhook-event-row-selected' : ''}`}
        onClick={() => onSelect(event.id)}
        type="button"
      >
        <span>
          <strong>{eventTypeLabel(event.event_type)}</strong>
          <small>Created {formatDate(event.created_at)}</small>
        </span>
        <span className={`webhook-status-badge webhook-status-${event.status.toLowerCase()}`}>
          {eventStatusLabel(event.status)}
        </span>
      </button>
    </li>
  )
}

export function WebhookSettingsPage(props: WebhookSettingsPageProps) {
  return <WebhookSettingsPageContent key={props.projectId} {...props} />
}

function WebhookSettingsPageContent({
  currentUserId,
  onNavigate,
  projectId,
}: WebhookSettingsPageProps) {
  const projectQuery = useGetProjectQuery(projectId)
  const project = projectQuery.currentData
  const isOwner = project?.owner_id === currentUserId
  const subscriptionsQuery = useGetWebhookSubscriptionsQuery(projectId, { skip: !isOwner })
  const [eventStartAt, setEventStartAt] = useState(0)
  const [eventTypeFilter, setEventTypeFilter] = useState<WebhookEventType | ''>('')
  const [eventStatusFilter, setEventStatusFilter] = useState<WebhookEventStatus | ''>('')
  const eventQueryArgs = useMemo(() => ({
    event_type: eventTypeFilter || undefined,
    max_results: WEBHOOK_EVENT_PAGE_SIZE,
    projectId,
    start_at: eventStartAt,
    status: eventStatusFilter || undefined,
  }), [eventStartAt, eventStatusFilter, eventTypeFilter, projectId])
  const eventsQuery = useGetWebhookEventsQuery(eventQueryArgs, { skip: !isOwner })
  const [selectedEventId, setSelectedEventId] = useState<string | null>(null)
  const [createSubscription, createResult] = useCreateWebhookSubscriptionMutation()
  const [updateSubscription, updateResult] = useUpdateWebhookSubscriptionMutation()
  const [deleteSubscription, deleteResult] = useDeleteWebhookSubscriptionMutation()
  const [retryDelivery, retryResult] = useRetryWebhookDeliveryMutation()
  const [form, setForm] = useState<WebhookFormState>(initialFormState)
  const [editingSubscription, setEditingSubscription] = useState<WebhookSubscription | null>(null)
  const [confirmingDelete, setConfirmingDelete] = useState<WebhookSubscription | null>(null)
  const [fieldErrors, setFieldErrors] = useState<WebhookFieldErrors>({})
  const [feedback, setFeedback] = useState<WebhookFeedbackState | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)

  const selectedEvent = useMemo(
    () => eventsQuery.currentData?.items.find(({ id }) => id === selectedEventId) ?? null,
    [eventsQuery.currentData, selectedEventId],
  )
  const logsQuery = useGetWebhookDeliveryLogsQuery(selectedEvent?.id ?? '', { skip: !selectedEvent })

  if (projectQuery.isLoading) {
    return <ProjectSkeleton />
  }

  if (projectQuery.error && !project) {
    const routeFeedback = projectRouteFeedback(projectQuery.error)
    return (
      <ProjectFeedback
        message={routeFeedback.message}
        primaryAction={{ label: 'Back to projects', onClick: () => onNavigate('/projects') }}
        secondaryAction={routeFeedback.retryable ? { label: 'Try again', onClick: () => void projectQuery.refetch() } : undefined}
        title={routeFeedback.title}
        tone="error"
      />
    )
  }

  if (!project) {
    return <ProjectSkeleton />
  }

  if (!isOwner) {
    return (
      <ProjectFeedback
        message="Only the Project Owner can manage Slack webhooks."
        primaryAction={{ label: 'Back to project', onClick: () => onNavigate(`/projects/${project.id}`) }}
        title="Permission denied"
        tone="error"
      />
    )
  }

  const pendingSubscriptionAction = createResult.isLoading || updateResult.isLoading || deleteResult.isLoading
  const subscriptions = subscriptionsQuery.currentData ?? []
  const eventPage = eventsQuery.currentData
  const events = eventPage?.items ?? []
  const logs = logsQuery.currentData ?? []
  const subscriptionsRefreshFailed = Boolean(subscriptionsQuery.error && subscriptionsQuery.currentData)
  const eventsRefreshFailed = Boolean(eventsQuery.error && eventsQuery.currentData)
  const logsRefreshFailed = Boolean(logsQuery.error && logsQuery.currentData)
  const projectRefreshFailed = Boolean(projectQuery.error && projectQuery.currentData)
  const feedbackRefreshFailed = feedback?.scope === 'subscriptions'
    ? subscriptionsRefreshFailed
    : Boolean(feedback && (eventsRefreshFailed || logsRefreshFailed))
  const feedbackRefreshing = feedback?.scope === 'subscriptions'
    ? subscriptionsQuery.isFetching
    : Boolean(feedback && (eventsQuery.isFetching || logsQuery.isFetching))

  const resetMessages = () => {
    setActionError(null)
    setFeedback(null)
  }

  const resetForm = () => {
    setEditingSubscription(null)
    setFieldErrors({})
    setForm(initialFormState)
  }

  const resetEventHistory = () => {
    setEventStartAt(0)
    setSelectedEventId(null)
  }

  const handleEventTypeFilterChange = (value: WebhookEventType | '') => {
    setEventTypeFilter(value)
    resetEventHistory()
  }

  const handleEventStatusFilterChange = (value: WebhookEventStatus | '') => {
    setEventStatusFilter(value)
    resetEventHistory()
  }

  const clearEventFilters = () => {
    setEventTypeFilter('')
    setEventStatusFilter('')
    resetEventHistory()
  }

  const handleEdit = (subscription: WebhookSubscription) => {
    resetMessages()
    setEditingSubscription(subscription)
    setFieldErrors({})
    setForm({
      eventType: subscription.event_type,
      isActive: subscription.is_active,
      webhookUrl: '',
    })
  }

  const handleSubmit = async () => {
    resetMessages()
    const webhookUrlError = validateWebhookUrl(form.webhookUrl)
    if (webhookUrlError) {
      setFieldErrors({ webhook_url: webhookUrlError })
      return
    }

    const input = {
      event_type: form.eventType,
      is_active: form.isActive,
      webhook_url: form.webhookUrl.trim(),
    }

    try {
      if (editingSubscription) {
        await updateSubscription({ input, projectId, subscriptionId: editingSubscription.id }).unwrap()
        setFeedback({ message: 'Slack webhook updated.', scope: 'subscriptions' })
      } else {
        await createSubscription({ input, projectId }).unwrap()
        setFeedback({ message: 'Slack webhook added.', scope: 'subscriptions' })
      }
      resetForm()
    } catch (error) {
      const nextFieldErrors = webhookFieldErrorsFrom(error)
      setFieldErrors(nextFieldErrors)
      if (Object.keys(nextFieldErrors).length === 0) {
        setActionError(webhookErrorMessage(error, editingSubscription ? 'update this webhook' : 'add this webhook'))
      }
    }
  }

  const handleDelete = async () => {
    if (!confirmingDelete) {
      return
    }

    resetMessages()
    try {
      await deleteSubscription({ projectId, subscriptionId: confirmingDelete.id }).unwrap()
      setFeedback({ message: 'Slack webhook deleted.', scope: 'subscriptions' })
      if (editingSubscription?.id === confirmingDelete.id) {
        resetForm()
      }
      setConfirmingDelete(null)
    } catch (error) {
      setActionError(webhookErrorMessage(error, 'delete this webhook'))
      setConfirmingDelete(null)
    }
  }

  const handleRetry = async (log: WebhookDeliveryLog) => {
    if (!selectedEventId) {
      return
    }

    resetMessages()
    try {
      const updatedLog = await retryDelivery({ deliveryLogId: log.id, eventId: selectedEventId, projectId }).unwrap()
      if (updatedLog.status === 'FAILED' && updatedLog.error_message === 'Webhook destination is no longer active.') {
        setActionError('Webhook destination is no longer active.')
      } else {
        setFeedback({ message: 'Webhook delivery retry queued.', scope: 'history' })
      }
    } catch (error) {
      setActionError(webhookErrorMessage(error, 'retry this delivery'))
    }
  }

  return (
    <div className="webhook-settings-page">
      <button className="back-link" onClick={() => onNavigate(`/projects/${project.id}/settings`)} type="button">
        <span aria-hidden="true">←</span>
        Project settings
      </button>

      <div className="page-heading compact-heading">
        <div>
          <p className="page-context">Owner controls</p>
          <h1>Slack webhooks</h1>
          <p>Send selected project events to Slack and review their delivery history.</p>
        </div>
      </div>

      {feedback && !feedbackRefreshFailed ? (
        <p className="success-notice webhook-feedback" role="status">
          {feedback.message}{feedbackRefreshing ? ' Refreshing current data…' : ''}
        </p>
      ) : null}
      {actionError ? <p className="webhook-action-error" role="alert">{actionError}</p> : null}
      {projectRefreshFailed ? (
        <RefreshWarning
          isFetching={projectQuery.isFetching}
          message="Project access details are still shown, but they could not be refreshed and may be out of date."
          onRetry={() => void projectQuery.refetch()}
        />
      ) : null}

      <section className="settings-section webhook-section" aria-labelledby="webhook-configuration-title">
        <div className="settings-section-heading">
          <h2 id="webhook-configuration-title">Webhook subscriptions</h2>
          <p>Each subscription sends one event type to a Slack incoming webhook. URLs are masked after saving.</p>
        </div>

        <form
          className="webhook-form"
          onSubmit={(event) => {
            event.preventDefault()
            void handleSubmit()
          }}
        >
          <div className="webhook-provider-row">
            <span>Provider</span>
            <strong>Slack</strong>
          </div>
          <label className="webhook-field" htmlFor="webhook-url">
            <span>Slack incoming webhook URL</span>
            <input
              aria-describedby={fieldErrors.webhook_url ? 'webhook-url-error' : 'webhook-url-help'}
              aria-invalid={Boolean(fieldErrors.webhook_url)}
              autoComplete="off"
              id="webhook-url"
              onChange={(event) => {
                setFieldErrors((errors) => ({ ...errors, webhook_url: undefined }))
                setForm((current) => ({ ...current, webhookUrl: event.target.value }))
              }}
              placeholder={editingSubscription ? editingSubscription.webhook_url : 'https://hooks.slack.com/services/...'}
              required
              type="url"
              value={form.webhookUrl}
            />
            <small id="webhook-url-help">
              {editingSubscription ? 'Enter the full replacement URL. The saved URL remains masked.' : 'Use a Slack incoming webhook URL.'}
            </small>
            {fieldErrors.webhook_url ? (
              <span className="webhook-field-error" id="webhook-url-error" role="alert">{fieldErrors.webhook_url}</span>
            ) : null}
          </label>
          <label className="webhook-field" htmlFor="webhook-event-type">
            <span>Event</span>
            <select
              aria-describedby={fieldErrors.event_type ? 'webhook-event-type-error' : 'webhook-event-type-help'}
              aria-invalid={Boolean(fieldErrors.event_type)}
              id="webhook-event-type"
              onChange={(event) => {
                setFieldErrors((errors) => ({ ...errors, event_type: undefined }))
                setForm((current) => ({ ...current, eventType: event.target.value as WebhookEventType }))
              }}
              value={form.eventType}
            >
              <option value="TASK_DONE">Task completed</option>
              <option value="NEW_COMMENT">New comment</option>
            </select>
            <small id="webhook-event-type-help">Choose which approved Task Management event Slack receives.</small>
            {fieldErrors.event_type ? (
              <span className="webhook-field-error" id="webhook-event-type-error" role="alert">{fieldErrors.event_type}</span>
            ) : null}
          </label>
          <label className="webhook-toggle" htmlFor="webhook-active">
            <input
              checked={form.isActive}
              id="webhook-active"
              onChange={(event) => setForm((current) => ({ ...current, isActive: event.target.checked }))}
              type="checkbox"
            />
            <span>
              <strong>Activate this subscription</strong>
              <small>Inactive subscriptions stay saved but do not receive new events.</small>
            </span>
          </label>
          <div className="form-actions webhook-form-actions">
            {editingSubscription ? (
              <button className="secondary-action" disabled={pendingSubscriptionAction} onClick={resetForm} type="button">
                Cancel edit
              </button>
            ) : null}
            <button className="primary-action" disabled={pendingSubscriptionAction} type="submit">
              {createResult.isLoading || updateResult.isLoading
                ? (editingSubscription ? 'Saving…' : 'Adding…')
                : (editingSubscription ? 'Save webhook' : 'Add webhook')}
            </button>
          </div>
        </form>

        {subscriptionsQuery.isFetching && !subscriptionsQuery.currentData ? <WebhookSkeleton /> : null}
        {subscriptionsQuery.error && !subscriptionsQuery.currentData ? (
          <div className="webhook-load-error" role="alert">
            <p>{webhookErrorMessage(subscriptionsQuery.error, 'load webhook subscriptions')}</p>
            <button className="secondary-action" onClick={() => void subscriptionsQuery.refetch()} type="button">Try again</button>
          </div>
        ) : null}
        {subscriptionsRefreshFailed ? (
          <RefreshWarning
            isFetching={subscriptionsQuery.isFetching}
            message="Saved webhook data is still shown, but it could not be refreshed and may be out of date."
            onRetry={() => void subscriptionsQuery.refetch()}
          />
        ) : null}
        {!subscriptionsQuery.isFetching && subscriptionsQuery.currentData && subscriptions.length === 0 ? (
          <p className="webhook-empty-state">No Slack webhooks are configured for this project.</p>
        ) : null}
        {subscriptions.length > 0 ? (
          <ul aria-label="Slack webhook subscriptions" className="webhook-subscription-list">
            {subscriptions.map((subscription) => (
              <SubscriptionRow
                disabled={pendingSubscriptionAction}
                key={subscription.id}
                onDelete={setConfirmingDelete}
                onEdit={handleEdit}
                subscription={subscription}
              />
            ))}
          </ul>
        ) : null}

        {confirmingDelete ? (
          <div className="delete-confirmation webhook-delete-confirmation" role="alert">
            <strong>Delete the {eventTypeLabel(confirmingDelete.event_type)} Slack webhook?</strong>
            <p>This stops future deliveries for that subscription. Existing delivery records remain available for review.</p>
            <div className="form-actions">
              <button className="secondary-action" disabled={deleteResult.isLoading} onClick={() => setConfirmingDelete(null)} type="button">Keep webhook</button>
              <button className="danger-action" disabled={deleteResult.isLoading} onClick={() => void handleDelete()} type="button">
                {deleteResult.isLoading ? 'Deleting…' : 'Delete webhook'}
              </button>
            </div>
          </div>
        ) : null}
      </section>

      <section className="settings-section webhook-section" aria-labelledby="webhook-events-title">
        <div className="settings-section-heading">
          <h2 id="webhook-events-title">Event delivery history</h2>
          <p>Select an event to inspect its Slack delivery attempts and retry an eligible failure.</p>
        </div>
        <div className="webhook-history-controls">
          <label className="webhook-field" htmlFor="webhook-event-filter">
            <span>Event type</span>
            <select
              id="webhook-event-filter"
              onChange={(event) => handleEventTypeFilterChange(event.target.value as WebhookEventType | '')}
              value={eventTypeFilter}
            >
              <option value="">All event types</option>
              <option value="TASK_DONE">Task completed</option>
              <option value="NEW_COMMENT">New comment</option>
            </select>
          </label>
          <label className="webhook-field" htmlFor="webhook-event-status-filter">
            <span>Delivery status</span>
            <select
              id="webhook-event-status-filter"
              onChange={(event) => handleEventStatusFilterChange(event.target.value as WebhookEventStatus | '')}
              value={eventStatusFilter}
            >
              <option value="">All statuses</option>
              <option value="PENDING">Pending</option>
              <option value="PROCESSED">Processed</option>
              <option value="FAILED">Failed</option>
            </select>
          </label>
        </div>
        {eventsQuery.isFetching && !eventsQuery.currentData ? <WebhookSkeleton /> : null}
        {eventsQuery.error && !eventsQuery.currentData ? (
          <div className="webhook-load-error" role="alert">
            <p>{webhookErrorMessage(eventsQuery.error, 'load webhook events')}</p>
            <button className="secondary-action" onClick={() => void eventsQuery.refetch()} type="button">Try again</button>
          </div>
        ) : null}
        {eventsRefreshFailed ? (
          <RefreshWarning
            isFetching={eventsQuery.isFetching}
            message="Saved event history is still shown, but it could not be refreshed and may be out of date."
            onRetry={() => void eventsQuery.refetch()}
          />
        ) : null}
        {!eventsQuery.isFetching && eventsQuery.currentData && events.length === 0 ? (
          <p className="webhook-empty-state">
            {eventTypeFilter || eventStatusFilter ? 'No webhook events match these filters.' : 'No webhook events have been recorded yet.'}
          </p>
        ) : null}
        {events.length > 0 ? (
          <ul aria-label="Webhook events" className="webhook-event-list">
            {events.map((event) => (
              <EventRow event={event} isSelected={selectedEventId === event.id} key={event.id} onSelect={setSelectedEventId} />
            ))}
          </ul>
        ) : null}
        {eventPage ? (
          <div className="webhook-pagination" aria-label="Webhook event pagination">
            <span>
              {eventPage.total === 0
                ? 'No events'
                : `Showing ${eventPage.start_at + 1}-${eventPage.start_at + events.length} of ${eventPage.total}`}
            </span>
            <div>
              {(eventTypeFilter || eventStatusFilter) ? (
                <button className="text-action" onClick={clearEventFilters} type="button">Clear filters</button>
              ) : null}
              <button
                className="secondary-action"
                disabled={eventPage.start_at === 0 || eventsQuery.isFetching}
                onClick={() => {
                  setEventStartAt(Math.max(0, eventPage.start_at - eventPage.max_results))
                  setSelectedEventId(null)
                }}
                type="button"
              >
                Previous
              </button>
              <button
                className="secondary-action"
                disabled={eventPage.is_last || eventsQuery.isFetching}
                onClick={() => {
                  setEventStartAt(eventPage.start_at + eventPage.max_results)
                  setSelectedEventId(null)
                }}
                type="button"
              >
                Next
              </button>
            </div>
          </div>
        ) : null}

        {selectedEvent ? (
          <div aria-live="polite" className="webhook-delivery-details">
            <div className="webhook-delivery-details-heading">
              <div>
                <h3>{eventTypeLabel(selectedEvent.event_type)} delivery attempts</h3>
                <p>Event created {formatDate(selectedEvent.created_at)}.</p>
              </div>
              <button className="text-action" onClick={() => setSelectedEventId(null)} type="button">Close details</button>
            </div>
            <details className="webhook-payload">
              <summary>View event payload</summary>
              <pre>{jsonPreview(selectedEvent.payload)}</pre>
            </details>
            {logsQuery.isFetching && !logsQuery.currentData ? <WebhookSkeleton /> : null}
            {logsQuery.error && !logsQuery.currentData ? (
              <div className="webhook-load-error" role="alert">
                <p>{webhookErrorMessage(logsQuery.error, 'load delivery attempts')}</p>
                <button className="secondary-action" onClick={() => void logsQuery.refetch()} type="button">Try again</button>
              </div>
            ) : null}
            {logsRefreshFailed ? (
              <RefreshWarning
                isFetching={logsQuery.isFetching}
                message="Saved delivery attempts are still shown, but they could not be refreshed and may be out of date."
                onRetry={() => void logsQuery.refetch()}
              />
            ) : null}
            {!logsQuery.isFetching && logsQuery.currentData && logs.length === 0 ? (
              <p className="webhook-empty-state">This event has no delivery attempts yet.</p>
            ) : null}
            {logs.length > 0 ? (
              <ul aria-label="Webhook delivery attempts" className="webhook-delivery-list">
                {logs.map((log) => {
                  const retry = retryAvailability(log, subscriptionsQuery.currentData)
                  return (
                    <li className="webhook-delivery-row" key={log.id}>
                      <div className="webhook-row-copy">
                        <div className="webhook-row-heading">
                          <strong>Attempt {log.attempt_count}</strong>
                          <span className={`webhook-status-badge webhook-status-${log.status.toLowerCase()}`}>
                            {eventStatusLabel(log.status)}
                          </span>
                        </div>
                        <span>Created {formatDate(log.created_at)}</span>
                        <span>{log.response_status === null ? 'No HTTP response recorded.' : `HTTP ${log.response_status}`}</span>
                        {log.delivered_at ? <span>Delivered {formatDate(log.delivered_at)}</span> : null}
                        {log.error_message ? <p className="webhook-delivery-error">{log.error_message}</p> : null}
                        {log.response_body ? (
                          <details className="webhook-response-body">
                            <summary>View response</summary>
                            <pre>{log.response_body}</pre>
                          </details>
                        ) : null}
                      </div>
                      {log.status === 'FAILED' ? (
                        <div className="webhook-retry-control">
                          <button
                            className="secondary-action"
                            disabled={!retry.allowed || retryResult.isLoading}
                            onClick={() => void handleRetry(log)}
                            title={retry.reason || undefined}
                            type="button"
                          >
                            {retryResult.isLoading ? 'Queueing…' : 'Retry delivery'}
                          </button>
                          {!retry.allowed ? <small>{retry.reason}</small> : null}
                        </div>
                      ) : null}
                    </li>
                  )
                })}
              </ul>
            ) : null}
          </div>
        ) : null}
      </section>
    </div>
  )
}
