import { useState } from 'react'
import { taskErrorMessage } from './taskErrors'
import {
  useApproveTaskStatusTransitionRequestMutation,
  useCreateTaskStatusTransitionRequestMutation,
  useGetTaskStatusTransitionRequestsQuery,
  useRejectTaskStatusTransitionRequestMutation,
} from './taskApi'
import type { Task, TaskStatus, TaskStatusTransitionRequest } from './task.types'

interface TaskStatusTransitionRequestPanelProps {
  currentUserId: string
  projectId: string
  task: Task
}

function statusLabel(status: TaskStatus) {
  return status.split('_').map((part) => part.charAt(0) + part.slice(1).toLowerCase()).join(' ')
}

function requestSummary(request: TaskStatusTransitionRequest) {
  return `${statusLabel(request.from_status)} to ${statusLabel(request.requested_status)}`
}

export function TaskStatusTransitionRequestPanel({
  currentUserId,
  projectId,
  task,
}: TaskStatusTransitionRequestPanelProps) {
  const { data: requests = [], error, isFetching, refetch } = useGetTaskStatusTransitionRequestsQuery(task.id)
  const [createRequest, createResult] = useCreateTaskStatusTransitionRequestMutation()
  const [approveRequest, approveResult] = useApproveTaskStatusTransitionRequestMutation()
  const [rejectRequest, rejectResult] = useRejectTaskStatusTransitionRequestMutation()
  const [rejectionRequestId, setRejectionRequestId] = useState<string | null>(null)
  const [rejectionReason, setRejectionReason] = useState('')
  const [feedback, setFeedback] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)

  const pendingRequests = requests.filter(({ decision_status }) => decision_status === 'PENDING')
  const pendingTargets = new Set(
    pendingRequests
      .filter(({ requested_by }) => requested_by === currentUserId)
      .map(({ requested_status }) => requested_status),
  )

  const resetMessages = () => {
    setFeedback(null)
    setActionError(null)
  }

  const handleRequest = async (requestedStatus: TaskStatus) => {
    resetMessages()
    try {
      await createRequest({
        expectedVersion: task.version,
        projectId,
        requestedStatus,
        taskId: task.id,
      }).unwrap()
      setFeedback(`Requested move to ${statusLabel(requestedStatus)}.`)
    } catch (requestError) {
      setActionError(taskErrorMessage(requestError))
    }
  }

  const handleApprove = async (requestId: string) => {
    resetMessages()
    try {
      await approveRequest({ projectId, requestId, taskId: task.id }).unwrap()
      setFeedback('Status transition request approved.')
    } catch (approvalError) {
      setActionError(taskErrorMessage(approvalError))
    }
  }

  const handleReject = async (requestId: string) => {
    const normalizedReason = rejectionReason.trim()
    if (!normalizedReason) {
      setActionError('Enter a reason before rejecting this request.')
      return
    }
    resetMessages()
    try {
      await rejectRequest({ projectId, reason: normalizedReason, requestId, taskId: task.id }).unwrap()
      setRejectionRequestId(null)
      setRejectionReason('')
      setFeedback('Status transition request rejected.')
    } catch (rejectionError) {
      setActionError(taskErrorMessage(rejectionError))
    }
  }

  const canRequest = task.can_request_status_transition
  const mutationPending = createResult.isLoading || approveResult.isLoading || rejectResult.isLoading

  return (
    <section className="task-detail-section" aria-labelledby={`task-${task.id}-transition-requests-title`}>
      <div>
        <h3 id={`task-${task.id}-transition-requests-title`}>Status transition requests</h3>
        <p>{task.can_manage ? 'Review pending requests before changing status.' : 'Request an allowed status move for a task manager to review.'}</p>
      </div>

      {feedback ? <p className="task-action-feedback" role="status">{feedback}</p> : null}
      {actionError ? <p className="task-action-error" role="alert">{actionError}</p> : null}
      {error ? (
        <div className="task-compatibility-note" role="alert">
          <p>{taskErrorMessage(error)}</p>
          <button className="secondary-action" onClick={() => void refetch()} type="button">Try again</button>
        </div>
      ) : null}

      {canRequest ? (
        <div className="task-status-actions" aria-label="Request a status transition">
          {task.allowed_next_statuses.map((requestedStatus) => {
            const alreadyPending = pendingTargets.has(requestedStatus)
            return (
              <button
                className="secondary-action"
                disabled={mutationPending || alreadyPending}
                key={requestedStatus}
                onClick={() => void handleRequest(requestedStatus)}
                type="button"
              >
                {alreadyPending ? `Request to ${statusLabel(requestedStatus)} pending` : `Request move to ${statusLabel(requestedStatus)}`}
              </button>
            )
          })}
          {task.allowed_next_statuses.length === 0 ? <p className="task-compatibility-note">No status transition is available.</p> : null}
        </div>
      ) : null}

      {isFetching && requests.length === 0 ? <p className="task-compatibility-note">Loading requests...</p> : null}
      {!isFetching && pendingRequests.length === 0 && task.can_manage ? <p className="task-compatibility-note">No pending requests.</p> : null}
      {pendingRequests.length > 0 ? (
        <ul className="task-detail-list" aria-label="Pending status transition requests">
          {pendingRequests.map((request) => (
            <li key={request.id}>
              <div>
                <strong>{requestSummary(request)}</strong>
                <p>Requested by {request.requested_by_full_name || 'Project member'}</p>
              </div>
              {task.can_manage ? (
                <div className="task-detail-actions">
                  <button
                    className="secondary-action"
                    disabled={mutationPending}
                    onClick={() => void handleApprove(request.id)}
                    type="button"
                  >
                    {approveResult.isLoading ? 'Approving...' : 'Approve'}
                  </button>
                  <button
                    className="danger-action"
                    disabled={mutationPending}
                    onClick={() => {
                      resetMessages()
                      setRejectionRequestId(request.id)
                      setRejectionReason('')
                    }}
                    type="button"
                  >
                    Reject
                  </button>
                </div>
              ) : null}
              {rejectionRequestId === request.id ? (
                <div>
                  <label htmlFor={`transition-rejection-${request.id}`}>Rejection reason</label>
                  <textarea
                    id={`transition-rejection-${request.id}`}
                    maxLength={500}
                    onChange={(event) => setRejectionReason(event.target.value)}
                    value={rejectionReason}
                  />
                  <div className="task-detail-actions">
                    <button className="secondary-action" disabled={rejectResult.isLoading} onClick={() => setRejectionRequestId(null)} type="button">Cancel</button>
                    <button className="danger-action" disabled={rejectResult.isLoading} onClick={() => void handleReject(request.id)} type="button">
                      {rejectResult.isLoading ? 'Rejecting...' : 'Confirm rejection'}
                    </button>
                  </div>
                </div>
              ) : null}
            </li>
          ))}
        </ul>
      ) : null}
    </section>
  )
}
