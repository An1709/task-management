import { useState } from 'react'
import {
  useDeleteProjectMutation,
  useGetProjectQuery,
  useUpdateProjectMutation,
} from './projectApi'
import {
  projectErrorMessage,
  projectRouteFeedback,
  projectFieldErrorsFrom,
  type ProjectFieldErrors,
} from './projectErrors'
import { ProjectFeedback } from './ProjectFeedback'
import { ProjectForm } from './ProjectForm'
import { ProjectSkeleton } from './ProjectSkeleton'
import type { ProjectInput } from './project.types'

interface ProjectSettingsPageProps {
  currentUserId: string
  onNavigate: (path: string) => void
  projectId: string
}

export function ProjectSettingsPage({
  currentUserId,
  onNavigate,
  projectId,
}: ProjectSettingsPageProps) {
  const { data: project, error, isLoading, refetch } = useGetProjectQuery(projectId)
  const [updateProject, updateState] = useUpdateProjectMutation()
  const [deleteProject, deleteState] = useDeleteProjectMutation()
  const [fieldErrors, setFieldErrors] = useState<ProjectFieldErrors>({})
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)
  const [confirmingDelete, setConfirmingDelete] = useState(false)

  if (isLoading) {
    return <ProjectSkeleton />
  }

  if (error || !project) {
    const feedback = projectRouteFeedback(error)
    return (
      <ProjectFeedback
        primaryAction={{ label: 'Back to projects', onClick: () => onNavigate('/projects') }}
        secondaryAction={feedback.retryable ? { label: 'Try again', onClick: () => void refetch() } : undefined}
        message={feedback.message}
        title={feedback.title}
        tone="error"
      />
    )
  }

  if (project.owner_id !== currentUserId) {
    return (
      <ProjectFeedback
        message="You do not have permission to perform this action."
        primaryAction={{ label: 'Back to project', onClick: () => onNavigate(`/projects/${project.id}`) }}
        title="Permission denied"
        tone="error"
      />
    )
  }

  async function handleUpdate(input: ProjectInput) {
    setFieldErrors({})
    setErrorMessage(null)
    setSaved(false)

    if (!input.name.trim()) {
      setFieldErrors({ name: 'Project name is required.' })
      return
    }

    try {
      await updateProject({
        input: {
          description: input.description?.trim() || null,
          name: input.name.trim(),
        },
        projectId,
      }).unwrap()
      setSaved(true)
    } catch (updateError) {
      const nextFieldErrors = projectFieldErrorsFrom(updateError)
      setFieldErrors(nextFieldErrors)
      if (Object.keys(nextFieldErrors).length === 0) {
        setErrorMessage(projectErrorMessage(updateError))
      }
    }
  }

  async function handleDelete() {
    setErrorMessage(null)
    try {
      await deleteProject(projectId).unwrap()
      onNavigate('/projects')
    } catch (deleteError) {
      setErrorMessage(projectErrorMessage(deleteError))
      setConfirmingDelete(false)
    }
  }

  return (
    <div className="settings-page">
      <button className="back-link" onClick={() => onNavigate(`/projects/${project.id}`)} type="button">
        <span aria-hidden="true">←</span>
        Project detail
      </button>
      <div className="page-heading compact-heading">
        <div>
          <p className="page-context">Owner controls</p>
          <h1>Project settings</h1>
          <p>Update the project identity or remove this workspace.</p>
        </div>
      </div>
      {saved ? (
        <p className="success-notice" role="status">Project settings saved.</p>
      ) : null}
      <section className="settings-section" aria-labelledby="general-settings">
        <div className="settings-section-heading">
          <h2 id="general-settings">General</h2>
          <p>Changes are visible to every member of this project.</p>
        </div>
        <ProjectForm
          errorMessage={errorMessage}
          fieldErrors={fieldErrors}
          initialValue={{
            description: project.description ?? '',
            name: project.name,
          }}
          onCancel={() => onNavigate(`/projects/${project.id}`)}
          onSubmit={handleUpdate}
          pending={updateState.isLoading}
          submitLabel="Save changes"
        />
      </section>
      <section className="settings-section" aria-labelledby="webhook-settings">
        <div className="settings-section-heading">
          <h2 id="webhook-settings">Slack webhooks</h2>
          <p>Send task-completion and new-comment events to a Slack incoming webhook.</p>
        </div>
        <button
          className="secondary-action settings-section-action"
          onClick={() => onNavigate(`/projects/${project.id}/webhooks`)}
          type="button"
        >
          Manage Slack webhooks
        </button>
      </section>
      <section className="settings-section danger-section" aria-labelledby="danger-zone">
        <div className="settings-section-heading">
          <h2 id="danger-zone">Delete project</h2>
          <p>Deleting a project removes it from normal access for every member.</p>
        </div>
        {confirmingDelete ? (
          <div className="delete-confirmation" role="alert">
            <strong>Delete “{project.name}”?</strong>
            <p>This action cannot be undone from the application.</p>
            <div className="form-actions">
              <button
                className="secondary-action"
                disabled={deleteState.isLoading}
                onClick={() => setConfirmingDelete(false)}
                type="button"
              >
                Keep project
              </button>
              <button
                className="danger-action"
                disabled={deleteState.isLoading}
                onClick={() => void handleDelete()}
                type="button"
              >
                {deleteState.isLoading ? 'Deleting…' : 'Delete project'}
              </button>
            </div>
          </div>
        ) : (
          <button className="danger-action" onClick={() => setConfirmingDelete(true)} type="button">
            Delete project
          </button>
        )}
      </section>
    </div>
  )
}
