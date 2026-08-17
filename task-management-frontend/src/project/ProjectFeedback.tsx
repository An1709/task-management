interface ProjectFeedbackProps {
  action?: {
    label: string
    onClick: () => void
  }
  primaryAction?: {
    label: string
    onClick: () => void
  }
  secondaryAction?: {
    label: string
    onClick: () => void
  }
  message: string
  title: string
  tone?: 'error' | 'neutral'
}

export function ProjectFeedback({
  action,
  message,
  primaryAction,
  secondaryAction,
  title,
  tone = 'neutral',
}: ProjectFeedbackProps) {
  return (
    <section
      className={`project-feedback project-feedback-${tone}`}
      aria-live={tone === 'error' ? 'assertive' : 'polite'}
    >
      <div className="feedback-symbol" aria-hidden="true">
        {tone === 'error' ? '!' : '·'}
      </div>
      <h2>{title}</h2>
      <p>{message}</p>
      {primaryAction || secondaryAction || action ? (
        <div className="project-feedback-actions">
          {primaryAction ? (
            <button className="primary-action project-inline-action" onClick={primaryAction.onClick} type="button">
              {primaryAction.label}
            </button>
          ) : null}
          {secondaryAction ? (
            <button className="secondary-action project-inline-action" onClick={secondaryAction.onClick} type="button">
              {secondaryAction.label}
            </button>
          ) : null}
          {action ? (
            <button className="secondary-action project-inline-action" onClick={action.onClick} type="button">
              {action.label}
            </button>
          ) : null}
        </div>
      ) : null}
    </section>
  )
}
