import { useCallback, useEffect, useRef, useState } from 'react'
import { useDispatch } from 'react-redux'
import { buildApiUrl } from '../api/apiClient'
import { projectApi } from '../project/projectApi'
import {
  useCreateWebSocketTicketMutation,
  useLazyGetRealtimePermissionQuery,
} from './realtimeApi'

export type RealtimeConnectionStatus =
  | 'checking_permission'
  | 'connecting'
  | 'connected'
  | 'error'
  | 'idle'
  | 'reconnecting'

const MAX_RECONNECT_ATTEMPTS = 5
const RECONNECT_BASE_DELAY_MS = 500
const RECONNECT_MAX_DELAY_MS = 8_000

interface RealtimeConnectionState {
  errorCode?: string
  status: RealtimeConnectionStatus
}

interface WebSocketResponse {
  code?: string
  data?: {
    project_id?: string
  }
  success?: boolean
}

interface RealtimeEventEnvelope {
  event_id: string
  event_type: 'comment.created' | 'notification.created' | 'task.status_changed'
  payload: Record<string, unknown>
  project_id: string | null
  recipient_id: string | null
}

const MAX_SEEN_EVENT_IDS = 256

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function realtimeEvent(value: unknown): RealtimeEventEnvelope | null {
  if (!isRecord(value)
    || typeof value.event_id !== 'string'
    || !isRecord(value.payload)
    || (value.project_id !== null && typeof value.project_id !== 'string')
    || (value.recipient_id !== null && typeof value.recipient_id !== 'string')) {
    return null
  }

  if (value.event_type !== 'task.status_changed'
    && value.event_type !== 'comment.created'
    && value.event_type !== 'notification.created') {
    return null
  }

  return value as unknown as RealtimeEventEnvelope
}

function taskStatusEventIsValid(event: RealtimeEventEnvelope, projectId: string) {
  const { payload } = event
  return event.project_id === projectId
    && payload.project_id === projectId
    && typeof payload.id === 'string'
    && (payload.status === 'TODO' || payload.status === 'IN_PROGRESS' || payload.status === 'DONE')
    && typeof payload.updated_at === 'string'
    && typeof payload.version === 'number'
}

function commentEventIsValid(event: RealtimeEventEnvelope, projectId: string) {
  const { payload } = event
  return event.project_id === projectId
    && typeof payload.id === 'string'
    && typeof payload.task_id === 'string'
    && typeof payload.author_id === 'string'
    && typeof payload.content === 'string'
    && typeof payload.created_at === 'string'
}

function notificationEventIsValid(event: RealtimeEventEnvelope, currentUserId: string) {
  const { payload } = event
  return event.recipient_id === currentUserId
    && payload.recipient_id === currentUserId
    && typeof payload.id === 'string'
    && typeof payload.type === 'string'
    && typeof payload.title === 'string'
    && typeof payload.message === 'string'
    && typeof payload.is_read === 'boolean'
    && typeof payload.created_at === 'string'
}

function canonicalWebSocketUrl() {
  const configuredUrl = import.meta.env.VITE_WEBSOCKET_URL?.trim()
  if (configuredUrl) {
    return configuredUrl
  }

  const url = new URL(buildApiUrl('/ws/taskflow'), window.location.origin)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return url.toString()
}

function responseErrorCode(error: unknown) {
  if (typeof error === 'object' && error !== null && 'data' in error) {
    const response = error as { data?: { code?: unknown } }
    if (typeof response.data?.code === 'string') {
      return response.data.code
    }
  }
  return 'REALTIME_CONNECTION_FAILED'
}

function responseStatus(error: unknown) {
  if (typeof error === 'object' && error !== null && 'status' in error) {
    const response = error as { status?: unknown }
    return typeof response.status === 'number' ? response.status : undefined
  }
  return undefined
}

function isDefinitiveFailure(errorCode: string, status?: number) {
  return status === 401 || status === 403 || status === 404
    || errorCode === 'UNAUTHORIZED'
    || errorCode === 'PROJECT_NOT_FOUND'
}

export function useProjectRealtime(projectId: string, currentUserId: string) {
  const dispatch = useDispatch()
  const socketRef = useRef<WebSocket | null>(null)
  const reconnectAttemptRef = useRef(0)
  const hasConnectedRef = useRef(false)
  const seenEventIdsRef = useRef(new Set<string>())
  const seenEventIdOrderRef = useRef<string[]>([])
  const [attempt, setAttempt] = useState(0)
  const [connection, setConnection] = useState<RealtimeConnectionState>({ status: 'idle' })
  const [getRealtimePermission] = useLazyGetRealtimePermissionQuery()
  const [createWebSocketTicket] = useCreateWebSocketTicketMutation()

  const reconnect = useCallback(() => {
    reconnectAttemptRef.current = 0
    setAttempt((currentAttempt) => currentAttempt + 1)
  }, [])

  const markEventSeen = useCallback((eventId: string) => {
    if (seenEventIdsRef.current.has(eventId)) {
      return false
    }

    seenEventIdsRef.current.add(eventId)
    seenEventIdOrderRef.current.push(eventId)
    if (seenEventIdOrderRef.current.length > MAX_SEEN_EVENT_IDS) {
      const oldestEventId = seenEventIdOrderRef.current.shift()
      if (oldestEventId) {
        seenEventIdsRef.current.delete(oldestEventId)
      }
    }
    return true
  }, [])

  const resynchronizeAfterReconnect = useCallback(() => {
    dispatch(projectApi.util.invalidateTags([
      { type: 'Task', id: `LIST-${projectId}` },
      { type: 'Comment' },
      { type: 'Notification', id: 'LIST' },
    ]))
  }, [dispatch, projectId])

  const handleRealtimeEvent = useCallback((event: RealtimeEventEnvelope) => {
    if (event.event_type === 'task.status_changed' && taskStatusEventIsValid(event, projectId)) {
      if (!markEventSeen(event.event_id)) {
        return
      }
      dispatch(projectApi.util.invalidateTags([
        { type: 'Task', id: event.payload.id as string },
        { type: 'Task', id: `LIST-${projectId}` },
      ]))
      return
    }

    if (event.event_type === 'comment.created' && commentEventIsValid(event, projectId)) {
      if (!markEventSeen(event.event_id)) {
        return
      }
      dispatch(projectApi.util.invalidateTags([
        { type: 'Comment', id: event.payload.id as string },
        { type: 'Comment', id: `LIST-${event.payload.task_id as string}` },
      ]))
      return
    }

    if (event.event_type === 'notification.created'
      && notificationEventIsValid(event, currentUserId)) {
      if (!markEventSeen(event.event_id)) {
        return
      }
      dispatch(projectApi.util.invalidateTags([
        { type: 'Notification', id: event.payload.id as string },
        { type: 'Notification', id: 'LIST' },
      ]))
    }
  }, [currentUserId, dispatch, markEventSeen, projectId])

  useEffect(() => {
    let cancelled = false
    let receivedProtocolError = false
    let socket: WebSocket | null = null
    let reconnectTimer: number | undefined

    const scheduleReconnect = (errorCode: string, status?: number) => {
      if (cancelled || isDefinitiveFailure(errorCode, status)) {
        setConnection({ errorCode, status: 'error' })
        return
      }

      const reconnectAttempt = reconnectAttemptRef.current
      if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) {
        setConnection({ errorCode, status: 'error' })
        return
      }

      reconnectAttemptRef.current = reconnectAttempt + 1
      const delay = Math.min(
        RECONNECT_BASE_DELAY_MS * (2 ** reconnectAttempt),
        RECONNECT_MAX_DELAY_MS,
      )
      setConnection({ errorCode, status: 'reconnecting' })
      reconnectTimer = window.setTimeout(() => {
        if (!cancelled) {
          setAttempt((currentAttempt) => currentAttempt + 1)
        }
      }, delay)
    }

    async function connect() {
      setConnection({ status: 'checking_permission' })

      try {
        const permission = await getRealtimePermission(projectId, true).unwrap()
        if (!permission.can_subscribe) {
          if (!cancelled) {
            setConnection({ errorCode: 'PROJECT_NOT_FOUND', status: 'error' })
          }
          return
        }

        const { ticket } = await createWebSocketTicket().unwrap()
        if (cancelled) {
          return
        }

        setConnection({ status: 'connecting' })
        socket = new WebSocket(canonicalWebSocketUrl(), ticket)
        socketRef.current = socket

        socket.onopen = () => {
          socket?.send(JSON.stringify({ project_id: projectId }))
        }

        socket.onmessage = (event) => {
          if (typeof event.data !== 'string') {
            return
          }

          let message: unknown
          try {
            message = JSON.parse(event.data) as unknown
          } catch {
            return
          }

          const realtimeMessage = realtimeEvent(message)
          if (realtimeMessage) {
            handleRealtimeEvent(realtimeMessage)
            return
          }

          if (!isRecord(message)) {
            return
          }
          const response = message as WebSocketResponse

          if (response.success === true && response.data?.project_id === projectId) {
            if (hasConnectedRef.current) {
              resynchronizeAfterReconnect()
            }
            hasConnectedRef.current = true
            reconnectAttemptRef.current = 0
            setConnection({ status: 'connected' })
            return
          }

          if (response.success === false || response.code) {
            const errorCode = response.code ?? 'REALTIME_SUBSCRIPTION_FAILED'
            receivedProtocolError = isDefinitiveFailure(errorCode)
            if (receivedProtocolError) {
              setConnection({ errorCode, status: 'error' })
            }
            socket?.close()
          }
        }

        socket.onerror = () => undefined

        socket.onclose = () => {
          if (!cancelled && !receivedProtocolError) {
            scheduleReconnect('REALTIME_CONNECTION_CLOSED')
          }
        }
      } catch (error) {
        if (!cancelled) {
          const errorCode = responseErrorCode(error)
          scheduleReconnect(errorCode, responseStatus(error))
        }
      }
    }

    void connect()

    return () => {
      cancelled = true
      if (socketRef.current === socket) {
        socketRef.current = null
      }
      if (reconnectTimer !== undefined) {
        window.clearTimeout(reconnectTimer)
      }
      socket?.close()
    }
  }, [
    attempt,
    createWebSocketTicket,
    getRealtimePermission,
    handleRealtimeEvent,
    projectId,
    resynchronizeAfterReconnect,
  ])

  return { ...connection, reconnect }
}
