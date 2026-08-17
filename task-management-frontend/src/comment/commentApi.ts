import { projectApi } from '../project/projectApi'
import type {
  Comment,
  CommentListParams,
  CommentPage,
  CreateCommentInput,
  UpdateCommentInput,
} from './comment.types'

export const commentApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getComments: builder.query<CommentPage, CommentListParams>({
      query: ({ max_results, start_at, taskId }) => ({
        path: `/tasks/${taskId}/comments?start_at=${start_at}&max_results=${max_results}`,
      }),
      providesTags: (result, _error, { taskId }) => [
        { type: 'Comment', id: `LIST-${taskId}` },
        ...(result?.items.flatMap((comment) => [comment, ...(comment.replies ?? [])])
          .map(({ id }) => ({ type: 'Comment' as const, id })) ?? []),
      ],
    }),
    createComment: builder.mutation<Comment, CreateCommentInput>({
      query: ({ content, mentioned_user_ids, parent_comment_id, taskId }) => ({
        body: {
          content,
          mentioned_user_ids,
          ...(parent_comment_id ? { parent_comment_id } : {}),
        },
        method: 'POST',
        path: `/tasks/${taskId}/comments`,
      }),
      invalidatesTags: (_result, _error, { taskId }) => [
        { type: 'Comment', id: `LIST-${taskId}` },
        { type: 'Notification', id: 'LIST' },
      ],
    }),
    updateComment: builder.mutation<Comment, UpdateCommentInput>({
      query: ({ commentId, content, mentioned_user_ids }) => ({
        body: { content, mentioned_user_ids },
        method: 'PUT',
        path: `/comments/${commentId}`,
      }),
      invalidatesTags: (_result, _error, { commentId, taskId }) => [
        { type: 'Comment', id: commentId },
        { type: 'Comment', id: `LIST-${taskId}` },
        { type: 'Notification', id: 'LIST' },
      ],
    }),
    deleteComment: builder.mutation<null, { commentId: string; taskId: string }>({
      query: ({ commentId }) => ({
        method: 'DELETE',
        path: `/comments/${commentId}`,
      }),
      invalidatesTags: (_result, _error, { commentId, taskId }) => [
        { type: 'Comment', id: commentId },
        { type: 'Comment', id: `LIST-${taskId}` },
      ],
    }),
  }),
})

export const {
  useCreateCommentMutation,
  useDeleteCommentMutation,
  useGetCommentsQuery,
  useUpdateCommentMutation,
} = commentApi
