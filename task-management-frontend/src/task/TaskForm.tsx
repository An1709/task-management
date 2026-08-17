import { useState, type FormEvent } from 'react'
import type { ProjectMember } from '../member/member.types'
import { AssigneeSelector } from './AssigneeSelector'
import { taskFieldErrorsFrom, type TaskFieldErrors } from './taskErrors'
import type {
  CreateTaskInput,
  Task,
  TaskPriority,
  UpdateTaskInput,
} from './task.types'

interface TaskFormProps {
  currentUserId: string
  error?: unknown
  initialTask?: Task
  isSubmitting: boolean
  members: ProjectMember[]
  membersLoading: boolean
  mode: 'create' | 'edit'
  onCancel: () => void
  onSubmit: (input: CreateTaskInput | UpdateTaskInput) => Promise<void>
}

export function TaskForm({
  currentUserId,
  error,
  initialTask,
  isSubmitting,
  members,
  membersLoading,
  mode,
  onCancel,
  onSubmit,
}: TaskFormProps) {
  const [title, setTitle] = useState(initialTask?.title ?? '')
  const [description, setDescription] = useState(initialTask?.description ?? '')
  const [priority, setPriority] = useState<TaskPriority>(initialTask?.priority ?? 'MEDIUM')
  const [assigneeIds, setAssigneeIds] = useState<string[]>(initialTask?.assignees.map(({ user_id }) => user_id) ?? [])
  const [localErrors, setLocalErrors] = useState<TaskFieldErrors>({})
  const serverErrors = taskFieldErrorsFrom(error)
  const formPrefix = mode === 'create' ? 'create-task' : `edit-task-${initialTask?.id}`

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isSubmitting) {
      return
    }
    const trimmedTitle = title.trim()
    if (!trimmedTitle) {
      setLocalErrors({ title: 'Task title is required.' })
      return
    }

    setLocalErrors({})
    const sharedInput = {
      title: trimmedTitle,
      description: description.trim() || undefined,
      priority,
    }
    await onSubmit(
      mode === 'create'
        ? { ...sharedInput, assignee_ids: assigneeIds }
        : sharedInput,
    )
  }

  const fieldErrors = { ...serverErrors, ...localErrors }

  return (
    <form className="task-form" onSubmit={(event) => void handleSubmit(event)}>
      <div className="task-form-field">
        <label htmlFor={`${formPrefix}-title`}>Task title</label>
        <input
          aria-describedby={fieldErrors.title ? `${formPrefix}-title-error` : undefined}
          aria-invalid={Boolean(fieldErrors.title)}
          autoFocus={mode === 'create'}
          disabled={isSubmitting}
          id={`${formPrefix}-title`}
          maxLength={200}
          onChange={(event) => {
            setTitle(event.target.value)
            if (localErrors.title) {
              setLocalErrors({})
            }
          }}
          placeholder="Describe the work to be done"
          value={title}
        />
        {fieldErrors.title ? (
          <p className="task-field-error" id={`${formPrefix}-title-error`} role="alert">
            {fieldErrors.title}
          </p>
        ) : null}
      </div>

      <div className="task-form-field">
        <label htmlFor={`${formPrefix}-description`}>
          Description <span>Optional</span>
        </label>
        <textarea
          aria-describedby={fieldErrors.description ? `${formPrefix}-description-error` : undefined}
          aria-invalid={Boolean(fieldErrors.description)}
          disabled={isSubmitting}
          id={`${formPrefix}-description`}
          onChange={(event) => setDescription(event.target.value)}
          placeholder="Add context, acceptance notes, or an expected outcome"
          rows={4}
          value={description}
        />
        {fieldErrors.description ? (
          <p className="task-field-error" id={`${formPrefix}-description-error`} role="alert">
            {fieldErrors.description}
          </p>
        ) : null}
      </div>

      <div className="task-form-row">
        <div className="task-form-field">
          <label htmlFor={`${formPrefix}-priority`}>Priority</label>
          <select
            aria-describedby={fieldErrors.priority ? `${formPrefix}-priority-error` : undefined}
            aria-invalid={Boolean(fieldErrors.priority)}
            disabled={isSubmitting}
            id={`${formPrefix}-priority`}
            onChange={(event) => setPriority(event.target.value as TaskPriority)}
            value={priority}
          >
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
          </select>
          {fieldErrors.priority ? (
            <p className="task-field-error" id={`${formPrefix}-priority-error`} role="alert">
              {fieldErrors.priority}
            </p>
          ) : null}
        </div>

        {mode === 'create' ? (
          <AssigneeSelector
            currentUserId={currentUserId}
            disabled={isSubmitting}
            error={fieldErrors.assignee_ids}
            id={`${formPrefix}-assignees`}
            loading={membersLoading}
            members={members}
            onChange={setAssigneeIds}
            value={assigneeIds}
          />
        ) : null}
      </div>

      <div className="task-form-actions">
        <button className="secondary-action" disabled={isSubmitting} onClick={onCancel} type="button">
          Cancel
        </button>
        <button className="primary-action" disabled={isSubmitting} type="submit">
          {isSubmitting
            ? (mode === 'create' ? 'Creating…' : 'Saving…')
            : (mode === 'create' ? 'Create task' : 'Save changes')}
        </button>
      </div>
    </form>
  )
}
