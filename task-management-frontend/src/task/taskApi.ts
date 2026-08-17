import { projectApi } from '../project/projectApi'
import type {
  CreateTaskInput,
  Task,
  TaskListParams,
  TaskPage,
  TaskStatus,
	TaskStatusTransitionRequest,
  TaskWatcher,
  UpdateTaskInput,
} from './task.types'

function taskListPath({
  assignee_id,
  keyword,
  max_results,
  priority,
  projectId,
  start_at,
  status,
}: TaskListParams) {
  const query = new URLSearchParams({
    start_at: String(start_at),
    max_results: String(max_results),
  })

  if (keyword) {
    query.set('keyword', keyword)
  }
  if (status) {
    query.set('status', status)
  }
  if (priority) {
    query.set('priority', priority)
  }
  if (assignee_id) {
    query.set('assignee_id', assignee_id)
  }

  return `/projects/${projectId}/tasks?${query.toString()}`
}

export const taskApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getTasks: builder.query<TaskPage, TaskListParams>({
      query: (params) => ({ path: taskListPath(params) }),
      providesTags: (result, _error, { projectId }) => [
        { type: 'Task', id: `LIST-${projectId}` },
        ...(result?.items.map(({ id }) => ({ type: 'Task' as const, id })) ?? []),
      ],
    }),
    getTask: builder.query<Task, string>({
      query: (taskId) => ({ path: `/tasks/${taskId}` }),
      providesTags: (_result, _error, taskId) => [{ type: 'Task', id: taskId }],
    }),
    createTask: builder.mutation<
      Task,
      { input: CreateTaskInput; projectId: string }
    >({
      query: ({ input, projectId }) => ({
        body: input,
        method: 'POST',
        path: `/projects/${projectId}/tasks`,
      }),
      invalidatesTags: (_result, _error, { projectId }) => [
        { type: 'Task', id: `LIST-${projectId}` },
      ],
    }),
    updateTask: builder.mutation<
      Task,
      { input: UpdateTaskInput; projectId: string; taskId: string; version: number }
    >({
      query: ({ input, taskId, version }) => ({
        body: { ...input, expected_version: version },
        method: 'PUT',
        path: `/tasks/${taskId}`,
      }),
      invalidatesTags: (_result, _error, { projectId, taskId }) => [
        { type: 'Task', id: taskId },
        { type: 'Task', id: `LIST-${projectId}` },
      ],
    }),
    updateTaskStatus: builder.mutation<
      Task,
      { projectId: string; status: TaskStatus; taskId: string; version: number }
    >({
      query: ({ status, taskId, version }) => ({
        body: { status, expected_version: version },
        method: 'PATCH',
        path: `/tasks/${taskId}/status`,
      }),
      invalidatesTags: (_result, _error, { projectId, taskId }) => [
        { type: 'Task', id: taskId },
        { type: 'Task', id: `LIST-${projectId}` },
      ],
    }),
    replaceTaskAssignees: builder.mutation<
      Task,
      { assigneeIds: string[]; projectId: string; taskId: string; version: number }
    >({
      query: ({ assigneeIds, taskId, version }) => ({
        body: { assignee_ids: assigneeIds, expected_version: version },
        method: 'PATCH',
        path: `/tasks/${taskId}/assignees`,
      }),
      invalidatesTags: (_result, _error, { projectId, taskId }) => [
        { type: 'Task', id: taskId },
        { type: 'Task', id: `LIST-${projectId}` },
      ],
    }),
    deleteTask: builder.mutation<
      null,
      { projectId: string; taskId: string }
    >({
      query: ({ taskId }) => ({
        method: 'DELETE',
        path: `/tasks/${taskId}`,
      }),
      invalidatesTags: (_result, _error, { projectId, taskId }) => [
        { type: 'Task', id: taskId },
        { type: 'Task', id: `LIST-${projectId}` },
      ],
    }),
		getTaskStatusTransitionRequests: builder.query<TaskStatusTransitionRequest[], string>({
			query: (taskId) => ({ path: `/tasks/${taskId}/status-transition-requests` }),
			providesTags: (result, _error, taskId) => [
				{ type: 'Task', id: `STATUS-TRANSITION-REQUESTS-${taskId}` },
				...(result?.map(({ id }) => ({ type: 'Task' as const, id: `STATUS-TRANSITION-REQUEST-${id}` })) ?? []),
			],
		}),
		createTaskStatusTransitionRequest: builder.mutation<
			TaskStatusTransitionRequest,
			{ expectedVersion: number; projectId: string; requestedStatus: TaskStatus; taskId: string }
		>({
			query: ({ expectedVersion, requestedStatus, taskId }) => ({
				body: { expected_version: expectedVersion, requested_status: requestedStatus },
				method: 'POST',
				path: `/tasks/${taskId}/status-transition-requests`,
			}),
			invalidatesTags: (_result, error, { taskId }) => error
				? []
				: [
					{ type: 'Task', id: `STATUS-TRANSITION-REQUESTS-${taskId}` },
					{ type: 'Notification', id: 'LIST' },
				],
		}),
		approveTaskStatusTransitionRequest: builder.mutation<
			TaskStatusTransitionRequest,
			{ projectId: string; requestId: string; taskId: string }
		>({
			query: ({ requestId }) => ({
				method: 'PATCH',
				path: `/task-status-transition-requests/${requestId}/approve`,
			}),
			invalidatesTags: (_result, error, { projectId, requestId, taskId }) => error
				? []
				: [
					{ type: 'Task', id: taskId },
					{ type: 'Task', id: `LIST-${projectId}` },
					{ type: 'Task', id: `STATUS-TRANSITION-REQUESTS-${taskId}` },
					{ type: 'Task', id: `STATUS-TRANSITION-REQUEST-${requestId}` },
					{ type: 'Notification', id: 'LIST' },
				],
		}),
		rejectTaskStatusTransitionRequest: builder.mutation<
			TaskStatusTransitionRequest,
			{ projectId: string; reason: string; requestId: string; taskId: string }
		>({
			query: ({ reason, requestId }) => ({
				body: { rejection_reason: reason },
				method: 'PATCH',
				path: `/task-status-transition-requests/${requestId}/reject`,
			}),
			invalidatesTags: (_result, error, { projectId, requestId, taskId }) => error
				? []
				: [
					{ type: 'Task', id: taskId },
					{ type: 'Task', id: `LIST-${projectId}` },
					{ type: 'Task', id: `STATUS-TRANSITION-REQUESTS-${taskId}` },
					{ type: 'Task', id: `STATUS-TRANSITION-REQUEST-${requestId}` },
					{ type: 'Notification', id: 'LIST' },
				],
		}),
    watchTask: builder.mutation<TaskWatcher, string>({
      query: (taskId) => ({
        method: 'POST',
        path: `/tasks/${taskId}/watchers`,
      }),
      async onQueryStarted(taskId, { dispatch, queryFulfilled }) {
        const patchResult = dispatch(
          taskApi.util.updateQueryData('getTask', taskId, (draft) => {
            draft.is_watching = true
          }),
        )
        try {
          await queryFulfilled
        } catch (error) {
          const code = typeof error === 'object'
            && error !== null
            && 'error' in error
            && typeof error.error === 'object'
            && error.error !== null
            && 'data' in error.error
            && typeof error.error.data === 'object'
            && error.error.data !== null
            && 'code' in error.error.data
            && typeof error.error.data.code === 'string'
            ? error.error.data.code
            : null
          if (code !== 'CONFLICT') {
            patchResult.undo()
          }
        }
      },
    }),
    unwatchTask: builder.mutation<null, string>({
      query: (taskId) => ({
        method: 'DELETE',
        path: `/tasks/${taskId}/watchers/me`,
      }),
      async onQueryStarted(taskId, { dispatch, queryFulfilled }) {
        const patchResult = dispatch(
          taskApi.util.updateQueryData('getTask', taskId, (draft) => {
            draft.is_watching = false
          }),
        )
        try {
          await queryFulfilled
        } catch (error) {
          const code = typeof error === 'object'
            && error !== null
            && 'error' in error
            && typeof error.error === 'object'
            && error.error !== null
            && 'data' in error.error
            && typeof error.error.data === 'object'
            && error.error.data !== null
            && 'code' in error.error.data
            && typeof error.error.data.code === 'string'
            ? error.error.data.code
            : null
          if (code !== 'NOT_FOUND') {
            patchResult.undo()
          }
        }
      },
    }),
  }),
})

export const {
  useApproveTaskStatusTransitionRequestMutation,
  useCreateTaskStatusTransitionRequestMutation,
  useCreateTaskMutation,
  useDeleteTaskMutation,
  useGetTaskQuery,
  useGetTaskStatusTransitionRequestsQuery,
  useGetTasksQuery,
  useRejectTaskStatusTransitionRequestMutation,
  useReplaceTaskAssigneesMutation,
  useUpdateTaskMutation,
  useUpdateTaskStatusMutation,
  useUnwatchTaskMutation,
  useWatchTaskMutation,
} = taskApi
