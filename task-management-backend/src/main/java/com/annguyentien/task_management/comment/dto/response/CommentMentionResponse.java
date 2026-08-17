package com.annguyentien.task_management.comment.dto.response;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CommentMentionResponse(
		@JsonProperty("user_id")
		UUID userId,
		@JsonProperty("full_name")
		String fullName,
		@JsonProperty("avatar_url")
		String avatarUrl
) {
}
