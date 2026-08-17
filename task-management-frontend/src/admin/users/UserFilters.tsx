import { useState, type FormEvent } from 'react'
import type { SystemRole } from '../../auth/auth.types'

interface UserFiltersProps {
  active?: boolean
  disabled: boolean
  onApply: (filters: {
    search?: string
    is_active?: boolean
    system_role?: SystemRole
  }) => void
  role?: SystemRole
  search?: string
}

export function UserFilters({
  active,
  disabled,
  onApply,
  role,
  search,
}: UserFiltersProps) {
  const [draftSearch, setDraftSearch] = useState(search ?? '')
  const [draftActive, setDraftActive] = useState(active === undefined ? '' : String(active))
  const [draftRole, setDraftRole] = useState<SystemRole | ''>(role ?? '')

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onApply({
      search: draftSearch.trim() || undefined,
      is_active: draftActive === '' ? undefined : draftActive === 'true',
      system_role: draftRole || undefined,
    })
  }

  return (
    <form className="admin-filters" onSubmit={handleSubmit}>
      <div className="admin-search-field">
        <label htmlFor="admin-user-search">Search accounts</label>
        <input
          id="admin-user-search"
          disabled={disabled}
          onChange={(event) => setDraftSearch(event.target.value)}
          placeholder="Email or full name"
          type="search"
          value={draftSearch}
        />
      </div>
      <div className="admin-filter-field">
        <label htmlFor="admin-status-filter">Status</label>
        <select
          id="admin-status-filter"
          disabled={disabled}
          onChange={(event) => setDraftActive(event.target.value)}
          value={draftActive}
        >
          <option value="true">Active</option>
          <option value="false">Archived / inactive</option>
          <option value="">All accounts</option>
        </select>
      </div>
      <div className="admin-filter-field">
        <label htmlFor="admin-role-filter">System role</label>
        <select
          id="admin-role-filter"
          disabled={disabled}
          onChange={(event) => setDraftRole(event.target.value as SystemRole | '')}
          value={draftRole}
        >
          <option value="">All roles</option>
          <option value="USER">User</option>
          <option value="ADMIN">Admin</option>
        </select>
      </div>
      <button className="secondary-action admin-filter-action" disabled={disabled} type="submit">
        Apply filters
      </button>
    </form>
  )
}
