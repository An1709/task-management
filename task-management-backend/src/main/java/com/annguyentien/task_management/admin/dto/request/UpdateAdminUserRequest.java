package com.annguyentien.task_management.admin.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateAdminUserRequest(
		String email,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl
) {
}
