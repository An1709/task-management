import { useState } from 'react'
import { useCreateProjectMutation } from './projectApi'
import {
  projectErrorMessage,
  projectFieldErrorsFrom,
  type ProjectFieldErrors,
} from './projectErrors'
import { ProjectForm } from './ProjectForm'
import type { ProjectInput } from './project.types'

interface CreateProjectPageProps {
  onNavigate: (path: string) => void
}

export function CreateProjectPage({ onNavigate }: CreateProjectPageProps) {
  const [createProject, { isLoading }] = useCreateProjectMutation()
  const [fieldErrors, setFieldErrors] = useState<ProjectFieldErrors>({})
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  async function handleSubmit(input: ProjectInput) {
    setFieldErrors({})
    setErrorMessage(null)

    if (!input.name.trim()) {
      setFieldErrors({ name: 'Project name is required.' })
      return
    }

    try {
      const project = await createProject({
        description: input.description?.trim() || null,
        name: input.name.trim(),
      }).unwrap()
      onNavigate(`/projects/${project.id}`)
    } catch (error) {
      const nextFieldErrors = projectFieldErrorsFrom(error)
      setFieldErrors(nextFieldErrors)
      if (Object.keys(nextFieldErrors).length === 0) {
        setErrorMessage(projectErrorMessage(error))
      }
    }
  }

  return (
    <div className="project-form-page">
      <button className="back-link" onClick={() => onNavigate('/projects')} type="button">
        <span aria-hidden="true">←</span>
        Projects
      </button>
      <div className="page-heading compact-heading">
        <div>
          <p className="page-context">New workspace</p>
          <h1>Create a project</h1>
          <p>Give your team a clear place to organize the work ahead.</p>
        </div>
      </div>
      <ProjectForm
        errorMessage={errorMessage}
        fieldErrors={fieldErrors}
        onCancel={() => onNavigate('/projects')}
        onSubmit={handleSubmit}
        pending={isLoading}
        submitLabel="Create project"
      />
    </div>
  )
}
