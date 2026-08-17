import { useState } from 'react'
import { useGetProjectQuery } from './projectApi'
import { projectRouteFeedback } from './projectErrors'
import { ProjectFeedback } from './ProjectFeedback'
import { ProjectSkeleton } from './ProjectSkeleton'

interface ProjectDetailPageProps {
  currentUserId: string
  onNavigate: (path: string) => void
  projectId: string
}

const DESCRIPTION_PREVIEW_CHARACTER_LIMIT = 360
const DESCRIPTION_PREVIEW_LINE_LIMIT = 5

function formatDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'long',
  }).format(new Date(value))
}

export function ProjectDetailPage({
  currentUserId,
  onNavigate,
  projectId,
}: ProjectDetailPageProps) {
  const { data: project, error, isLoading, refetch } = useGetProjectQuery(projectId)
  const [expandedDescriptionProjectId, setExpandedDescriptionProjectId] = useState<string | null>(null)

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

  const isOwner = project.owner_id === currentUserId
  const hasDescription = Boolean(project.description?.trim())
  const description = hasDescription ? project.description! : 'No description provided.'
  const shouldCollapseDescription = hasDescription && (
    description.length > DESCRIPTION_PREVIEW_CHARACTER_LIMIT
    || description.split(/\r?\n/).length > DESCRIPTION_PREVIEW_LINE_LIMIT
  )
  const descriptionId = `project-description-${project.id}`
  const isDescriptionExpanded = expandedDescriptionProjectId === project.id

  return (
    <>
      <button className="back-link" onClick={() => onNavigate('/projects')} type="button">
        <span aria-hidden="true">←</span>
        Projects
      </button>
      <div className="detail-heading">
        <div className="project-monogram detail-monogram" aria-hidden="true">
          {project.name.trim().charAt(0).toUpperCase()}
        </div>
        <div>
          <div className="detail-title-row">
            <h1>{project.name}</h1>
            <span className="role-badge">{isOwner ? 'Owner' : 'Member'}</span>
          </div>
        </div>
        <div className="detail-heading-actions">
          <button
            className="primary-action"
            onClick={() => onNavigate(`/projects/${project.id}/tasks`)}
            type="button"
          >
            Open task board
          </button>
          <button
            className="secondary-action"
            onClick={() => onNavigate(`/projects/${project.id}/members`)}
            type="button"
          >
            Members
          </button>
          {isOwner ? (
            <button
              className="secondary-action"
              onClick={() => onNavigate(`/projects/${project.id}/settings`)}
              type="button"
            >
              Project settings
            </button>
          ) : null}
        </div>
      </div>
      <section className="project-overview" aria-labelledby="overview-title">
        <div>
          <p className="page-context">Project overview</p>
          <h2 id="overview-title">Workspace details</h2>
        </div>
        <dl>
          <div>
            <dt>Description</dt>
            <dd
              className={`project-description${hasDescription ? '' : ' project-description-empty'}`}
            >
              <p
                className={`project-description-content${
                  shouldCollapseDescription && !isDescriptionExpanded
                    ? ' project-description-content-collapsed'
                    : ''
                }`}
                id={descriptionId}
              >
                {description}
              </p>
              {shouldCollapseDescription ? (
                <button
                  aria-controls={descriptionId}
                  aria-expanded={isDescriptionExpanded}
                  className="text-action project-description-toggle"
                  onClick={() => setExpandedDescriptionProjectId((expandedProjectId) => (
                    expandedProjectId === project.id ? null : project.id
                  ))}
                  type="button"
                >
                  {isDescriptionExpanded ? 'Show less' : 'Show more'}
                </button>
              ) : null}
            </dd>
          </div>
          <div>
            <dt>Created</dt>
            <dd>{formatDate(project.created_at)}</dd>
          </div>
          <div>
            <dt>Last updated</dt>
            <dd>{formatDate(project.updated_at)}</dd>
          </div>
          <div>
            <dt>Your access</dt>
            <dd>{isOwner ? 'Owner — full project control' : 'Project member — role-based access'}</dd>
          </div>
        </dl>
      </section>
    </>
  )
}
