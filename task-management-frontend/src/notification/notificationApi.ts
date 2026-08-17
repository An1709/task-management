import { projectApi } from '../project/projectApi'
import type {
  EmailNotificationPage,
  EmailNotificationListParams,
  Notification,
  NotificationListParams,
  NotificationPage,
} from './notification.types'

function notificationQueryParameters(parameters: Record<string, string | number | boolean | undefined>) {
  const search = new URLSearchParams()
  Object.entries(parameters).forEach(([key, value]) => {
    if (value !== undefined) {
      search.set(key, String(value))
    }
  })
  return search.toString()
}

export const notificationApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getNotifications: builder.query<NotificationPage, NotificationListParams>({
      query: ({ is_read, max_results, start_at }) => ({
        path: `/notifications?${notificationQueryParameters({ is_read, max_results, start_at })}`,
      }),
      providesTags: (result) => [
        { type: 'Notification', id: 'LIST' },
        ...(result?.items.map(({ id }) => ({ type: 'Notification' as const, id })) ?? []),
      ],
    }),
    markNotificationRead: builder.mutation<Notification, string>({
      query: (notificationId) => ({
        method: 'PATCH',
        path: `/notifications/${notificationId}/read`,
      }),
      invalidatesTags: (_result, error, notificationId) => error
        ? []
        : [
            { type: 'Notification', id: notificationId },
            { type: 'Notification', id: 'LIST' },
          ],
    }),
    getEmailNotifications: builder.query<EmailNotificationPage, EmailNotificationListParams>({
      query: ({ max_results, start_at, status }) => ({
        path: `/email-notifications?${notificationQueryParameters({ max_results, start_at, status })}`,
      }),
      providesTags: (result) => [
        { type: 'EmailNotification', id: 'LIST' },
        ...(result?.items.map(({ id }) => ({ type: 'EmailNotification' as const, id })) ?? []),
      ],
    }),
  }),
})

export const {
  useGetEmailNotificationsQuery,
  useGetNotificationsQuery,
  useMarkNotificationReadMutation,
} = notificationApi
