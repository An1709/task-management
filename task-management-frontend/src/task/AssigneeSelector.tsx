import { useEffect, useMemo, useRef, useState, type KeyboardEvent } from 'react'
import type { ProjectMember } from '../member/member.types'
import { memberIdentity, memberLabel } from './taskDisplay'

interface AssigneeSelectorProps {
  currentUserId: string
  disabled?: boolean
  error?: string
  id: string
  label?: string
  loading?: boolean
  members: ProjectMember[]
  onChange: (userIds: string[]) => void
  value: string[]
}

interface MenuPosition {
  left: number
  top: number
  width: number
}

function roleLabel(member: ProjectMember) {
  return member.role.charAt(0) + member.role.slice(1).toLowerCase()
}

export function AssigneeSelector({
  currentUserId,
  disabled,
  error,
  id,
  label = 'Assignees',
  loading = false,
  members,
  onChange,
  value,
}: AssigneeSelectorProps) {
  const [isOpen, setIsOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [activeIndex, setActiveIndex] = useState(0)
  const [menuPosition, setMenuPosition] = useState<MenuPosition | null>(null)
  const rootRef = useRef<HTMLDivElement>(null)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const searchRef = useRef<HTMLInputElement>(null)
  const errorId = `${id}-error`
  const listboxId = `${id}-listbox`

  const activeMembers = useMemo(
    () => members.filter((member) => member.is_active),
    [members],
  )
  const duplicateNameIds = useMemo(() => {
    const nameCounts = new Map<string, number>()
    activeMembers.forEach((member) => {
      const name = member.full_name.trim().toLocaleLowerCase()
      if (name) {
        nameCounts.set(name, (nameCounts.get(name) ?? 0) + 1)
      }
    })
    return new Set(activeMembers
      .filter((member) => (nameCounts.get(member.full_name.trim().toLocaleLowerCase()) ?? 0) > 1)
      .map((member) => member.user_id))
  }, [activeMembers])
  const filteredMembers = useMemo(() => {
    const normalizedQuery = query.trim().toLocaleLowerCase()
    if (!normalizedQuery) {
      return activeMembers
    }
    return activeMembers.filter((member) => (
      member.full_name.toLocaleLowerCase().includes(normalizedQuery)
      || member.email?.toLocaleLowerCase().includes(normalizedQuery)
    ))
  }, [activeMembers, query])
  const selectedMembers = activeMembers.filter((member) => value.includes(member.user_id))
  const selectedMemberNames = selectedMembers.map(memberIdentity)

  const updateMenuPosition = () => {
    const triggerBounds = triggerRef.current?.getBoundingClientRect()
    if (!triggerBounds) {
      return
    }
    const horizontalMargin = 16
    const width = Math.min(
      Math.max(triggerBounds.width, 280),
      window.innerWidth - (horizontalMargin * 2),
    )
    setMenuPosition({
      left: Math.min(Math.max(horizontalMargin, triggerBounds.left), window.innerWidth - width - horizontalMargin),
      top: Math.min(triggerBounds.bottom + 8, window.innerHeight - 340),
      width,
    })
  }

  const closeMenu = (returnFocus = false) => {
    setIsOpen(false)
    setQuery('')
    if (returnFocus) {
      window.requestAnimationFrame(() => triggerRef.current?.focus())
    }
  }

  const openMenu = () => {
    if (disabled || loading) {
      return
    }
    updateMenuPosition()
    setIsOpen(true)
    setActiveIndex(0)
    window.requestAnimationFrame(() => searchRef.current?.focus())
  }

  const toggleMember = (userId: string) => {
    onChange(value.includes(userId)
      ? value.filter((selectedUserId) => selectedUserId !== userId)
      : [...value, userId])
  }

  const handleSearchKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Escape') {
      event.preventDefault()
      closeMenu(true)
      return
    }
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActiveIndex((index) => Math.min(index + 1, Math.max(filteredMembers.length - 1, 0)))
      return
    }
    if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActiveIndex((index) => Math.max(index - 1, 0))
      return
    }
    if (event.key === 'Enter' && filteredMembers[activeIndex]) {
      event.preventDefault()
      toggleMember(filteredMembers[activeIndex].user_id)
    }
  }

  useEffect(() => {
    if (!isOpen) {
      return
    }
    const handlePointerDown = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) {
        closeMenu()
      }
    }
    const handleViewportChange = () => updateMenuPosition()
    document.addEventListener('mousedown', handlePointerDown)
    window.addEventListener('resize', handleViewportChange)
    window.addEventListener('scroll', handleViewportChange, true)
    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      window.removeEventListener('resize', handleViewportChange)
      window.removeEventListener('scroll', handleViewportChange, true)
    }
  }, [isOpen])

  return (
    <div className="task-form-field task-assignee-selector" ref={rootRef}>
      <label id={`${id}-label`}>{label}</label>
      <button
        aria-controls={isOpen ? listboxId : undefined}
        aria-describedby={error ? errorId : undefined}
        aria-expanded={isOpen}
        aria-haspopup="listbox"
        aria-invalid={Boolean(error)}
        aria-labelledby={`${id}-label ${id}-selection`}
        className="task-assignee-trigger"
        disabled={disabled || loading}
        id={id}
        onClick={openMenu}
        onKeyDown={(event) => {
          if (event.key === 'ArrowDown' || event.key === 'Enter' || event.key === ' ') {
            event.preventDefault()
            openMenu()
          }
        }}
        ref={triggerRef}
        type="button"
      >
        <span id={`${id}-selection`}>
          {loading
            ? 'Loading project members…'
            : selectedMemberNames.length === 0
            ? 'No assignees'
            : selectedMemberNames.length === 1
              ? selectedMemberNames[0]
              : `${selectedMemberNames[0]} +${selectedMemberNames.length - 1}`}
        </span>
        <span aria-hidden="true">⌄</span>
      </button>
      {error ? <p className="task-field-error" id={errorId} role="alert">{error}</p> : null}

      {isOpen && menuPosition ? (
        <div
          className="task-assignee-menu"
          style={{ left: menuPosition.left, top: menuPosition.top, width: menuPosition.width }}
        >
          <div className="task-assignee-menu-search">
            <label className="task-visually-hidden" htmlFor={`${id}-search`}>Search project members</label>
            <input
              aria-activedescendant={filteredMembers[activeIndex] ? `${id}-option-${filteredMembers[activeIndex].user_id}` : undefined}
              aria-autocomplete="list"
              aria-controls={listboxId}
              id={`${id}-search`}
              onChange={(event) => {
                setQuery(event.target.value)
                setActiveIndex(0)
              }}
              onKeyDown={handleSearchKeyDown}
              placeholder="Search members"
              ref={searchRef}
              type="search"
              value={query}
            />
            <button
              className="text-action"
              disabled={value.length === 0}
              onClick={() => onChange([])}
              type="button"
            >
              Clear all
            </button>
          </div>
          <p className="task-assignee-menu-status" aria-live="polite">
            {value.length === 0 ? 'No members selected.' : `${value.length} member${value.length === 1 ? '' : 's'} selected.`}
          </p>
          <ul
            aria-labelledby={`${id}-label`}
            aria-multiselectable="true"
            className="task-assignee-options"
            id={listboxId}
            role="listbox"
          >
            {!loading ? filteredMembers.map((member, index) => {
              const isSelected = value.includes(member.user_id)
              return (
                <li
                  aria-selected={isSelected}
                  className={`task-assignee-option${index === activeIndex ? ' task-assignee-option-active' : ''}`}
                  id={`${id}-option-${member.user_id}`}
                  key={member.user_id}
                  onClick={() => toggleMember(member.user_id)}
                  role="option"
                >
                  <span aria-hidden="true" className="task-assignee-option-check">{isSelected ? '✓' : ''}</span>
                  <span className="task-assignee-option-identity">
                    <strong title={duplicateNameIds.has(member.user_id) ? member.user_id : undefined}>
                      {memberIdentity(member)}
                    </strong>
                    <span>
                      {member.user_id === currentUserId ? 'You · ' : ''}{roleLabel(member)}
                      {member.email ? ` · ${member.email}` : ''}
                      {duplicateNameIds.has(member.user_id) ? ` · ID ${member.user_id.slice(0, 8)}` : ''}
                    </span>
                  </span>
                  <span className="task-visually-hidden">{memberLabel(member, currentUserId)}{isSelected ? ', selected' : ', not selected'}</span>
                </li>
              )
            }) : null}
            {loading ? (
              <li className="task-assignee-empty" role="status">Loading active project members…</li>
            ) : null}
            {!loading && filteredMembers.length === 0 ? (
              <li className="task-assignee-empty" role="status">No active project members match that search.</li>
            ) : null}
          </ul>
        </div>
      ) : null}
    </div>
  )
}
