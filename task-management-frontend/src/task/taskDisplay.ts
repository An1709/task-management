import type { ProjectMember } from '../member/member.types'

export function memberIdentity(member: ProjectMember) {
  return member.full_name?.trim() || member.email?.trim() || `User ${member.user_id.slice(0, 8)}…`
}

export function memberLabel(member: ProjectMember, currentUserId: string) {
  const role = member.role.charAt(0) + member.role.slice(1).toLowerCase()
  const identity = memberIdentity(member)
  return `${identity}${member.user_id === currentUserId ? ' (you)' : ''} — ${role}`
}
