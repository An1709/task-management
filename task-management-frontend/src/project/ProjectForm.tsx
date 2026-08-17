import { useState, type FormEvent } from 'react'
import type { ProjectInput } from './project.types'
import type { ProjectFieldErrors } from './projectErrors'

interface ProjectFormProps {
  errorMessage?: string | null
  fieldErrors: ProjectFieldErrors
  initialValue?: ProjectInput
  onCancel: () => void
  onSubmit: (input: ProjectInput) => Promise<void>
  pending: boolean
  submitLabel: string
}

export function ProjectForm({
  errorMessage,
  fieldErrors,
  initialValue = { description: null, name: '' },
  onCancel,
  onSubmit,
  pending,
  submitLabel,
}: ProjectFormProps) {
  const [name, setName] = useState(initialValue.name)
  const [description, setDescription] = useState(initialValue.description ?? '')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!pending) {
      await onSubmit({ description, name })
    }
  }

  return (
    <form className="project-form" onSubmit={(event) => void handleSubmit(event)}>
      {errorMessage ? (
        <div className="form-alert" role="alert">
          <p>{errorMessage}</p>
        </div>
      ) : null}
      <div className="form-field">
        <label htmlFor="project-name">Project name</label>
        <input
          aria-describedby={fieldErrors.name ? 'project-name-error' : 'project-name-help'}
          aria-invalid={Boolean(fieldErrors.name)}
          autoFocus
          id="project-name"
          maxLength={150}
          name="name"
          onChange={(event) => setName(event.target.value)}
          required
          value={name}
        />
        {fieldErrors.name ? (
          <p className="field-error" id="project-name-error">{fieldErrors.name}</p>
        ) : (
          <p className="field-help" id="project-name-help">Use a clear name your team will recognize.</p>
        )}
      </div>
      <div className="form-field">
        <div className="field-label-row">
          <label htmlFor="project-description">Description</label>
          <span>Optional</span>
        </div>
        <textarea
          aria-describedby={fieldErrors.description ? 'project-description-error' : 'project-description-help'}
          aria-invalid={Boolean(fieldErrors.description)}
          id="project-description"
          name="description"
          onChange={(event) => setDescription(event.target.value)}
          rows={5}
          value={description}
        />
        {fieldErrors.description ? (
          <p className="field-error" id="project-description-error">{fieldErrors.description}</p>
        ) : (
          <p className="field-help" id="project-description-help">Summarize the work this project will contain.</p>
        )}
      </div>
      <div className="form-actions">
        <button className="secondary-action" disabled={pending} onClick={onCancel} type="button">
          Cancel
        </button>
        <button className="primary-action" disabled={pending} type="submit">
          {pending ? 'Saving…' : submitLabel}
        </button>
      </div>
    </form>
  )
}
