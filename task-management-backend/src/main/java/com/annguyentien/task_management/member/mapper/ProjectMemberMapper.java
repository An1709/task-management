package com.annguyentien.task_management.member.mapper;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.member.dto.response.ProjectMemberResponse;
import com.annguyentien.task_management.member.entity.ProjectMember;

@Component
public class ProjectMemberMapper {

	public ProjectMemberResponse toResponse(ProjectMember projectMember) {
		return new ProjectMemberResponse(
				projectMember.getId(),
				projectMember.getProject().getId(),
				projectMember.getUser().getId(),
				projectMember.getUser().getFullName(),
				projectMember.getUser().getAvatarUrl(),
				projectMember.getUser().isActive(),
				projectMember.getRole(),
				projectMember.getInvitedBy() == null ? null : projectMember.getInvitedBy().getId(),
				projectMember.getCreatedAt(),
				projectMember.getUpdatedAt()
		);
	}
}
