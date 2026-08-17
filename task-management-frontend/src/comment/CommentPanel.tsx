import { useRef, useState, type FormEvent, type ReactNode } from 'react'
import type { ProjectMember } from '../member/member.types'
import { MentionComposer } from './MentionComposer'
import {
  useCreateCommentMutation,
  useDeleteCommentMutation,
  useGetCommentsQuery,
  useUpdateCommentMutation,
} from './commentApi'
import { commentContentError, commentErrorMessage } from './commentErrors'
import type { Comment, CommentMention } from './comment.types'
import { memberMentionSelection, type MentionSelection } from './mentionCandidates'
import './Comment.css'

interface CommentPanelProps {
  canAdd: boolean
  currentUserId: string
  isOwner: boolean
  members: ProjectMember[]
  membersLoading: boolean
  taskId: string
}

interface ComposerDraft {
  content: string
  mentions: MentionSelection[]
}

interface EditDraft extends ComposerDraft {
  commentId: string
}

interface ReplyTarget {
  rootId: string
  targetId: string
}

const MAX_CONTENT_LENGTH = 5000
const PAGE_SIZE = 20
const DEFAULT_VISIBLE_REPLIES = 3
const EMPTY_DRAFT: ComposerDraft = { content: '', mentions: [] }

function formatCommentDate(value: string) {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

function shortId(value: string) {
  return value.slice(0, 8)
}

function fallbackMention(userId: string): MentionSelection {
  const label = `User ${shortId(userId)}`
  return { label, marker: `@${label}`, userId }
}

function selectionsFromComment(comment: Comment): MentionSelection[] {
  return comment.mentions.map((mention) => ({
    label: mention.full_name,
    marker: `@${mention.full_name}`,
    userId: mention.user_id,
  }))
}

function localContentError(content: string) {
  const normalized = content.trim()
  if (!normalized) return 'Comment content is required.'
  if (normalized.length > MAX_CONTENT_LENGTH) {
    return 'Comment content must not exceed 5,000 characters.'
  }
  return null
}

function escapeRegularExpression(value: string) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function renderMentionedContent(content: string, mentions: CommentMention[]): ReactNode {
  const markers = mentions
    .map(({ full_name }) => `@${full_name.trim()}`)
    .filter((marker) => marker.length > 1)
    .sort((left, right) => right.length - left.length)
  if (markers.length === 0) return content

  const markerSet = new Set(markers.map((marker) => marker.toLocaleLowerCase()))
  const pattern = new RegExp(`(${markers.map(escapeRegularExpression).join('|')})`, 'gi')
  return content.split(pattern).map((part, index) => (
    markerSet.has(part.toLocaleLowerCase())
      ? <span className="comment-mention" key={`${part}-${index}`}>{part}</span>
      : part
  ))
}

export function CommentPanel({
  canAdd,
  currentUserId,
  isOwner,
  members,
  membersLoading,
  taskId,
}: CommentPanelProps) {
  const [startAt, setStartAt] = useState(0)
  const [rootDraft, setRootDraft] = useState<ComposerDraft>(EMPTY_DRAFT)
  const [replyDrafts, setReplyDrafts] = useState<Record<string, ComposerDraft>>({})
  const [replyTarget, setReplyTarget] = useState<ReplyTarget | null>(null)
  const [editDraft, setEditDraft] = useState<EditDraft | null>(null)
  const [confirmingDeleteId, setConfirmingDeleteId] = useState<string | null>(null)
  const [expandedThreads, setExpandedThreads] = useState<Set<string>>(new Set())
  const [rootContentError, setRootContentError] = useState<string | null>(null)
  const [replyContentError, setReplyContentError] = useState<string | null>(null)
  const [editContentError, setEditContentError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const returnFocusRef = useRef<HTMLButtonElement | null>(null)
  const { data: page, error, isFetching, isLoading, refetch } = useGetCommentsQuery({
    max_results: PAGE_SIZE,
    start_at: startAt,
    taskId,
  })
  const [createComment, createResult] = useCreateCommentMutation()
  const [updateComment, updateResult] = useUpdateCommentMutation()
  const [deleteComment, deleteResult] = useDeleteCommentMutation()

  const resetMessages = () => {
    setActionError(null)
    setFeedback(null)
  }

  const restoreTriggerFocus = () => {
    requestAnimationFrame(() => returnFocusRef.current?.focus())
  }

  const memberSelection = (userId: string) => {
    const member = members.find(({ user_id }) => user_id === userId)
    return member ? memberMentionSelection(member) : fallbackMention(userId)
  }

  const authorLabel = (comment: Comment) => {
    if (comment.author_id === currentUserId) return 'You'
    const member = members.find(({ user_id }) => user_id === comment.author_id)
    return member?.full_name?.trim() || `User ${shortId(comment.author_id)}…`
  }

  const submitRoot = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    resetMessages()
    const validationError = localContentError(rootDraft.content)
    setRootContentError(validationError)
    if (validationError || createResult.isLoading) return

    try {
      await createComment({
        content: rootDraft.content.trim(),
        mentioned_user_ids: rootDraft.mentions.map(({ userId }) => userId),
        taskId,
      }).unwrap()
      setRootDraft(EMPTY_DRAFT)
      setStartAt(0)
      setFeedback('Comment added.')
    } catch (createError) {
      const fieldError = commentContentError(createError)
      setRootContentError(fieldError)
      setActionError(fieldError ? null : commentErrorMessage(createError))
    }
  }

  const beginReply = (
    root: Comment,
    target: Comment,
    trigger: HTMLButtonElement,
  ) => {
    resetMessages()
    setReplyContentError(null)
    setEditDraft(null)
    setConfirmingDeleteId(null)
    returnFocusRef.current = trigger
    setReplyTarget({ rootId: root.id, targetId: target.id })
    setExpandedThreads((current) => new Set(current).add(root.id))
    setReplyDrafts((current) => {
      const existing = current[root.id] ?? EMPTY_DRAFT
      if (target.parent_comment_id === null) return current[root.id] ? current : {
        ...current,
        [root.id]: existing,
      }
      const mention = memberSelection(target.author_id)
      if (existing.mentions.some(({ userId }) => userId === mention.userId)) return current
      return {
        ...current,
        [root.id]: {
          content: `${mention.marker} ${existing.content}`,
          mentions: [...existing.mentions, mention],
        },
      }
    })
  }

  const submitReply = async (event: FormEvent<HTMLFormElement>, rootId: string) => {
    event.preventDefault()
    resetMessages()
    const draft = replyDrafts[rootId] ?? EMPTY_DRAFT
    const validationError = localContentError(draft.content)
    setReplyContentError(validationError)
    if (validationError || createResult.isLoading) return

    try {
      await createComment({
        content: draft.content.trim(),
        mentioned_user_ids: draft.mentions.map(({ userId }) => userId),
        parent_comment_id: rootId,
        taskId,
      }).unwrap()
      setReplyDrafts((current) => {
        const next = { ...current }
        delete next[rootId]
        return next
      })
      setReplyTarget(null)
      setExpandedThreads((current) => new Set(current).add(rootId))
      setFeedback('Reply added.')
      restoreTriggerFocus()
    } catch (createError) {
      const fieldError = commentContentError(createError)
      setReplyContentError(fieldError)
      setActionError(fieldError ? null : commentErrorMessage(createError))
    }
  }

  const beginEdit = (comment: Comment, trigger: HTMLButtonElement) => {
    resetMessages()
    setEditContentError(null)
    setReplyTarget(null)
    setConfirmingDeleteId(null)
    returnFocusRef.current = trigger
    setEditDraft({
      commentId: comment.id,
      content: comment.content,
      mentions: selectionsFromComment(comment),
    })
  }

  const submitEdit = async (event: FormEvent<HTMLFormElement>, commentId: string) => {
    event.preventDefault()
    if (!editDraft || editDraft.commentId !== commentId) return
    resetMessages()
    const validationError = localContentError(editDraft.content)
    setEditContentError(validationError)
    if (validationError || updateResult.isLoading) return

    try {
      await updateComment({
        commentId,
        content: editDraft.content.trim(),
        mentioned_user_ids: editDraft.mentions.map(({ userId }) => userId),
        taskId,
      }).unwrap()
      setEditDraft(null)
      setFeedback('Comment updated.')
      restoreTriggerFocus()
    } catch (updateError) {
      const fieldError = commentContentError(updateError)
      setEditContentError(fieldError)
      setActionError(fieldError ? null : commentErrorMessage(updateError))
    }
  }

  const beginDelete = (commentId: string, trigger: HTMLButtonElement) => {
    resetMessages()
    setReplyTarget(null)
    setEditDraft(null)
    setEditContentError(null)
    returnFocusRef.current = trigger
    setConfirmingDeleteId(commentId)
  }

  const handleDelete = async (comment: Comment) => {
    resetMessages()
    try {
      await deleteComment({ commentId: comment.id, taskId }).unwrap()
      setConfirmingDeleteId(null)
      if (comment.parent_comment_id === null && page && page.items.length === 1 && startAt > 0) {
        setStartAt(Math.max(0, startAt - PAGE_SIZE))
      }
      setFeedback(comment.parent_comment_id === null ? 'Comment thread deleted.' : 'Reply deleted.')
      restoreTriggerFocus()
    } catch (deleteError) {
      setActionError(commentErrorMessage(deleteError))
    }
  }

  const renderComment = (comment: Comment, root: Comment) => {
    const isAuthor = comment.author_id === currentUserId
    const canEdit = isAuthor
    const canDelete = isOwner || isAuthor
    const wasEdited = comment.updated_at !== comment.created_at
    const isReply = comment.parent_comment_id !== null
    const isEditing = editDraft?.commentId === comment.id

    return (
      <article className={`comment-entry${isReply ? ' comment-entry-reply' : ''}`}>
        <div className="comment-meta">
          <div className="comment-author">
            <span className="comment-author-avatar" aria-hidden="true">
              {authorLabel(comment).charAt(0).toLocaleUpperCase()}
            </span>
            <strong>{authorLabel(comment)}</strong>
          </div>
          <span>{formatCommentDate(comment.created_at)}{wasEdited ? ' · Edited' : ''}</span>
        </div>

        {isEditing && editDraft ? (
          <form className="comment-edit-form" onSubmit={(event) => void submitEdit(event, comment.id)}>
            <MentionComposer
              describedBy={editContentError ? `edit-comment-error-${comment.id}` : undefined}
              error={editContentError}
              id={`edit-comment-${comment.id}`}
              label="Edit comment"
              maxLength={MAX_CONTENT_LENGTH}
              members={members}
              membersLoading={membersLoading}
              onContentChange={(content) => {
                setEditDraft((current) => current ? { ...current, content } : current)
                setEditContentError(null)
              }}
              onMentionsChange={(mentions) => {
                setEditDraft((current) => current ? { ...current, mentions } : current)
              }}
              selectedMentions={editDraft.mentions}
              value={editDraft.content}
            />
            {editContentError ? (
              <p className="comment-field-error" id={`edit-comment-error-${comment.id}`} role="alert">
                {editContentError}
              </p>
            ) : null}
            <div className="comment-inline-actions">
              <button className="secondary-action" disabled={updateResult.isLoading} onClick={() => {
                setEditDraft(null)
                setEditContentError(null)
                restoreTriggerFocus()
              }} type="button">Cancel</button>
              <button className="primary-action" disabled={updateResult.isLoading} type="submit">
                {updateResult.isLoading ? 'Saving…' : 'Save'}
              </button>
            </div>
          </form>
        ) : (
          <>
            <p className="comment-content">{renderMentionedContent(comment.content, comment.mentions)}</p>
            {comment.mentions.length > 0 ? (
              <div className="comment-mention-summary" aria-label="People mentioned">
                {comment.mentions.map((mention) => (
                  <span key={mention.user_id}>@{mention.full_name}</span>
                ))}
              </div>
            ) : null}
          </>
        )}

        {!isEditing && confirmingDeleteId !== comment.id ? (
          <div className="comment-item-actions">
            {canAdd ? (
              <button className="text-action" onClick={(event) => beginReply(root, comment, event.currentTarget)} type="button">
                Reply
              </button>
            ) : null}
            {canEdit ? (
              <button className="text-action" onClick={(event) => beginEdit(comment, event.currentTarget)} type="button">
                Edit
              </button>
            ) : null}
            {canDelete ? (
              <button className="text-action comment-delete-action" onClick={(event) => beginDelete(comment.id, event.currentTarget)} type="button">
                Delete
              </button>
            ) : null}
          </div>
        ) : null}

        {confirmingDeleteId === comment.id ? (
          <div className="comment-delete-confirmation" role="group" aria-label="Confirm comment deletion">
            <p>
              {isReply
                ? 'Delete this reply?'
                : isAuthor
                  ? 'Delete your comment and all replies in this thread?'
                  : 'Remove this thread and all replies as Project Owner?'}
            </p>
            <div className="comment-inline-actions">
              <button className="secondary-action" disabled={deleteResult.isLoading} onClick={() => {
                setConfirmingDeleteId(null)
                restoreTriggerFocus()
              }} type="button">Cancel</button>
              <button className="danger-action" disabled={deleteResult.isLoading} onClick={() => void handleDelete(comment)} type="button">
                {deleteResult.isLoading ? 'Deleting…' : 'Delete'}
              </button>
            </div>
          </div>
        ) : null}
      </article>
    )
  }

  return (
    <section className="comment-panel" aria-labelledby={`comments-title-${taskId}`}>
      <div className="comment-heading">
        <div>
          <h3 id={`comments-title-${taskId}`}>Comments</h3>
          <p>{page ? `${page.total} ${page.total === 1 ? 'thread' : 'threads'}` : 'Task discussion'}</p>
        </div>
        {isFetching && !isLoading ? <span role="status">Refreshing…</span> : null}
      </div>

      {canAdd ? (
        <form className="comment-form" onSubmit={submitRoot}>
          <MentionComposer
            describedBy={rootContentError ? `new-comment-error-${taskId}` : `new-comment-help-${taskId}`}
            error={rootContentError}
            id={`new-comment-${taskId}`}
            label="Add a comment"
            maxLength={MAX_CONTENT_LENGTH}
            members={members}
            membersLoading={membersLoading}
            onContentChange={(content) => {
              setRootDraft((current) => ({ ...current, content }))
              setRootContentError(null)
            }}
            onMentionsChange={(mentions) => setRootDraft((current) => ({ ...current, mentions }))}
            placeholder="Share an update, ask a question, or type @ to mention"
            selectedMentions={rootDraft.mentions}
            value={rootDraft.content}
          />
          {rootContentError ? (
            <p className="comment-field-error" id={`new-comment-error-${taskId}`} role="alert">{rootContentError}</p>
          ) : (
            <p className="comment-composer-help" id={`new-comment-help-${taskId}`}>
              Type @ to mention a current project member · {rootDraft.content.length.toLocaleString()}/5,000
            </p>
          )}
          <div className="comment-form-footer">
            <span />
            <button className="primary-action" disabled={createResult.isLoading} type="submit">
              {createResult.isLoading ? 'Adding…' : 'Add comment'}
            </button>
          </div>
        </form>
      ) : (
        <p className="comment-readonly-note">Comments are read-only for Viewers.</p>
      )}

      {isLoading ? (
        <div className="comment-loading" aria-label="Loading comments" aria-busy="true"><div /><div /></div>
      ) : null}

      {error ? (
        <div className="comment-error" role="alert">
          <p>{commentErrorMessage(error)}</p>
          <button className="secondary-action" onClick={() => void refetch()} type="button">Try again</button>
        </div>
      ) : null}

      {!isLoading && !error && page?.items.length === 0 ? (
        <div className="comment-empty">
          <p><strong>No comments yet.</strong></p>
          <p>{canAdd ? 'Start the discussion with a clear update or question.' : 'Project updates will appear here when someone comments.'}</p>
        </div>
      ) : null}

      {!error && page && page.items.length > 0 ? (
        <ol className="comment-list">
          {page.items.map((root) => {
            const replies = root.replies ?? []
            const isExpanded = expandedThreads.has(root.id)
            const visibleReplies = isExpanded ? replies : replies.slice(0, DEFAULT_VISIBLE_REPLIES)
            const hiddenReplyCount = replies.length - visibleReplies.length
            const replyDraft = replyDrafts[root.id] ?? EMPTY_DRAFT
            return (
              <li className="comment-thread" key={root.id}>
                {renderComment(root, root)}
                {visibleReplies.length > 0 ? (
                  <ol className="comment-replies" aria-label={`Replies to ${authorLabel(root)}`}>
                    {visibleReplies.map((reply) => <li key={reply.id}>{renderComment(reply, root)}</li>)}
                  </ol>
                ) : null}
                {replies.length > DEFAULT_VISIBLE_REPLIES ? (
                  <button className="comment-replies-toggle" onClick={() => {
                    setExpandedThreads((current) => {
                      const next = new Set(current)
                      if (next.has(root.id)) next.delete(root.id)
                      else next.add(root.id)
                      return next
                    })
                  }} type="button">
                    {isExpanded ? 'Show fewer replies' : `Show ${hiddenReplyCount} more ${hiddenReplyCount === 1 ? 'reply' : 'replies'}`}
                  </button>
                ) : null}
                {replyTarget?.rootId === root.id ? (
                  <form className="comment-reply-form" onSubmit={(event) => void submitReply(event, root.id)}>
                    <MentionComposer
                      describedBy={replyContentError ? `reply-comment-error-${root.id}` : undefined}
                      error={replyContentError}
                      id={`reply-comment-${root.id}`}
                      label={replyTarget.targetId === root.id ? 'Reply to thread' : 'Reply in this thread'}
                      maxLength={MAX_CONTENT_LENGTH}
                      members={members}
                      membersLoading={membersLoading}
                      onContentChange={(content) => {
                        setReplyDrafts((current) => ({
                          ...current,
                          [root.id]: { ...(current[root.id] ?? EMPTY_DRAFT), content },
                        }))
                        setReplyContentError(null)
                      }}
                      onMentionsChange={(mentions) => setReplyDrafts((current) => ({
                        ...current,
                        [root.id]: { ...(current[root.id] ?? EMPTY_DRAFT), mentions },
                      }))}
                      placeholder="Write a reply or type @ to mention"
                      rows={2}
                      selectedMentions={replyDraft.mentions}
                      value={replyDraft.content}
                    />
                    {replyContentError ? (
                      <p className="comment-field-error" id={`reply-comment-error-${root.id}`} role="alert">{replyContentError}</p>
                    ) : null}
                    <div className="comment-inline-actions">
                      <button className="secondary-action" disabled={createResult.isLoading} onClick={() => {
                        setReplyTarget(null)
                        setReplyContentError(null)
                        restoreTriggerFocus()
                      }} type="button">Cancel</button>
                      <button className="primary-action" disabled={createResult.isLoading} type="submit">
                        {createResult.isLoading ? 'Replying…' : 'Reply'}
                      </button>
                    </div>
                  </form>
                ) : null}
              </li>
            )
          })}
        </ol>
      ) : null}

      {page && page.total > 0 ? (
        <nav className="comment-pagination" aria-label="Comment thread pages">
          <p>Showing {page.start_at + 1}–{Math.min(page.start_at + page.items.length, page.total)} of {page.total} threads</p>
          <div>
            <button className="secondary-action" disabled={page.start_at === 0 || isFetching} onClick={() => setStartAt(Math.max(0, startAt - PAGE_SIZE))} type="button">Previous</button>
            <button className="secondary-action" disabled={page.is_last || isFetching} onClick={() => setStartAt(startAt + PAGE_SIZE)} type="button">Next</button>
          </div>
        </nav>
      ) : null}

      {feedback ? <p className="comment-feedback" role="status">{feedback}</p> : null}
      {actionError ? <p className="comment-action-error" role="alert">{actionError}</p> : null}
    </section>
  )
}
