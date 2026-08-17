import { useState, type FormEvent } from 'react'
import { useGetProjectQuery, useTransferProjectOwnershipMutation } from '../project/projectApi'
import { projectErrorMessage, projectRouteFeedback } from '../project/projectErrors'
import { ProjectFeedback } from '../project/ProjectFeedback'
import {
  useAddProjectMemberMutation,
  useGetProjectMembersQuery,
  useRemoveProjectMemberMutation,
  useUpdateProjectMemberRoleMutation,
} from './memberApi'
import {
  isMemberQueryError,
  memberErrorMessage,
  memberFieldErrorsFrom,
  type MemberFieldErrors,
} from './memberErrors'
import type {
  ManageableProjectRole,
  ProjectMember,
} from './member.types'

const PAGE_SIZE = 10

interface MemberManagementPageProps {
  currentUserId: string
  onNavigate: (path: string) => void
  projectId: string
}

interface MemberRowProps {
  canManage: boolean
  currentUserId: string
  member: ProjectMember
  onRemoved: () => void
  onSuccess: (message: string) => void
  projectId: string
}

function formatJoinedAt(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(new Date(value))
}

function shortId(value: string) {
  return value.slice(0, 8)
}

function MemberListSkeleton() {
  return (
    <div className="member-list member-list-skeleton" aria-busy="true" aria-label="Loading project members">
      {[0, 1, 2].map((item) => (
        <div className="member-row" key={item}>
          <span className="member-avatar member-skeleton-block" />
          <div className="member-identity">
            <span className="member-skeleton-line member-skeleton-line-strong" />
            <span className="member-skeleton-line" />
          </div>
          <span className="member-skeleton-line member-skeleton-role" />
        </div>
      ))}
    </div>
  )
}

function AddMemberForm({
  onSuccess,
  projectId,
}: {
  onSuccess: (message: string) => void
  projectId: string
}) {
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<ManageableProjectRole>('EDITOR')
  const [fieldErrors, setFieldErrors] = useState<MemberFieldErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [addMember, { isLoading }] = useAddProjectMemberMutation()

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (isLoading) {
      return
    }

    setFieldErrors({})
    setFormError(null)
    try {
      await addMember({
        input: { email: email.trim(), role },
        projectId,
      }).unwrap()
      setEmail('')
      setRole('EDITOR')
      onSuccess('Project member added.')
    } catch (error) {
      const nextFieldErrors = memberFieldErrorsFrom(error)
      setFieldErrors(nextFieldErrors)
      if (Object.keys(nextFieldErrors).length === 0) {
        setFormError(memberErrorMessage(error))
      }
    }
  }

  return (
    <section className="member-add-panel" aria-labelledby="add-member-title">
      <div className="member-panel-heading">
        <p className="page-context">Owner controls</p>
        <h2 id="add-member-title">Add a member</h2>
        <p>Invite an existing Task Management user by email.</p>
      </div>

      <form className="member-add-form" onSubmit={handleSubmit}>
        {formError ? <div className="member-alert member-alert-error" role="alert">{formError}</div> : null}

        <div className="form-field">
          <label htmlFor="member-email">Account email</label>
          <input
            aria-describedby={fieldErrors.email ? 'member-email-error' : 'member-email-help'}
            aria-invalid={Boolean(fieldErrors.email)}
            autoComplete="email"
            id="member-email"
            onChange={(event) => {
              setEmail(event.target.value)
              setFieldErrors((current) => ({ ...current, email: undefined }))
              setFormError(null)
            }}
            placeholder="member@example.com"
            required
            type="email"
            value={email}
          />
          <p className="field-help" id="member-email-help">The user must already have an account.</p>
          {fieldErrors.email ? <p className="field-error" id="member-email-error">{fieldErrors.email}</p> : null}
        </div>

        <div className="form-field">
          <label htmlFor="member-role">Project role</label>
          <select
            aria-describedby={fieldErrors.role ? 'member-role-error' : 'member-role-help'}
            aria-invalid={Boolean(fieldErrors.role)}
            id="member-role"
            onChange={(event) => {
              setRole(event.target.value as ManageableProjectRole)
              setFieldErrors((current) => ({ ...current, role: undefined }))
              setFormError(null)
            }}
            value={role}
          >
            <option value="EDITOR">Editor</option>
            <option value="VIEWER">Viewer</option>
          </select>
          <p className="field-help" id="member-role-help">
            Ownership is changed separately through a protected transfer.
          </p>
          {fieldErrors.role ? <p className="field-error" id="member-role-error">{fieldErrors.role}</p> : null}
        </div>

        <button className="primary-action member-submit-action" disabled={isLoading} type="submit">
          {isLoading ? 'Adding member…' : 'Add member'}
        </button>
      </form>
    </section>
  )
}

function OwnershipTransferPanel({
  currentUserId,
  members,
  onSuccess,
  projectId,
}: {
  currentUserId: string
  members: ProjectMember[]
  onSuccess: (message: string) => void
  projectId: string
}) {
  const eligibleMembers = members.filter((member) => member.is_active && member.user_id !== currentUserId)
  const [newOwnerId, setNewOwnerId] = useState('')
  const [confirming, setConfirming] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const [transferOwnership, { isLoading }] = useTransferProjectOwnershipMutation()
  const duplicateNames = new Set(eligibleMembers
    .filter((member, index, allMembers) => {
      const name = member.full_name.trim().toLocaleLowerCase()
      return name && allMembers.findIndex((candidate) => candidate.full_name.trim().toLocaleLowerCase() === name) !== index
    })
    .map((member) => member.full_name.trim().toLocaleLowerCase()))
  const selectedMember = eligibleMembers.find((member) => member.user_id === newOwnerId)
  const selectedName = selectedMember?.full_name.trim()
    || selectedMember?.email?.trim()
    || (selectedMember ? `User ${shortId(selectedMember.user_id)}…` : '')
  const selectedIdentity = selectedMember
    && duplicateNames.has(selectedMember.full_name.trim().toLocaleLowerCase())
    ? `${selectedName} (ID ${shortId(selectedMember.user_id)})`
    : selectedName

  const handleTransfer = async () => {
    if (!selectedMember || isLoading) {
      return
    }

    setActionError(null)
    try {
      await transferOwnership({
        input: { new_owner_id: selectedMember.user_id },
        projectId,
      }).unwrap()
      setConfirming(false)
      setNewOwnerId('')
      onSuccess(`Project ownership transferred to ${selectedIdentity}.`)
    } catch (error) {
      setActionError(projectErrorMessage(error))
    }
  }

  return (
    <section className="member-add-panel ownership-transfer-panel" aria-labelledby="transfer-owner-title">
      <div className="member-panel-heading">
        <p className="page-context">Owner controls</p>
        <h2 id="transfer-owner-title">Transfer ownership</h2>
        <p>Choose an eligible active member from the current member page.</p>
      </div>

      <div className="member-add-form">
        {actionError ? <div className="member-alert member-alert-error" role="alert">{actionError}</div> : null}
        <div className="form-field">
          <label htmlFor="new-project-owner">New owner</label>
          <select
            disabled={isLoading || eligibleMembers.length === 0}
            id="new-project-owner"
            onChange={(event) => {
              setNewOwnerId(event.target.value)
              setConfirming(false)
              setActionError(null)
            }}
            value={newOwnerId}
          >
            <option value="">Select a project member</option>
            {eligibleMembers.map((member) => {
              const name = member.full_name.trim() || member.email?.trim() || `User ${shortId(member.user_id)}…`
              const role = member.role === 'EDITOR' ? 'Editor' : 'Viewer'
              const needsId = duplicateNames.has(member.full_name.trim().toLocaleLowerCase())
              const secondary = `${member.email?.trim() || role}${needsId ? ` · ID ${shortId(member.user_id)}` : ''}`
              return (
                <option key={member.user_id} title={name.startsWith('User ') ? member.user_id : undefined} value={member.user_id}>
                  {name} — {secondary}
                </option>
              )
            })}
          </select>
          {eligibleMembers.length === 0 ? (
            <p className="field-help">No eligible transfer target is shown on this page.</p>
          ) : (
            <p className="field-help">You will remain a Project Editor after the transfer.</p>
          )}
        </div>

        {!confirming ? (
          <button
            className="secondary-action member-submit-action"
            disabled={!selectedMember || isLoading}
            onClick={() => setConfirming(true)}
            type="button"
          >
            Review transfer
          </button>
        ) : (
          <div aria-labelledby="confirm-transfer-title" className="ownership-transfer-confirmation" role="alertdialog">
            <p id="confirm-transfer-title">
              Transfer this project to <strong>{selectedIdentity}</strong>?
            </p>
            <div>
              <button className="secondary-action" disabled={isLoading} onClick={() => setConfirming(false)} type="button">
                Cancel
              </button>
              <button className="danger-action" disabled={isLoading} onClick={() => void handleTransfer()} type="button">
                {isLoading ? 'Transferring…' : 'Transfer ownership'}
              </button>
            </div>
          </div>
        )}
      </div>
    </section>
  )
}

function MemberRow({
  canManage,
  currentUserId,
  member,
  onRemoved,
  onSuccess,
  projectId,
}: MemberRowProps) {
  const initialRole: ManageableProjectRole = member.role === 'VIEWER' ? 'VIEWER' : 'EDITOR'
  const [role, setRole] = useState<ManageableProjectRole>(initialRole)
  const [confirmingRemoval, setConfirmingRemoval] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const [updateRole, { isLoading: isUpdating }] = useUpdateProjectMemberRoleMutation()
  const [removeMember, { isLoading: isRemoving }] = useRemoveProjectMemberMutation()
  const isCurrentUser = member.user_id === currentUserId
  const isOwner = member.role === 'OWNER'
  const isBusy = isUpdating || isRemoving

  const handleRoleUpdate = async () => {
    setActionError(null)
    try {
      await updateRole({
        projectId,
        role,
        userId: member.user_id,
      }).unwrap()
      onSuccess('Member role updated.')
    } catch (error) {
      setActionError(memberErrorMessage(error))
    }
  }

  const handleRemove = async () => {
    setActionError(null)
    try {
      await removeMember({ projectId, userId: member.user_id }).unwrap()
      onRemoved()
      onSuccess('Project member removed.')
    } catch (error) {
      setActionError(memberErrorMessage(error))
      setConfirmingRemoval(false)
    }
  }

  const displayName = member.full_name?.trim()
    || member.email?.trim()
    || `User ${shortId(member.user_id)}…`
  const isIdentityFallback = !member.full_name?.trim() && !member.email?.trim()

  return (
    <article className="member-row">
      <span className={`member-avatar member-avatar-${member.role.toLowerCase()}`} aria-hidden="true">
        {member.role.slice(0, 1)}
      </span>
      <div className="member-identity">
        <div className="member-name-row">
          <strong title={isIdentityFallback ? member.user_id : undefined}>{displayName}</strong>
          {isCurrentUser ? <span className="member-you-label">Current account</span> : null}
        </div>
        {member.email ? <span className="member-user-id">{member.email}</span> : null}
        <span className="member-joined">Joined {formatJoinedAt(member.created_at)}</span>
      </div>
      <div className="member-role-cell">
        <span className={`member-role-badge member-role-${member.role.toLowerCase()}`}>
          {member.role === 'OWNER' ? 'Owner' : member.role === 'EDITOR' ? 'Editor' : 'Viewer'}
        </span>
      </div>

      {canManage && !isOwner ? (
        <div className="member-row-controls">
          <label className="sr-only" htmlFor={`role-${member.user_id}`}>Role for user {member.user_id}</label>
          <select
            disabled={isBusy}
            id={`role-${member.user_id}`}
            onChange={(event) => {
              setRole(event.target.value as ManageableProjectRole)
              setActionError(null)
            }}
            value={role}
          >
            <option value="EDITOR">Editor</option>
            <option value="VIEWER">Viewer</option>
          </select>
          <button
            className="secondary-action member-save-role"
            disabled={isBusy || role === member.role}
            onClick={() => void handleRoleUpdate()}
            type="button"
          >
            {isUpdating ? 'Saving…' : 'Save role'}
          </button>
          {!confirmingRemoval ? (
            <button
              className="member-remove-trigger"
              disabled={isBusy}
              onClick={() => {
                setConfirmingRemoval(true)
                setActionError(null)
              }}
              type="button"
            >
              Remove
            </button>
          ) : null}
        </div>
      ) : null}

      {canManage && isOwner ? (
        <p className="member-owner-note">Transfer ownership before changing this member.</p>
      ) : null}

      {confirmingRemoval ? (
        <div className="member-remove-confirmation">
          <p>Remove this member from the project?</p>
          <div>
            <button
              className="secondary-action"
              disabled={isRemoving}
              onClick={() => setConfirmingRemoval(false)}
              type="button"
            >
              Cancel
            </button>
            <button
              className="danger-action"
              disabled={isRemoving}
              onClick={() => void handleRemove()}
              type="button"
            >
              {isRemoving ? 'Removing…' : 'Remove member'}
            </button>
          </div>
        </div>
      ) : null}

      {actionError ? <p className="member-row-error" role="alert">{actionError}</p> : null}
    </article>
  )
}

export function MemberManagementPage({
  currentUserId,
  onNavigate,
  projectId,
}: MemberManagementPageProps) {
  const [startAt, setStartAt] = useState(0)
  const [successMessage, setSuccessMessage] = useState<string | null>(null)
  const {
    data: project,
    error: projectError,
    isLoading: isProjectLoading,
    refetch: refetchProject,
  } = useGetProjectQuery(projectId)
  const {
    data: members,
    error: membersError,
    isFetching,
    isLoading: isMembersLoading,
    refetch: refetchMembers,
  } = useGetProjectMembersQuery({
    max_results: PAGE_SIZE,
    projectId,
    start_at: startAt,
  })

  if (isProjectLoading) {
    return (
      <>
        <button className="back-link" onClick={() => onNavigate('/projects')} type="button">
          <span aria-hidden="true">←</span>
          Projects
        </button>
        <MemberListSkeleton />
      </>
    )
  }

  if (projectError || !project) {
    const feedback = projectRouteFeedback(projectError)
    return (
      <ProjectFeedback
          primaryAction={{ label: 'Back to projects', onClick: () => onNavigate('/projects') }}
          secondaryAction={feedback.retryable ? { label: 'Try again', onClick: () => void refetchProject() } : undefined}
          message={feedback.message}
          title={feedback.title}
          tone="error"
        />
    )
  }

  const isOwner = project.owner_id === currentUserId
  const memberListProjectFeedback = isMemberQueryError(membersError)
    && ['PROJECT_NOT_FOUND', 'FORBIDDEN', 'UNAUTHORIZED'].includes(membersError.data.code)
    ? projectRouteFeedback(membersError)
    : null

  return (
    <div className="member-page">
      <button className="back-link" onClick={() => onNavigate(`/projects/${project.id}`)} type="button">
        <span aria-hidden="true">←</span>
        Project overview
      </button>

      <div className="page-heading member-page-heading">
        <div>
          <p className="page-context">{project.name}</p>
          <h1>Project members</h1>
          <p>
            {isOwner
              ? 'Manage who can contribute to this project and what they can change.'
              : 'See who belongs to this project and their current access level.'}
          </p>
        </div>
        <span className={`member-access-badge${isOwner ? ' member-access-owner' : ''}`}>
          {isOwner ? 'Owner access' : 'View only'}
        </span>
      </div>

      {successMessage ? (
        <div className="success-notice member-success-notice" aria-live="polite">
          <span>{successMessage}</span>
          <button onClick={() => setSuccessMessage(null)} type="button">Dismiss</button>
        </div>
      ) : null}

      {!isOwner ? (
        <div className="member-readonly-note">
          <strong>Member management is Owner-only.</strong>
          <span>You can view this list, but only the Project Owner can add, remove, or change member roles.</span>
        </div>
      ) : null}

      <div className={`member-management-layout${isOwner ? '' : ' member-management-readonly'}`}>
        <section className="member-list-panel" aria-labelledby="member-list-title">
          <div className="member-panel-heading member-list-heading">
            <div>
              <p className="page-context">Access roster</p>
              <h2 id="member-list-title">Members</h2>
            </div>
            {members ? (
              <span aria-live="polite">
                {members.total} {members.total === 1 ? 'member' : 'members'}
                {isFetching && !isMembersLoading ? ' · Refreshing…' : ''}
              </span>
            ) : null}
          </div>

          {isMembersLoading ? <MemberListSkeleton /> : null}

          {!isMembersLoading && membersError ? (
            <ProjectFeedback
              action={memberListProjectFeedback ? undefined : { label: 'Try again', onClick: () => void refetchMembers() }}
              primaryAction={memberListProjectFeedback
                ? { label: 'Back to projects', onClick: () => onNavigate('/projects') }
                : undefined}
              secondaryAction={memberListProjectFeedback?.retryable
                ? { label: 'Try again', onClick: () => void refetchMembers() }
                : undefined}
              message={memberListProjectFeedback?.message ?? memberErrorMessage(membersError)}
              title={memberListProjectFeedback?.title ?? 'Members are unavailable'}
              tone="error"
            />
          ) : null}

          {!isMembersLoading && !membersError && members?.items.length === 0 ? (
            <ProjectFeedback
              message="No members were returned for this project."
              title="No members found"
            />
          ) : null}

          {!membersError && members && members.items.length > 0 ? (
            <>
              <div className="member-list" aria-busy={isFetching}>
                {members.items.map((member) => (
                  <MemberRow
                    canManage={isOwner}
                    currentUserId={currentUserId}
                    key={`${member.id}-${member.role}`}
                    member={member}
                    onRemoved={() => {
                      if (members.items.length === 1 && startAt > 0) {
                        setStartAt(Math.max(0, startAt - members.max_results))
                      }
                    }}
                    onSuccess={setSuccessMessage}
                    projectId={project.id}
                  />
                ))}
              </div>
              <nav className="pagination member-pagination" aria-label="Member pages">
                <button
                  className="secondary-action"
                  disabled={members.start_at === 0 || isFetching}
                  onClick={() => setStartAt(Math.max(0, members.start_at - members.max_results))}
                  type="button"
                >
                  Previous
                </button>
                <span>
                  {members.start_at + 1}–{Math.min(members.start_at + members.items.length, members.total)} of {members.total}
                </span>
                <button
                  className="secondary-action"
                  disabled={members.is_last || isFetching}
                  onClick={() => setStartAt(members.start_at + members.max_results)}
                  type="button"
                >
                  Next
                </button>
              </nav>
            </>
          ) : null}
        </section>

        {isOwner ? (
          <div className="member-owner-controls">
            <AddMemberForm onSuccess={setSuccessMessage} projectId={project.id} />
            <OwnershipTransferPanel
              currentUserId={currentUserId}
              key={members?.start_at ?? 0}
              members={members?.items ?? []}
              onSuccess={setSuccessMessage}
              projectId={project.id}
            />
          </div>
        ) : null}
      </div>
    </div>
  )
}
