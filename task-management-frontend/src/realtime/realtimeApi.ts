import { projectApi } from '../project/projectApi'

export interface RealtimePermission {
  can_subscribe: boolean
  project_id: string
}

export interface WebSocketTicket {
  expires_at: string
  ticket: string
}

const realtimeApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    createWebSocketTicket: builder.mutation<WebSocketTicket, void>({
      query: () => ({ method: 'POST', path: '/realtime/ticket' }),
    }),
    getRealtimePermission: builder.query<RealtimePermission, string>({
      query: (projectId) => ({ path: `/projects/${projectId}/realtime/permission` }),
    }),
  }),
})

export const {
  useCreateWebSocketTicketMutation,
  useLazyGetRealtimePermissionQuery,
} = realtimeApi
