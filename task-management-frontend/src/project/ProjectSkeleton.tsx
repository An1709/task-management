export function ProjectSkeleton() {
  return (
    <div className="project-skeleton-list" aria-label="Loading projects" aria-busy="true">
      {[0, 1, 2].map((item) => (
        <div className="project-skeleton-row" key={item}>
          <span />
          <div><span /><span /></div>
          <span />
        </div>
      ))}
    </div>
  )
}
