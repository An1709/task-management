package com.annguyentien.task_management.admin.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateAdminUserRequest(
		String email,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
		String password,
		@JsonProperty("avatar_url")
		String avatarUrl,
		@JsonProperty("system_role")
		String systemRole,
		@JsonProperty("is_active")
		Boolean active
) {
}
