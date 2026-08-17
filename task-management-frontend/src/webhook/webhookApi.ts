import { projectApi } from '../project/projectApi'
import type {
  CreateWebhookSubscriptionInput,
  UpdateWebhookSubscriptionInput,
  WebhookDeliveryLog,
  WebhookEventListParams,
  WebhookEventPage,
  WebhookSubscription,
} from './webhook.types'

function webhookEventListPath({
  event_type,
  max_results,
  projectId,
  start_at,
  status,
}: WebhookEventListParams) {
  const query = new URLSearchParams({
    start_at: String(start_at),
    max_results: String(max_results),
  })

  if (event_type) {
    query.set('event_type', event_type)
  }
  if (status) {
    query.set('status', status)
  }

  return `/projects/${projectId}/webhook-events?${query.toString()}`
}

export const webhookApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getWebhookSubscriptions: builder.query<WebhookSubscription[], string>({
      query: (projectId) => ({ path: `/projects/${projectId}/webhook-subscriptions` }),
      providesTags: (result, _error, projectId) => [
        { type: 'WebhookSubscription', id: `LIST-${projectId}` },
        ...(result?.map(({ id }) => ({ type: 'WebhookSubscription' as const, id })) ?? []),
      ],
    }),
    createWebhookSubscription: builder.mutation<
      WebhookSubscription,
      { input: CreateWebhookSubscriptionInput; projectId: string }
    >({
      query: ({ input, projectId }) => ({
        body: { ...input, provider: 'SLACK' },
        method: 'POST',
        path: `/projects/${projectId}/webhook-subscriptions`,
      }),
      async onQueryStarted({ projectId }, { dispatch, queryFulfilled }) {
        try {
          const { data } = await queryFulfilled
          dispatch(webhookApi.util.updateQueryData('getWebhookSubscriptions', projectId, (draft) => {
            const existingIndex = draft.findIndex(({ id }) => id === data.id)
            if (existingIndex === -1) {
              draft.push(data)
            } else {
              draft[existingIndex] = data
            }
          }))
        } catch {
          // The mutation error is handled by the calling UI.
        }
      },
      invalidatesTags: (_result, error, { projectId }) => error
        ? []
        : [{ type: 'WebhookSubscription', id: `LIST-${projectId}` }],
    }),
    updateWebhookSubscription: builder.mutation<
      WebhookSubscription,
      { input: UpdateWebhookSubscriptionInput; projectId: string; subscriptionId: string }
    >({
      query: ({ input, subscriptionId }) => ({
        body: input,
        method: 'PUT',
        path: `/webhook-subscriptions/${subscriptionId}`,
      }),
      async onQueryStarted({ projectId }, { dispatch, queryFulfilled }) {
        try {
          const { data } = await queryFulfilled
          dispatch(webhookApi.util.updateQueryData('getWebhookSubscriptions', projectId, (draft) => {
            const existingIndex = draft.findIndex(({ id }) => id === data.id)
            if (existingIndex !== -1) {
              draft[existingIndex] = data
            }
          }))
        } catch {
          // The mutation error is handled by the calling UI.
        }
      },
      invalidatesTags: (_result, error, { projectId, subscriptionId }) => error
        ? []
        : [
            { type: 'WebhookSubscription', id: subscriptionId },
            { type: 'WebhookSubscription', id: `LIST-${projectId}` },
          ],
    }),
    deleteWebhookSubscription: builder.mutation<null, { projectId: string; subscriptionId: string }>({
      query: ({ subscriptionId }) => ({
        method: 'DELETE',
        path: `/webhook-subscriptions/${subscriptionId}`,
      }),
      async onQueryStarted({ projectId, subscriptionId }, { dispatch, queryFulfilled }) {
        try {
          await queryFulfilled
          dispatch(webhookApi.util.updateQueryData('getWebhookSubscriptions', projectId, (draft) => {
            const existingIndex = draft.findIndex(({ id }) => id === subscriptionId)
            if (existingIndex !== -1) {
              draft.splice(existingIndex, 1)
            }
          }))
        } catch {
          // The mutation error is handled by the calling UI.
        }
      },
      invalidatesTags: (_result, error, { projectId, subscriptionId }) => error
        ? []
        : [
            { type: 'WebhookSubscription', id: subscriptionId },
            { type: 'WebhookSubscription', id: `LIST-${projectId}` },
          ],
    }),
    getWebhookEvents: builder.query<WebhookEventPage, WebhookEventListParams>({
      query: (params) => ({ path: webhookEventListPath(params) }),
      providesTags: (result, _error, { projectId }) => [
        { type: 'WebhookEvent', id: `LIST-${projectId}` },
        ...(result?.items.map(({ id }) => ({ type: 'WebhookEvent' as const, id })) ?? []),
      ],
    }),
    getWebhookDeliveryLogs: builder.query<WebhookDeliveryLog[], string>({
      query: (eventId) => ({ path: `/webhook-events/${eventId}/delivery-logs` }),
      providesTags: (result, _error, eventId) => [
        { type: 'WebhookDeliveryLog', id: `LIST-${eventId}` },
        ...(result?.map(({ id }) => ({ type: 'WebhookDeliveryLog' as const, id })) ?? []),
      ],
    }),
    retryWebhookDelivery: builder.mutation<
      WebhookDeliveryLog,
      { deliveryLogId: string; eventId: string; projectId: string }
    >({
      query: ({ deliveryLogId }) => ({
        method: 'POST',
        path: `/webhook-delivery-logs/${deliveryLogId}/retry`,
      }),
      async onQueryStarted({ eventId }, { dispatch, queryFulfilled }) {
        try {
          const { data } = await queryFulfilled
          dispatch(webhookApi.util.updateQueryData('getWebhookDeliveryLogs', eventId, (draft) => {
            const existingIndex = draft.findIndex(({ id }) => id === data.id)
            if (existingIndex !== -1) {
              draft[existingIndex] = data
            }
          }))
        } catch {
          // The mutation error is handled by the calling UI.
        }
      },
      invalidatesTags: (_result, error, { deliveryLogId, eventId, projectId }) => error
        ? []
        : [
            { type: 'WebhookDeliveryLog', id: deliveryLogId },
            { type: 'WebhookDeliveryLog', id: `LIST-${eventId}` },
            { type: 'WebhookEvent', id: eventId },
            { type: 'WebhookEvent', id: `LIST-${projectId}` },
          ],
    }),
  }),
})

export const {
  useCreateWebhookSubscriptionMutation,
  useDeleteWebhookSubscriptionMutation,
  useGetWebhookDeliveryLogsQuery,
  useGetWebhookEventsQuery,
  useGetWebhookSubscriptionsQuery,
  useRetryWebhookDeliveryMutation,
  useUpdateWebhookSubscriptionMutation,
} = webhookApi
