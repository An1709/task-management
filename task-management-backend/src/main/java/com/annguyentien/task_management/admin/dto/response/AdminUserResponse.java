package com.annguyentien.task_management.admin.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.user.entity.SystemRole;
import com.fasterxml.jackson.annotation.JsonProperty;

public record AdminUserResponse(
		UUID id,
		String email,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl,
		@JsonProperty("is_active")
		boolean active,
		@JsonProperty("system_role")
		SystemRole systemRole,
		@JsonProperty("is_root_admin")
		boolean rootAdmin,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt
) {
}
