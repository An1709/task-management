import { projectApi } from '../project/projectApi'
import type { Attachment, AttachmentDownload, UploadAttachmentInput } from './attachment.types'

export const attachmentApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getTaskAttachments: builder.query<Attachment[], string>({
      query: (taskId) => ({ path: `/tasks/${taskId}/attachments` }),
      providesTags: (result, _error, taskId) => [
        { type: 'Attachment', id: `LIST-${taskId}` },
        ...(result?.map(({ id }) => ({ type: 'Attachment' as const, id })) ?? []),
      ],
    }),
    uploadAttachment: builder.mutation<Attachment, UploadAttachmentInput>({
      query: ({ file, taskId }) => {
        const body = new FormData()
        body.append('file', file)
        return {
          body,
          method: 'POST',
          path: `/tasks/${taskId}/attachments`,
        }
      },
      invalidatesTags: (_result, error, { taskId }) => error
        ? []
        : [{ type: 'Attachment', id: `LIST-${taskId}` }],
    }),
    getAttachmentDownload: builder.mutation<AttachmentDownload, string>({
      query: (attachmentId) => ({ path: `/attachments/${attachmentId}/download` }),
    }),
    deleteAttachment: builder.mutation<null, { attachmentId: string; taskId: string }>({
      query: ({ attachmentId }) => ({
        method: 'DELETE',
        path: `/attachments/${attachmentId}`,
      }),
      invalidatesTags: (_result, error, { attachmentId, taskId }) => error
        ? []
        : [
            { type: 'Attachment', id: attachmentId },
            { type: 'Attachment', id: `LIST-${taskId}` },
          ],
    }),
  }),
})

export const {
  useDeleteAttachmentMutation,
  useGetAttachmentDownloadMutation,
  useGetTaskAttachmentsQuery,
  useUploadAttachmentMutation,
} = attachmentApi
