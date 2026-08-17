import type { ProjectMember } from '../member/member.types'

export interface MentionSelection {
  label: string
  marker: string
  userId: string
}

export function memberMentionSelection(member: ProjectMember): MentionSelection {
  const label = member.full_name?.trim() || `User ${member.user_id.slice(0, 8)}`
  return {
    label,
    marker: `@${label}`,
    userId: member.user_id,
  }
}
