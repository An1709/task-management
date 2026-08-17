package com.annguyentien.task_management.user.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateCurrentUserRequest(
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl
) {
}
