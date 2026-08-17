import { useState, type FormEvent } from 'react'
import { useListProjectsQuery } from './projectApi'
import { projectErrorMessage } from './projectErrors'
import { ProjectFeedback } from './ProjectFeedback'
import { ProjectSkeleton } from './ProjectSkeleton'

const PAGE_SIZE = 8

interface ProjectListPageProps {
  onNavigate: (path: string) => void
}

function formatUpdatedAt(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(value))
}

export function ProjectListPage({ onNavigate }: ProjectListPageProps) {
  const [startAt, setStartAt] = useState(0)
  const [keywordInput, setKeywordInput] = useState('')
  const [keyword, setKeyword] = useState('')
  const { data, error, isFetching, isLoading, refetch } = useListProjectsQuery({
    keyword: keyword || undefined,
    max_results: PAGE_SIZE,
    start_at: startAt,
  })

  const handleSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setStartAt(0)
    setKeyword(keywordInput.trim())
  }

  const clearSearch = () => {
    setKeywordInput('')
    setKeyword('')
    setStartAt(0)
  }

  const isSearching = keyword.length > 0

  return (
    <>
      <div className="page-heading">
        <div>
          <p className="page-context">Your workspace</p>
          <h1>Projects</h1>
          <p>Choose a project to view its details, or start a new workspace.</p>
        </div>
        <button className="primary-action" onClick={() => onNavigate('/projects/new')} type="button">
          <span aria-hidden="true">＋</span>
          New project
        </button>
      </div>

      <form className="project-search" onSubmit={handleSearch} role="search">
        <label htmlFor="project-search">Search projects</label>
        <div className="project-search-controls">
          <input
            id="project-search"
            maxLength={100}
            onChange={(event) => setKeywordInput(event.target.value)}
            placeholder="Search by project name or description"
            type="search"
            value={keywordInput}
          />
          {keywordInput || keyword ? (
            <button className="text-action project-search-clear" onClick={clearSearch} type="button">
              Clear
            </button>
          ) : null}
          <button className="secondary-action" disabled={isFetching} type="submit">
            Search
          </button>
        </div>
      </form>

      {isLoading ? <ProjectSkeleton /> : null}

      {!isLoading && error ? (
        <ProjectFeedback
          action={{ label: 'Try again', onClick: () => void refetch() }}
          message={projectErrorMessage(error)}
          title="Projects are unavailable"
          tone="error"
        />
      ) : null}

      {!isLoading && !error && data?.items.length === 0 ? (
        <ProjectFeedback
          action={isSearching
            ? { label: 'Clear search', onClick: clearSearch }
            : { label: 'Create your first project', onClick: () => onNavigate('/projects/new') }}
          message={isSearching
            ? `No projects match “${keyword}”. Try another name or clear the search.`
            : 'Projects keep tasks, people, and decisions together. Create one when you are ready to begin.'}
          title={isSearching ? 'No matching projects' : 'No projects yet'}
        />
      ) : null}

      {!error && data && data.items.length > 0 ? (
        <section className="project-list-section" aria-busy={isFetching}>
          <div className="list-summary" aria-live="polite">
            <span>
              {data.total} {isSearching ? 'matching ' : ''}{data.total === 1 ? 'project' : 'projects'}
              {isSearching ? ` for “${keyword}”` : ''}
            </span>
            {isFetching && !isLoading ? <span>Refreshing…</span> : null}
          </div>
          <div className="project-list">
            {data.items.map((project) => (
              <button
                className="project-list-row"
                key={project.id}
                onClick={() => onNavigate(`/projects/${project.id}`)}
                type="button"
              >
                <span className="project-monogram" aria-hidden="true">
                  {project.name.trim().charAt(0).toUpperCase()}
                </span>
                <span className="project-row-copy">
                  <strong>{project.name}</strong>
                  <span>{project.description || 'No description provided.'}</span>
                </span>
                <span className="project-row-meta">
                  Updated {formatUpdatedAt(project.updated_at)}
                  <span aria-hidden="true">→</span>
                </span>
              </button>
            ))}
          </div>
          <nav className="pagination" aria-label="Project pages">
            <button
              className="secondary-action"
              disabled={data.start_at === 0 || isFetching}
              onClick={() => setStartAt(Math.max(0, data.start_at - data.max_results))}
              type="button"
            >
              Previous
            </button>
            <span>
              {data.start_at + 1}–{Math.min(data.start_at + data.items.length, data.total)} of {data.total}
            </span>
            <button
              className="secondary-action"
              disabled={data.is_last || isFetching}
              onClick={() => setStartAt(data.start_at + data.max_results)}
              type="button"
            >
              Next
            </button>
          </nav>
        </section>
      ) : null}
    </>
  )
}
