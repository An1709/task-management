import { createApi, type BaseQueryFn } from '@reduxjs/toolkit/query/react'
import { apiRequest } from '../api/apiClient'
import { ApiClientError } from '../api/types'
import type {
  Project,
  ProjectInput,
  ProjectListParams,
  ProjectPage,
  TransferProjectOwnershipInput,
} from './project.types'

interface ProjectQueryArgs {
  body?: unknown
  method?: string
  path: string
}

export interface ProjectQueryError {
  status: number
  data: {
    code: string
    details: ApiClientError['details']
    message: string
    request_id?: string
  }
}

const apiClientBaseQuery: BaseQueryFn<
  ProjectQueryArgs,
  unknown,
  ProjectQueryError
> = async ({ body, method, path }, api) => {
  try {
    return {
      data: await apiRequest<unknown>(path, {
        body,
        method,
        signal: api.signal,
      }),
    }
  } catch (error) {
    if (error instanceof ApiClientError) {
      return {
        error: {
          status: error.status,
          data: {
            code: error.code,
            details: error.details,
            message: error.message,
            request_id: error.requestId,
          },
        },
      }
    }

    return {
      error: {
        status: 0,
        data: {
          code: 'REQUEST_FAILED',
          details: {},
          message: 'We could not complete that request. Please try again.',
        },
      },
    }
  }
}

export const projectApi = createApi({
  reducerPath: 'projectApi',
  baseQuery: apiClientBaseQuery,
  tagTypes: [
    'Project',
    'ProjectMember',
    'Task',
    'Comment',
    'Attachment',
    'Notification',
    'EmailNotification',
    'WebhookSubscription',
    'WebhookEvent',
    'WebhookDeliveryLog',
  ],
  endpoints: (builder) => ({
    listProjects: builder.query<ProjectPage, ProjectListParams>({
      query: ({ keyword, max_results, start_at }) => {
        const query = new URLSearchParams({
          start_at: String(start_at),
          max_results: String(max_results),
        })
        if (keyword) {
          query.set('keyword', keyword)
        }
        return { path: `/projects?${query.toString()}` }
      },
      providesTags: (result) => [
        { type: 'Project', id: 'LIST' },
        ...(result?.items.map(({ id }) => ({ type: 'Project' as const, id })) ?? []),
      ],
    }),
    getProject: builder.query<Project, string>({
      query: (projectId) => ({ path: `/projects/${projectId}` }),
      providesTags: (_result, _error, projectId) => [
        { type: 'Project', id: projectId },
      ],
    }),
    createProject: builder.mutation<Project, ProjectInput>({
      query: (body) => ({ body, method: 'POST', path: '/projects' }),
      invalidatesTags: [{ type: 'Project', id: 'LIST' }],
    }),
    updateProject: builder.mutation<
      Project,
      { projectId: string; input: ProjectInput }
    >({
      query: ({ input, projectId }) => ({
        body: input,
        method: 'PUT',
        path: `/projects/${projectId}`,
      }),
      invalidatesTags: (_result, _error, { projectId }) => [
        { type: 'Project', id: projectId },
        { type: 'Project', id: 'LIST' },
      ],
    }),
    transferProjectOwnership: builder.mutation<
      Project,
      { input: TransferProjectOwnershipInput; projectId: string }
    >({
      query: ({ input, projectId }) => ({
        body: input,
        method: 'PATCH',
        path: `/projects/${projectId}/owner`,
      }),
      invalidatesTags: (_result, _error, { projectId }) => [
        { type: 'Project', id: projectId },
        { type: 'Project', id: 'LIST' },
        { type: 'ProjectMember', id: `LIST-${projectId}` },
      ],
    }),
    deleteProject: builder.mutation<null, string>({
      query: (projectId) => ({
        method: 'DELETE',
        path: `/projects/${projectId}`,
      }),
      invalidatesTags: (_result, _error, projectId) => [
        { type: 'Project', id: projectId },
        { type: 'Project', id: 'LIST' },
      ],
    }),
  }),
})

export const {
  useCreateProjectMutation,
  useDeleteProjectMutation,
  useGetProjectQuery,
  useListProjectsQuery,
  useTransferProjectOwnershipMutation,
  useUpdateProjectMutation,
} = projectApi
