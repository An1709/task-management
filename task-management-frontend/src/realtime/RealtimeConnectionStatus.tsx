import type { RealtimeConnectionStatus } from './useProjectRealtime'

interface RealtimeConnectionStatusProps {
  errorCode?: string
  onReconnect: () => void
  status: RealtimeConnectionStatus
}

export function RealtimeConnectionStatus({
  errorCode,
  onReconnect,
  status,
}: RealtimeConnectionStatusProps) {
  if (status === 'idle') {
    return null
  }

  if (status === 'checking_permission') {
    return <p className="task-realtime-status" role="status">Preparing realtime connection…</p>
  }

  if (status === 'connecting') {
    return <p className="task-realtime-status" role="status">Connecting to realtime…</p>
  }

  if (status === 'reconnecting') {
    return <p className="task-realtime-status" role="status">Realtime reconnecting…</p>
  }

  if (status === 'connected') {
    return (
      <p className="task-realtime-status" role="status">
        Realtime connection ready.
      </p>
    )
  }

  return (
    <div className="task-realtime-status task-realtime-status-error" role="status">
      <span>Realtime connection is unavailable. Task data remains available with refresh.</span>
      <button className="text-action" onClick={onReconnect} type="button">Reconnect</button>
      {errorCode ? <span className="task-visually-hidden">Error: {errorCode}</span> : null}
    </div>
  )
}
