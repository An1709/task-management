import { projectApi } from '../project/projectApi'
import type {
  AddProjectMemberInput,
  ProjectMember,
  ProjectMemberListParams,
  ProjectMemberPage,
  UpdateProjectMemberRoleInput,
} from './member.types'

export const memberApi = projectApi.injectEndpoints({
  endpoints: (builder) => ({
    getProjectMembers: builder.query<ProjectMemberPage, ProjectMemberListParams>({
      query: ({ max_results, projectId, start_at }) => ({
        path: `/projects/${projectId}/members?start_at=${start_at}&max_results=${max_results}`,
      }),
      providesTags: (result, _error, { projectId }) => [
        { type: 'ProjectMember', id: `LIST-${projectId}` },
        ...(result?.items.map(({ user_id }) => ({
          type: 'ProjectMember' as const,
          id: `${projectId}-${user_id}`,
        })) ?? []),
      ],
    }),
    addProjectMember: builder.mutation<
      ProjectMember,
      { input: AddProjectMemberInput; projectId: string }
    >({
      query: ({ input, projectId }) => ({
        body: input,
        method: 'POST',
        path: `/projects/${projectId}/members`,
      }),
      invalidatesTags: (_result, _error, { projectId }) => [
        { type: 'ProjectMember', id: `LIST-${projectId}` },
      ],
    }),
    updateProjectMemberRole: builder.mutation<
      ProjectMember,
      UpdateProjectMemberRoleInput
    >({
      query: ({ projectId, role, userId }) => ({
        body: { role },
        method: 'PATCH',
        path: `/projects/${projectId}/members/${userId}/role`,
      }),
      invalidatesTags: (_result, _error, { projectId, userId }) => [
        { type: 'ProjectMember', id: `LIST-${projectId}` },
        { type: 'ProjectMember', id: `${projectId}-${userId}` },
        { type: 'Task' },
      ],
    }),
    removeProjectMember: builder.mutation<
      null,
      { projectId: string; userId: string }
    >({
      query: ({ projectId, userId }) => ({
        method: 'DELETE',
        path: `/projects/${projectId}/members/${userId}`,
      }),
      invalidatesTags: (_result, _error, { projectId, userId }) => [
        { type: 'ProjectMember', id: `LIST-${projectId}` },
        { type: 'ProjectMember', id: `${projectId}-${userId}` },
        { type: 'Task' },
      ],
    }),
  }),
})

export const {
  useAddProjectMemberMutation,
  useGetProjectMembersQuery,
  useLazyGetProjectMembersQuery,
  useRemoveProjectMemberMutation,
  useUpdateProjectMemberRoleMutation,
} = memberApi
