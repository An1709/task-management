import { useMemo, useState, type ChangeEvent, type KeyboardEvent } from 'react'
import type { ProjectMember } from '../member/member.types'
import { memberMentionSelection, type MentionSelection } from './mentionCandidates'

interface MentionComposerProps {
  describedBy?: string
  error?: string | null
  id: string
  label: string
  maxLength: number
  members: ProjectMember[]
  membersLoading: boolean
  onContentChange: (content: string) => void
  onMentionsChange: (mentions: MentionSelection[]) => void
  placeholder?: string
  rows?: number
  selectedMentions: MentionSelection[]
  value: string
}

interface MentionQuery {
  end: number
  start: number
  value: string
}

function queryAtCaret(value: string, caret: number): MentionQuery | null {
  const beforeCaret = value.slice(0, caret)
  const match = beforeCaret.match(/(^|\s)@([^\s@]*)$/)
  if (!match) return null

  const queryStart = beforeCaret.length - match[2].length - 1
  return { end: caret, start: queryStart, value: match[2] }
}

export function MentionComposer({
  describedBy,
  error,
  id,
  label,
  maxLength,
  members,
  membersLoading,
  onContentChange,
  onMentionsChange,
  placeholder,
  rows = 3,
  selectedMentions,
  value,
}: MentionComposerProps) {
  const [mentionQuery, setMentionQuery] = useState<MentionQuery | null>(null)
  const [activeOption, setActiveOption] = useState(0)
  const listboxId = `${id}-mention-options`
  const activeMembers = useMemo(
    () => members.filter((member) => member.is_active !== false),
    [members],
  )
  const candidates = useMemo(() => {
    if (!mentionQuery) return []
    const query = mentionQuery.value.toLocaleLowerCase()
    return activeMembers
      .filter((member) => !selectedMentions.some(({ userId }) => userId === member.user_id))
      .filter((member) => {
        const selection = memberMentionSelection(member)
        return [selection.label, member.email, member.user_id]
          .filter(Boolean)
          .some((value) => value!.toLocaleLowerCase().includes(query))
      })
      .slice(0, 8)
  }, [activeMembers, mentionQuery, selectedMentions])

  const selectMember = (member: ProjectMember) => {
    if (!mentionQuery) return
    const selection = memberMentionSelection(member)
    const nextContent = `${value.slice(0, mentionQuery.start)}${selection.marker} ${value.slice(mentionQuery.end)}`
    onContentChange(nextContent)
    onMentionsChange([...selectedMentions, selection])
    setMentionQuery(null)
    setActiveOption(0)
    requestAnimationFrame(() => {
      const textarea = document.getElementById(id) as HTMLTextAreaElement | null
      const caret = mentionQuery.start + selection.marker.length + 1
      textarea?.focus()
      textarea?.setSelectionRange(caret, caret)
    })
  }

  const handleChange = (event: ChangeEvent<HTMLTextAreaElement>) => {
    const nextContent = event.target.value
    const nextMentions = selectedMentions.filter(({ marker }) =>
      nextContent.toLocaleLowerCase().includes(marker.toLocaleLowerCase()),
    )
    onContentChange(nextContent)
    if (nextMentions.length !== selectedMentions.length) {
      onMentionsChange(nextMentions)
    }
    setMentionQuery(queryAtCaret(nextContent, event.target.selectionStart))
    setActiveOption(0)
  }

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (!mentionQuery) return
    if (event.key === 'Escape') {
      event.preventDefault()
      setMentionQuery(null)
      return
    }
    if (candidates.length === 0) return
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActiveOption((current) => (current + 1) % candidates.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActiveOption((current) => (current - 1 + candidates.length) % candidates.length)
    } else if (event.key === 'Enter') {
      event.preventDefault()
      selectMember(candidates[activeOption])
    }
  }

  const removeMention = (mention: MentionSelection) => {
    onMentionsChange(selectedMentions.filter(({ userId }) => userId !== mention.userId))
  }

  return (
    <div className="mention-composer">
      <label htmlFor={id}>{label}</label>
      <textarea
        aria-autocomplete="list"
        aria-controls={mentionQuery ? listboxId : undefined}
        aria-describedby={describedBy}
        aria-expanded={Boolean(mentionQuery)}
        aria-invalid={Boolean(error)}
        aria-activedescendant={mentionQuery && candidates.length > 0
          ? `${listboxId}-${candidates[activeOption]?.user_id}`
          : undefined}
        id={id}
        maxLength={maxLength}
        onChange={handleChange}
        onClick={(event) => {
          setMentionQuery(queryAtCaret(value, event.currentTarget.selectionStart))
          setActiveOption(0)
        }}
        onKeyDown={handleKeyDown}
        placeholder={placeholder}
        rows={rows}
        value={value}
      />

      {mentionQuery ? (
        <div className="mention-options" id={listboxId} role="listbox" aria-label="Project members">
          {membersLoading ? <p role="status">Loading project members…</p> : null}
          {!membersLoading && candidates.length === 0 ? (
            <p>No matching active project members.</p>
          ) : null}
          {!membersLoading && candidates.map((member, index) => {
            const selection = memberMentionSelection(member)
            return (
              <button
                aria-selected={index === activeOption}
                className="mention-option"
                id={`${listboxId}-${member.user_id}`}
                key={member.user_id}
                onMouseDown={(event) => event.preventDefault()}
                onClick={() => selectMember(member)}
                role="option"
                type="button"
              >
                <span className="mention-avatar" aria-hidden="true">
                  {selection.label.charAt(0).toLocaleUpperCase()}
                </span>
                <span>
                  <strong>{selection.label}</strong>
                  <small>{member.email || `Project member · ${member.role.toLocaleLowerCase()}`}</small>
                </span>
              </button>
            )
          })}
        </div>
      ) : null}

      {selectedMentions.length > 0 ? (
        <div className="mention-selection" aria-label="Selected mentions">
          {selectedMentions.map((mention) => (
            <button
              key={mention.userId}
              onClick={() => removeMention(mention)}
              title={`Remove mention of ${mention.label}`}
              type="button"
            >
              <span>{mention.marker}</span>
              <span aria-hidden="true">×</span>
              <span className="sr-only">Remove mention</span>
            </button>
          ))}
        </div>
      ) : null}
    </div>
  )
}
