package com.annguyentien.task_management.task.dto.response;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskCreatorResponse(
		UUID id,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl
) {
}
