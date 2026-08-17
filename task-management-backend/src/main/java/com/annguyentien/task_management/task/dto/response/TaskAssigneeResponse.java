package com.annguyentien.task_management.task.dto.response;

import java.util.UUID;

import com.annguyentien.task_management.member.entity.ProjectRole;
import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskAssigneeResponse(
		@JsonProperty("user_id")
		UUID userId,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl,
		ProjectRole role
) {
}
