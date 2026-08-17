import {
  useEffect,
  useMemo,
  useRef,
  useState,
  type FormEvent,
  type KeyboardEvent as ReactKeyboardEvent,
  type ReactNode,
} from 'react'
import { AttachmentPanel } from '../attachment/AttachmentPanel'
import { CommentPanel } from '../comment/CommentPanel'
import { useLazyGetProjectMembersQuery } from '../member/memberApi'
import type { ProjectMember } from '../member/member.types'
import { useGetProjectQuery } from '../project/projectApi'
import { projectRouteFeedback } from '../project/projectErrors'
import { ProjectFeedback } from '../project/ProjectFeedback'
import type { ProjectRole } from '../project/project.types'
import { RealtimeConnectionStatus } from '../realtime/RealtimeConnectionStatus'
import { useProjectRealtime } from '../realtime/useProjectRealtime'
import { AssigneeSelector } from './AssigneeSelector'
import { memberLabel } from './taskDisplay'
import { TaskForm } from './TaskForm'
import { TaskStatusTransitionRequestPanel } from './TaskStatusTransitionRequestPanel'
import {
  useCreateTaskMutation,
  useDeleteTaskMutation,
  useGetTaskQuery,
  useGetTasksQuery,
  useReplaceTaskAssigneesMutation,
  useUpdateTaskMutation,
  useUpdateTaskStatusMutation,
  useUnwatchTaskMutation,
  useWatchTaskMutation,
} from './taskApi'
import { isTaskQueryError, taskErrorMessage } from './taskErrors'
import type {
  CreateTaskInput,
  Task,
  TaskAssignee,
  TaskListParams,
  TaskPriority,
  TaskStatus,
  UpdateTaskInput,
} from './task.types'

interface TaskBoardPageProps {
  currentUserId: string
  initialTaskId?: string
  initialTaskTab?: TaskDetailTab
  onNavigate: (path: string) => void
  projectId: string
}

interface TaskCardProps {
  currentUserId: string
  onOpen: (taskId: string, trigger: HTMLButtonElement) => void
  task: Task
}

interface TaskDetailPanelProps {
  canEdit: boolean
  currentUserId: string
  initialTab?: TaskDetailTab
  isOwner: boolean
  members: ProjectMember[]
  membersLoading: boolean
  onClose: () => void
  onDeleted: () => void
  projectId: string
  taskId: string
}

const TASK_COLUMNS: Array<{
  status: TaskStatus
  label: string
  description: string
}> = [
  { status: 'TODO', label: 'To do', description: 'Ready to be started' },
  { status: 'IN_PROGRESS', label: 'In progress', description: 'Work currently underway' },
  { status: 'DONE', label: 'Done', description: 'Completed work' },
]

const PAGE_SIZE_OPTIONS = [10, 20, 50]

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
  }).format(new Date(value))
}

function roleLabel(role: ProjectRole | undefined) {
  if (!role) {
    return 'Project member'
  }
  return role.charAt(0) + role.slice(1).toLowerCase()
}

function statusLabel(status: TaskStatus) {
  return TASK_COLUMNS.find((column) => column.status === status)?.label ?? status
}

function taskCreatorLabel(task: Task, members: ProjectMember[]) {
  const creatorName = task.creator?.full_name
    ?? members.find(({ user_id }) => user_id === task.created_by)?.full_name
  return creatorName || 'Project member'
}

function taskAssigneeName(assignee: TaskAssignee, currentUserId: string) {
  const identity = assignee.full_name.trim() || `User ${assignee.user_id.slice(0, 8)}…`
  return assignee.user_id === currentUserId ? `${identity} (You)` : identity
}

function sameAssigneeIds(left: string[], right: string[]) {
  return left.length === right.length && left.every((userId) => right.includes(userId))
}

function TaskAssigneeSummary({
  assignees,
  compact = false,
  currentUserId,
}: {
  assignees: TaskAssignee[]
  compact?: boolean
  currentUserId: string
}) {
  if (assignees.length === 0) {
    return <span className="task-assignee-summary-empty">Unassigned</span>
  }

  const names = assignees.map((assignee) => taskAssigneeName(assignee, currentUserId))
  const visibleAssignees = assignees.slice(0, 2)
  const remainingCount = assignees.length - visibleAssignees.length

  return (
    <span
      aria-label={`Assignees: ${names.join(', ')}`}
      className={`task-assignee-summary${compact ? ' task-assignee-summary-compact' : ''}`}
      title={names.join(', ')}
    >
      {visibleAssignees.map((assignee) => (
        <span className="task-assignee-chip" key={assignee.user_id}>
          {taskAssigneeName(assignee, currentUserId)}
        </span>
      ))}
      {remainingCount > 0 ? <span className="task-assignee-more">+{remainingCount} more</span> : null}
    </span>
  )
}

function TaskCard({ currentUserId, onOpen, task }: TaskCardProps) {
  return (
    <article className="task-card">
      <button
        aria-label={`View task: ${task.title}`}
        className="task-card-button"
        onClick={(event) => onOpen(task.id, event.currentTarget)}
        type="button"
      >
        <div className="task-card-meta">
          <span className={`task-priority task-priority-${task.priority.toLowerCase()}`}>
            {task.priority.charAt(0) + task.priority.slice(1).toLowerCase()}
          </span>
        </div>
        <h3>{task.title}</h3>
        {task.description ? <p>{task.description}</p> : null}
        <div className="task-card-footer">
          <TaskAssigneeSummary assignees={task.assignees} compact currentUserId={currentUserId} />
          <span>Updated {formatDate(task.updated_at)}</span>
        </div>
      </button>
    </article>
  )
}

function BoardSkeleton() {
  return (
    <div className="task-board-columns" aria-label="Loading task board" aria-busy="true">
      {TASK_COLUMNS.map(({ status }) => (
        <div className="task-column task-column-skeleton" key={status}>
          <div className="task-skeleton-line task-skeleton-heading" />
          <div className="task-skeleton-card" />
          <div className="task-skeleton-card task-skeleton-card-short" />
        </div>
      ))}
    </div>
  )
}

type TaskDetailTab = 'details' | 'workflow' | 'discussion'

interface TaskDetailMessage {
  message: string
  tab: TaskDetailTab
}

interface TaskDrawerShellProps {
  closeBlocked?: boolean
  details: ReactNode
  discussion: ReactNode
  initialTab?: TaskDetailTab
  notice?: ReactNode
  noticeTab?: TaskDetailTab
  onClose: () => void
  onTabChange?: (tab: TaskDetailTab) => void
  taskId: string
  title: string
  workflow: ReactNode
}

const TASK_DETAIL_TABS: Array<{ id: TaskDetailTab; label: string }> = [
  { id: 'details', label: 'Details' },
  { id: 'workflow', label: 'Workflow' },
  { id: 'discussion', label: 'Discussion' },
]

function TaskDrawerShell({
  closeBlocked = false,
  details,
  discussion,
  initialTab = 'details',
  notice,
  noticeTab,
  onClose,
  onTabChange,
  taskId,
  title,
  workflow,
}: TaskDrawerShellProps) {
  const [activeTab, setActiveTab] = useState<TaskDetailTab>(initialTab)
  const drawerRef = useRef<HTMLDivElement>(null)
  const closeButtonRef = useRef<HTMLButtonElement>(null)
  const tabRefs = useRef<Array<HTMLButtonElement | null>>([])
  const titleId = `task-drawer-title-${taskId}`

  useEffect(() => {
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    closeButtonRef.current?.focus()

    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [])

  const hasOpenConfirmation = () => Boolean(
    drawerRef.current?.querySelector('.task-delete-confirmation, .comment-delete-confirmation'),
  )

  const requestClose = () => {
    if (!closeBlocked && !hasOpenConfirmation()) {
      onClose()
    }
  }

  const handleDrawerKeyDown = (event: ReactKeyboardEvent<HTMLDivElement>) => {
    if (event.key === 'Escape') {
      if (!closeBlocked && !hasOpenConfirmation()) {
        event.preventDefault()
        requestClose()
      }
      return
    }

    if (event.key !== 'Tab') {
      return
    }

    const focusableElements = Array.from(
      drawerRef.current?.querySelectorAll<HTMLElement>(
        'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
      ) ?? [],
    ).filter((element) => !element.hidden && element.offsetParent !== null)

    if (focusableElements.length === 0) {
      event.preventDefault()
      drawerRef.current?.focus()
      return
    }

    const firstElement = focusableElements[0]
    const lastElement = focusableElements[focusableElements.length - 1]
    if (event.shiftKey && document.activeElement === firstElement) {
      event.preventDefault()
      lastElement.focus()
    } else if (!event.shiftKey && document.activeElement === lastElement) {
      event.preventDefault()
      firstElement.focus()
    }
  }

  const handleTabKeyDown = (
    event: ReactKeyboardEvent<HTMLButtonElement>,
    currentIndex: number,
  ) => {
    let nextIndex: number | null = null
    if (event.key === 'ArrowRight') {
      nextIndex = (currentIndex + 1) % TASK_DETAIL_TABS.length
    } else if (event.key === 'ArrowLeft') {
      nextIndex = (currentIndex - 1 + TASK_DETAIL_TABS.length) % TASK_DETAIL_TABS.length
    } else if (event.key === 'Home') {
      nextIndex = 0
    } else if (event.key === 'End') {
      nextIndex = TASK_DETAIL_TABS.length - 1
    }

    if (nextIndex !== null) {
      event.preventDefault()
      activateTab(TASK_DETAIL_TABS[nextIndex].id)
      tabRefs.current[nextIndex]?.focus()
    }
  }

  const panels: Record<TaskDetailTab, ReactNode> = { details, workflow, discussion }
  const activateTab = (tab: TaskDetailTab) => {
    setActiveTab(tab)
    onTabChange?.(tab)
  }

  return (
    <div className="task-drawer-layer">
      <div aria-hidden="true" className="task-drawer-backdrop" onClick={requestClose} />
      <div
        aria-labelledby={titleId}
        aria-modal="true"
        className="task-detail-panel"
        onKeyDown={handleDrawerKeyDown}
        ref={drawerRef}
        role="dialog"
        tabIndex={-1}
      >
        <header className="task-detail-header">
          <div>
            <p>Task detail</p>
            <h2 id={titleId}>{title}</h2>
          </div>
          <button
            aria-label="Close task detail"
            className="task-detail-close"
            onClick={requestClose}
            ref={closeButtonRef}
            type="button"
          >
            &times;
          </button>
        </header>

        <div aria-label="Task detail sections" className="task-detail-tabs" role="tablist">
          {TASK_DETAIL_TABS.map((tab, index) => (
            <button
              aria-controls={`task-${taskId}-${tab.id}-panel`}
              aria-selected={activeTab === tab.id}
              id={`task-${taskId}-${tab.id}-tab`}
              key={tab.id}
              onClick={() => activateTab(tab.id)}
              onKeyDown={(event) => handleTabKeyDown(event, index)}
              ref={(element) => { tabRefs.current[index] = element }}
              role="tab"
              tabIndex={activeTab === tab.id ? 0 : -1}
              type="button"
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="task-detail-body">
          {TASK_DETAIL_TABS.map((tab) => (
            <section
              aria-labelledby={`task-${taskId}-${tab.id}-tab`}
              className="task-detail-tab-panel"
              hidden={activeTab !== tab.id}
              id={`task-${taskId}-${tab.id}-panel`}
              key={tab.id}
              role="tabpanel"
              tabIndex={0}
            >
              {activeTab === tab.id && noticeTab === tab.id && notice ? (
                <div className="task-detail-tab-notice">{notice}</div>
              ) : null}
              {panels[tab.id]}
            </section>
          ))}
        </div>
      </div>
    </div>
  )
}

function TaskDetailPanel({
  canEdit,
  currentUserId,
  initialTab,
  isOwner,
  members,
  membersLoading,
  onClose,
  onDeleted,
  projectId,
  taskId,
}: TaskDetailPanelProps) {
  const { data: task, error, isFetching, refetch } = useGetTaskQuery(taskId)
  const [updateTask, updateResult] = useUpdateTaskMutation()
  const [updateTaskStatus, statusResult] = useUpdateTaskStatusMutation()
  const [replaceTaskAssignees, assigneeResult] = useReplaceTaskAssigneesMutation()
  const [deleteTask, deleteResult] = useDeleteTaskMutation()
  const [watchTask, watchResult] = useWatchTaskMutation()
  const [unwatchTask, unwatchResult] = useUnwatchTaskMutation()
  const [isEditing, setIsEditing] = useState(false)
  const [isConfirmingDelete, setIsConfirmingDelete] = useState(false)
  const [assignmentSelection, setAssignmentSelection] = useState<{
    taskId: string
    userIds: string[]
    version: number
  } | null>(null)
  const [feedback, setFeedback] = useState<TaskDetailMessage | null>(null)
  const [actionError, setActionError] = useState<TaskDetailMessage | null>(null)
  const canManageTask = task?.can_manage === true

  const taskAssigneeIds = task?.assignees.map(({ user_id }) => user_id) ?? []
  const assigneeIds = task && assignmentSelection?.taskId === task.id && assignmentSelection.version === task.version
    ? assignmentSelection.userIds
    : taskAssigneeIds
  const setAssigneeIds = (userIds: string[]) => {
    if (!task) {
      return
    }
    setAssignmentSelection({ taskId: task.id, userIds, version: task.version })
  }

  const beginAction = () => {
    setFeedback(null)
    setActionError(null)
  }

  const handleMutationError = (mutationError: unknown, tab: TaskDetailTab) => {
    if (isTaskQueryError(mutationError) && mutationError.data.code === 'TASK_VERSION_CONFLICT') {
      void refetch()
    }
    if (isTaskQueryError(mutationError) && mutationError.data.code === 'FORBIDDEN') {
      setIsEditing(false)
      void refetch()
    }
    setActionError({ message: taskErrorMessage(mutationError), tab })
  }

  const handleUpdate = async (input: CreateTaskInput | UpdateTaskInput) => {
    beginAction()
    try {
      await updateTask({
        input: input as UpdateTaskInput,
        projectId,
        taskId,
        version: task?.version ?? 0,
      }).unwrap()
      setIsEditing(false)
      setFeedback({ message: 'Task details updated.', tab: 'details' })
    } catch (updateError) {
      handleMutationError(updateError, 'details')
    }
  }

  const handleStatusChange = async (status: TaskStatus) => {
    beginAction()
    try {
      await updateTaskStatus({
        projectId,
        status,
        taskId,
        version: task?.version ?? 0,
      }).unwrap()
      setFeedback({ message: `Task moved to ${statusLabel(status).toLowerCase()}.`, tab: 'workflow' })
    } catch (statusError) {
      handleMutationError(statusError, 'workflow')
    }
  }

  const handleAssignment = async () => {
    beginAction()
    if (!task || sameAssigneeIds(assigneeIds, taskAssigneeIds)) {
      return
    }
    try {
      await replaceTaskAssignees({
        assigneeIds,
        projectId,
        taskId,
        version: task?.version ?? 0,
      }).unwrap()
      setFeedback({ message: 'Task assignees updated.', tab: 'workflow' })
    } catch (assigneeError) {
      handleMutationError(assigneeError, 'workflow')
    }
  }

  const handleDelete = async () => {
    beginAction()
    try {
      await deleteTask({ projectId, taskId }).unwrap()
      onDeleted()
    } catch (deleteError) {
      setIsConfirmingDelete(false)
      handleMutationError(deleteError, 'details')
    }
  }

  const handleWatch = async () => {
    beginAction()
    try {
      await watchTask(taskId).unwrap()
      setFeedback({ message: 'You are now watching this task.', tab: 'workflow' })
    } catch (watchError) {
      if (isTaskQueryError(watchError) && watchError.data.code === 'CONFLICT') {
        setFeedback({ message: 'You were already watching this task.', tab: 'workflow' })
      } else {
        setActionError({ message: taskErrorMessage(watchError), tab: 'workflow' })
      }
    }
  }

  const handleUnwatch = async () => {
    beginAction()
    try {
      await unwatchTask(taskId).unwrap()
      setFeedback({ message: 'You stopped watching this task.', tab: 'workflow' })
    } catch (unwatchError) {
      if (isTaskQueryError(unwatchError) && unwatchError.data.code === 'NOT_FOUND') {
        setFeedback({ message: 'You were not watching this task.', tab: 'workflow' })
      } else {
        setActionError({ message: taskErrorMessage(unwatchError), tab: 'workflow' })
      }
    }
  }

  const notice = (
    <>
      {feedback ? <p className="task-action-feedback" role="status">{feedback.message}</p> : null}
      {actionError ? <p className="task-action-error" role="alert">{actionError.message}</p> : null}
    </>
  )

  return (
    <TaskDrawerShell
      closeBlocked={isConfirmingDelete}
      details={(
        <>

      {isFetching && !task ? (
        <div className="task-detail-loading" aria-live="polite">
          <div className="task-skeleton-line task-skeleton-heading" />
          <div className="task-skeleton-line" />
          <div className="task-skeleton-line task-skeleton-line-short" />
        </div>
      ) : null}

      {error || (!isFetching && !task) ? (
        <div className="task-detail-error" role="alert">
          <h3>Task unavailable</h3>
          <p>{taskErrorMessage(error)}</p>
          <button className="secondary-action" onClick={() => void refetch()} type="button">
            Try again
          </button>
        </div>
      ) : null}

      {task ? (
        <>
          <div className="task-detail-heading">
            <span className={`task-priority task-priority-${task.priority.toLowerCase()}`}>
              {task.priority.charAt(0) + task.priority.slice(1).toLowerCase()} priority
            </span>
            {!isEditing ? <p>{task.description || 'No description has been added.'}</p> : null}
          </div>

          {canManageTask ? (
            <div className="task-detail-actions">
              <button
                className="secondary-action"
                disabled={isEditing || updateResult.isLoading || deleteResult.isLoading}
                onClick={() => {
                  beginAction()
                  setIsEditing(true)
                }}
                type="button"
              >
                Edit task
              </button>
              <button
                className="danger-action"
                disabled={deleteResult.isLoading || updateResult.isLoading}
                onClick={() => {
                  beginAction()
                  setIsConfirmingDelete(true)
                }}
                type="button"
              >
                Delete
              </button>
            </div>
          ) : null}

          {isEditing && canManageTask ? (
            <TaskForm
              currentUserId={currentUserId}
              error={updateResult.error}
              initialTask={task}
              isSubmitting={updateResult.isLoading}
              members={members}
              membersLoading={membersLoading}
              mode="edit"
              onCancel={() => setIsEditing(false)}
              onSubmit={handleUpdate}
            />
          ) : (
            <dl className="task-detail-list">
              <div><dt>Created by</dt><dd title={task.created_by}>{taskCreatorLabel(task, members)}</dd></div>
              <div><dt>Updated</dt><dd>{formatDate(task.updated_at)}</dd></div>
            </dl>
          )}

          <AttachmentPanel canManage={canEdit} taskId={task.id} />

          {isConfirmingDelete ? (
            <div className="task-delete-confirmation" role="alertdialog" aria-labelledby="task-delete-title">
              <div>
                <h3 id="task-delete-title">Delete this task?</h3>
                <p>The task will be removed from the active project board.</p>
              </div>
              <div>
                <button
                  className="secondary-action"
                  disabled={deleteResult.isLoading}
                  onClick={() => setIsConfirmingDelete(false)}
                  type="button"
                >
                  Cancel
                </button>
                <button
                  className="danger-action"
                  disabled={deleteResult.isLoading}
                  onClick={() => void handleDelete()}
                  type="button"
                >
                  {deleteResult.isLoading ? 'Deleting...' : 'Delete task'}
                </button>
              </div>
            </div>
          ) : null}

        </>
      ) : null}
        </>
      )}
      discussion={task ? (
        <CommentPanel
          canAdd={canEdit}
          currentUserId={currentUserId}
          isOwner={isOwner}
          members={members}
          membersLoading={membersLoading}
          taskId={taskId}
        />
      ) : null}
      initialTab={initialTab}
      notice={feedback || actionError ? notice : undefined}
      noticeTab={feedback?.tab ?? actionError?.tab}
      onClose={onClose}
      onTabChange={() => setFeedback(null)}
      taskId={taskId}
      title={task?.title ?? (error ? 'Task unavailable' : 'Loading task')}
      workflow={task ? (
        <>
          <dl className="task-detail-list task-detail-list-first">
            <div><dt>Status</dt><dd>{statusLabel(task.status)}</dd></div>
            <div>
              <dt>Assignees</dt>
              <dd>
                <TaskAssigneeSummary assignees={task.assignees} currentUserId={currentUserId} />
              </dd>
            </div>
          </dl>
          {canManageTask ? (
            <section className="task-detail-section" aria-labelledby="task-status-actions-title">
              <div>
                <h3 id="task-status-actions-title">Change status</h3>
                <p>Available transitions are provided by the Task API.</p>
              </div>
              {Array.isArray(task.allowed_next_statuses) ? (
                <div className="task-status-actions">
                  {task.allowed_next_statuses.map((nextStatus) => (
                    <button
                      className="secondary-action"
                      disabled={statusResult.isLoading}
                      key={nextStatus}
                      onClick={() => void handleStatusChange(nextStatus)}
                      type="button"
                    >
                      Move to {statusLabel(nextStatus)}
                    </button>
                  ))}
                  {task.allowed_next_statuses.length === 0 ? (
                    <p className="task-compatibility-note">No status transition is available.</p>
                  ) : null}
                </div>
              ) : (
                <p className="task-compatibility-note" role="status">
                  Status controls are unavailable because this Task response does not include
                  allowed_next_statuses.
                </p>
              )}
            </section>
          ) : null}

          <TaskStatusTransitionRequestPanel currentUserId={currentUserId} projectId={projectId} task={task} />

          {canEdit ? (
            <section className="task-detail-section" aria-labelledby="task-assignee-title">
                <div>
                  <h3 id="task-assignee-title">Assignees</h3>
                  <p>Assign this task to any current project members.</p>
                </div>
                <div className="task-assignee-actions">
                  <AssigneeSelector
                    currentUserId={currentUserId}
                    disabled={assigneeResult.isLoading}
                    id={`task-${task.id}-assignees`}
                    loading={membersLoading}
                    members={members}
                    onChange={setAssigneeIds}
                    value={assigneeIds}
                  />
                  <button
                    className="secondary-action"
                    disabled={assigneeResult.isLoading || sameAssigneeIds(assigneeIds, taskAssigneeIds)}
                    onClick={() => void handleAssignment()}
                    type="button"
                  >
                    {assigneeResult.isLoading ? 'Updating...' : 'Update assignees'}
                  </button>
                </div>
            </section>
          ) : null}

          <div className="task-watch-section">
            <div>
              <h3>Notifications</h3>
              <p>Watch this task to receive notification events when supported.</p>
            </div>
            {task.is_watching ? (
              <button
                className="secondary-action"
                disabled={unwatchResult.isLoading}
                onClick={() => void handleUnwatch()}
                type="button"
              >
                {unwatchResult.isLoading ? 'Stopping...' : 'Stop watching'}
              </button>
            ) : (
              <button
                className="primary-action"
                disabled={watchResult.isLoading}
                onClick={() => void handleWatch()}
                type="button"
              >
                {watchResult.isLoading ? 'Watching...' : 'Watch task'}
              </button>
            )}
          </div>
        </>
      ) : null}
    />
  )
}

export function TaskBoardPage({
  currentUserId,
  initialTaskId,
  initialTaskTab,
  onNavigate,
  projectId,
}: TaskBoardPageProps) {
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<TaskStatus | ''>('')
  const [priority, setPriority] = useState<TaskPriority | ''>('')
  const [assigneeId, setAssigneeId] = useState('')
  const [activeMobileStatus, setActiveMobileStatus] = useState<TaskStatus>('TODO')
  const [startAt, setStartAt] = useState(0)
  const [maxResults, setMaxResults] = useState(20)
  const [searchError, setSearchError] = useState<string | null>(null)
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null)
  const taskDrawerTriggerRef = useRef<HTMLButtonElement | null>(null)
  const [showCreateForm, setShowCreateForm] = useState(false)
  const [createFeedback, setCreateFeedback] = useState<string | null>(null)
  const [createTask, createResult] = useCreateTaskMutation()
  const realtime = useProjectRealtime(projectId, currentUserId)
  const openTaskId = initialTaskId ?? selectedTaskId

  const openTaskDetail = (taskId: string, trigger: HTMLButtonElement) => {
    taskDrawerTriggerRef.current = trigger
    if (initialTaskId) {
      onNavigate(`/projects/${projectId}/tasks`)
    }
    setSelectedTaskId(taskId)
  }

  const closeTaskDetail = () => {
    const trigger = taskDrawerTriggerRef.current
    taskDrawerTriggerRef.current = null
    setSelectedTaskId(null)
    if (initialTaskId) {
      onNavigate(`/projects/${projectId}/tasks`)
    }
    window.requestAnimationFrame(() => {
      if (trigger?.isConnected) {
        trigger.focus()
      }
    })
  }

  const taskParams = useMemo<TaskListParams>(() => ({
    projectId,
    assignee_id: assigneeId || undefined,
    keyword: keyword || undefined,
    status: status || undefined,
    priority: priority || undefined,
    start_at: startAt,
    max_results: maxResults,
  }), [assigneeId, keyword, maxResults, priority, projectId, startAt, status])

  const {
    data: project,
    error: projectError,
    isLoading: projectLoading,
    refetch: refetchProject,
  } = useGetProjectQuery(projectId)
  const [loadMembers] = useLazyGetProjectMembersQuery()
  const [members, setMembers] = useState<ProjectMember[]>([])
  const [membersLoading, setMembersLoading] = useState(true)
  const [membersError, setMembersError] = useState(false)
  const {
    data: taskPage,
    error: taskError,
    isFetching: tasksFetching,
    isLoading: tasksLoading,
    refetch,
  } = useGetTasksQuery(taskParams)

  useEffect(() => {
    let cancelled = false

    async function loadAllMembers() {
      setMembersLoading(true)
      setMembersError(false)
      const loadedMembers: ProjectMember[] = []
      let startAt = 0

      try {
        while (!cancelled) {
          const page = await loadMembers({
            projectId,
            start_at: startAt,
            max_results: 100,
          }, true).unwrap()
          loadedMembers.push(...page.items)

          if (page.is_last || page.items.length === 0) {
            break
          }
          startAt += page.items.length
        }

        if (!cancelled) {
          setMembers(loadedMembers)
        }
      } catch {
        if (!cancelled) {
          setMembers([])
          setMembersError(true)
        }
      } finally {
        if (!cancelled) {
          setMembersLoading(false)
        }
      }
    }

    void loadAllMembers()
    return () => {
      cancelled = true
    }
  }, [loadMembers, projectId])

  const currentRole = project?.owner_id === currentUserId
    ? 'OWNER'
    : members.find(({ user_id }) => user_id === currentUserId)?.role
  const isViewer = currentRole === 'VIEWER'
  const canEdit = currentRole === 'OWNER' || currentRole === 'EDITOR'
  const filtersActive = Boolean(keyword || status || priority || assigneeId)

  const tasksByStatus = useMemo(() => {
    const grouped: Record<TaskStatus, Task[]> = {
      TODO: [],
      IN_PROGRESS: [],
      DONE: [],
    }
    taskPage?.items.forEach((task) => grouped[task.status].push(task))
    return grouped
  }, [taskPage])

  const handleSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (Array.from(keywordInput).some((character) => /\p{Cc}/u.test(character))) {
      setSearchError('Search cannot contain control characters.')
      return
    }
    setSearchError(null)
    setKeyword(keywordInput.trim())
    setStartAt(0)
  }

  const clearFilters = () => {
    setKeywordInput('')
    setKeyword('')
    setStatus('')
    setPriority('')
    setAssigneeId('')
    setStartAt(0)
    setSearchError(null)
  }

  const handleCreateTask = async (input: CreateTaskInput | UpdateTaskInput) => {
    setCreateFeedback(null)
    try {
      const createdTask = await createTask({
        input: input as CreateTaskInput,
        projectId,
      }).unwrap()
      setShowCreateForm(false)
      setCreateFeedback('Task created successfully.')
      setSelectedTaskId(createdTask.id)
    } catch {
      // RTK Query exposes the normalized error to TaskForm.
    }
  }

  if (projectLoading) {
    return <BoardSkeleton />
  }

  if (projectError || !project) {
    const feedback = projectRouteFeedback(projectError)
    return (
      <ProjectFeedback
        primaryAction={{ label: 'Back to projects', onClick: () => onNavigate('/projects') }}
        secondaryAction={feedback.retryable ? { label: 'Try again', onClick: () => void refetchProject() } : undefined}
        message={feedback.message}
        title={feedback.title}
        tone="error"
      />
    )
  }

  return (
    <>
      <button className="back-link" onClick={() => onNavigate(`/projects/${projectId}`)} type="button">
        <span aria-hidden="true">←</span>
        Project overview
      </button>

      <div className="task-page-heading">
        <div>
          <p className="page-context">{project.name}</p>
          <div className="task-title-row">
            <h1>Task board</h1>
            <span className="role-badge">
              {membersLoading ? 'Checking access…' : roleLabel(currentRole)}
            </span>
          </div>
          <p>Search the project backlog and review work across each workflow stage.</p>

          <RealtimeConnectionStatus
            errorCode={realtime.errorCode}
            onReconnect={realtime.reconnect}
            status={realtime.status}
          />
        </div>
        <div className="task-heading-actions">
          <button
            className="secondary-action"
            onClick={() => onNavigate(`/projects/${projectId}/members`)}
            type="button"
          >
            Project members
          </button>
          {canEdit ? (
            <button
              className="primary-action"
              onClick={() => {
                setCreateFeedback(null)
                setShowCreateForm(true)
              }}
              type="button"
            >
              Create task
            </button>
          ) : null}
        </div>
      </div>

      {membersError ? (
        <div className="project-feedback project-feedback-error" role="alert">
          <h2>Project members unavailable</h2>
          <p>Task assignment and editing controls are unavailable until the member list can be loaded.</p>
        </div>
      ) : null}

      {isViewer ? (
        <div className="task-readonly-notice" role="status">
          <strong>Read-only board.</strong>
          <span>You can review tasks and watch them, but task changes are unavailable to Viewers.</span>
        </div>
      ) : null}

      {createFeedback ? (
        <p className="task-action-feedback task-page-feedback" role="status">
          {createFeedback}
        </p>
      ) : null}

      {showCreateForm && canEdit ? (
        <section className="task-create-panel" aria-labelledby="create-task-title">
          <div className="task-create-heading">
            <div>
              <p className="page-context">New work item</p>
              <h2 id="create-task-title">Create a task</h2>
              <p>Add the core details now. Status starts at To do.</p>
            </div>
          </div>
          <TaskForm
            currentUserId={currentUserId}
            error={createResult.error}
            isSubmitting={createResult.isLoading}
            members={members}
            membersLoading={membersLoading}
            mode="create"
            onCancel={() => setShowCreateForm(false)}
            onSubmit={handleCreateTask}
          />
        </section>
      ) : null}

      <section className="task-toolbar" aria-label="Task search and filters">
        <form className="task-search" onSubmit={handleSearch}>
          <label htmlFor="task-keyword">Search tasks</label>
          <div>
            <input
              aria-describedby={searchError ? 'task-search-error' : undefined}
              aria-invalid={Boolean(searchError)}
              id="task-keyword"
              onChange={(event) => {
                setKeywordInput(event.target.value)
                if (searchError) {
                  setSearchError(null)
                }
              }}
              placeholder="Search by task title"
              type="search"
              value={keywordInput}
            />
            <button className="primary-action" type="submit">Search</button>
          </div>
          {searchError ? <p id="task-search-error" role="alert">{searchError}</p> : null}
        </form>

        <div className="task-filter">
          <label htmlFor="task-status-filter">Status</label>
          <select
            id="task-status-filter"
            onChange={(event) => {
              const nextStatus = event.target.value as TaskStatus | ''
              setStatus(nextStatus)
              if (nextStatus) {
                setActiveMobileStatus(nextStatus)
              }
              setStartAt(0)
            }}
            value={status}
          >
            <option value="">All statuses</option>
            <option value="TODO">To do</option>
            <option value="IN_PROGRESS">In progress</option>
            <option value="DONE">Done</option>
          </select>
        </div>

        <div className="task-filter">
          <label htmlFor="task-priority-filter">Priority</label>
          <select
            id="task-priority-filter"
            onChange={(event) => {
              setPriority(event.target.value as TaskPriority | '')
              setStartAt(0)
            }}
            value={priority}
          >
            <option value="">All priorities</option>
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
          </select>
        </div>

        <div className="task-filter">
          <label htmlFor="task-assignee-filter">Assignee</label>
          <select
            id="task-assignee-filter"
            onChange={(event) => {
              setAssigneeId(event.target.value)
              setStartAt(0)
            }}
            value={assigneeId}
          >
            <option value="">All assignees</option>
            {members.map((member) => (
              <option key={member.user_id} value={member.user_id}>
                {memberLabel(member, currentUserId)}
              </option>
            ))}
          </select>
        </div>

        <div className="task-filter task-page-size">
          <label htmlFor="task-page-size">Per page</label>
          <select
            id="task-page-size"
            onChange={(event) => {
              setMaxResults(Number(event.target.value))
              setStartAt(0)
            }}
            value={maxResults}
          >
            {PAGE_SIZE_OPTIONS.map((value) => (
              <option key={value} value={value}>{value}</option>
            ))}
          </select>
        </div>

        {filtersActive ? (
          <button className="text-action task-clear-filters" onClick={clearFilters} type="button">
            Clear filters
          </button>
        ) : null}
      </section>

      {taskError ? (
        <div className="project-feedback project-feedback-error task-board-error" role="alert">
          <h2>Tasks unavailable</h2>
          <p>{taskErrorMessage(taskError)}</p>
          <button className="secondary-action" onClick={() => void refetch()} type="button">
            Try again
          </button>
        </div>
      ) : null}

      {!taskError ? (
        <div className="task-workspace">
          <section aria-label="Task board">
            <div className="task-result-summary" aria-live="polite">
              <p>
                <strong>{taskPage?.total ?? 0}</strong>
                {' '}
                {taskPage?.total === 1 ? 'task' : 'tasks'}
                {filtersActive ? ' matching your filters' : ' in this project'}
              </p>
              {tasksFetching && !tasksLoading ? <span>Refreshing…</span> : null}
            </div>

            {tasksLoading ? <BoardSkeleton /> : null}

            {!tasksLoading && taskPage ? (
              <>
                <div className="task-status-tabs" aria-label="Choose task status" role="group">
                  {TASK_COLUMNS.map(({ label, status: columnStatus }) => (
                    <button
                      aria-controls={`task-column-${columnStatus}`}
                      aria-pressed={activeMobileStatus === columnStatus}
                      key={columnStatus}
                      onClick={() => setActiveMobileStatus(columnStatus)}
                      type="button"
                    >
                      <span>{label}</span>
                      <span aria-label={`${tasksByStatus[columnStatus].length} tasks`}>
                        {tasksByStatus[columnStatus].length}
                      </span>
                    </button>
                  ))}
                </div>
                <div
                  aria-label="Task board columns"
                  className="task-board-columns"
                  role="region"
                  tabIndex={0}
                >
                  {TASK_COLUMNS.map(({ description, label, status: columnStatus }) => (
                    <section
                      aria-label={`${label} tasks, ${tasksByStatus[columnStatus].length} on this page`}
                      className={`task-column task-column-${columnStatus.toLowerCase()}${activeMobileStatus === columnStatus ? '' : ' task-column-mobile-hidden'}`}
                      id={`task-column-${columnStatus}`}
                      key={columnStatus}
                      tabIndex={0}
                    >
                      <div className="task-column-heading">
                        <div>
                          <h2>{label}</h2>
                          <p>{description}</p>
                        </div>
                        <span aria-label={`${tasksByStatus[columnStatus].length} tasks in ${label}`}>
                          {tasksByStatus[columnStatus].length}
                        </span>
                      </div>
                      <div className="task-column-items">
                        {tasksByStatus[columnStatus].map((task) => (
                          <TaskCard
                            currentUserId={currentUserId}
                            key={task.id}
                            onOpen={openTaskDetail}
                            task={task}
                          />
                        ))}
                        {tasksByStatus[columnStatus].length === 0 ? (
                          <div className="task-column-empty">
                            <strong>{filtersActive ? 'No matching tasks' : 'No tasks yet'}</strong>
                            <span>
                              {filtersActive
                                ? `No filtered tasks are in ${label}.`
                                : `Tasks in ${label} will appear here.`}
                            </span>
                          </div>
                        ) : null}
                      </div>
                    </section>
                  ))}
                </div>
              </>
            ) : null}

            {taskPage && taskPage.total > 0 ? (
              <nav className="task-pagination" aria-label="Task pages">
                <p>
                  Showing {taskPage.start_at + 1}–
                  {Math.min(taskPage.start_at + taskPage.items.length, taskPage.total)} of {taskPage.total}
                </p>
                <div>
                  <button
                    className="secondary-action"
                    disabled={taskPage.start_at === 0 || tasksFetching}
                    onClick={() => setStartAt(Math.max(0, startAt - maxResults))}
                    type="button"
                  >
                    Previous
                  </button>
                  <button
                    className="secondary-action"
                    disabled={taskPage.is_last || tasksFetching}
                    onClick={() => setStartAt(startAt + maxResults)}
                    type="button"
                  >
                    Next
                  </button>
                </div>
              </nav>
            ) : null}
          </section>

          {openTaskId ? (
            <TaskDetailPanel
              canEdit={canEdit}
              currentUserId={currentUserId}
              initialTab={initialTaskTab}
              isOwner={currentRole === 'OWNER'}
              key={openTaskId}
              members={members}
              membersLoading={membersLoading}
              onClose={closeTaskDetail}
              onDeleted={() => {
                closeTaskDetail()
                if (canEdit) {
                  setCreateFeedback('Task deleted.')
                }
              }}
              projectId={projectId}
              taskId={openTaskId}
            />
          ) : null}
        </div>
      ) : null}
    </>
  )
}
