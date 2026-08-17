package com.annguyentien.task_management.member.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.member.entity.ProjectRole;
import com.fasterxml.jackson.annotation.JsonProperty;

public record ProjectMemberResponse(
		UUID id,
		@JsonProperty("project_id")
		UUID projectId,
		@JsonProperty("user_id")
		UUID userId,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl,
		@JsonProperty("is_active")
		boolean active,
		ProjectRole role,
		@JsonProperty("invited_by")
		UUID invitedBy,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt
) {
}
