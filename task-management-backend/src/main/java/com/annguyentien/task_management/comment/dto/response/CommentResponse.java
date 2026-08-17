package com.annguyentien.task_management.comment.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

public record CommentResponse(
		UUID id,
		@JsonProperty("task_id")
		UUID taskId,
		@JsonProperty("author_id")
		UUID authorId,
		@JsonProperty("parent_comment_id")
		UUID parentCommentId,
		String content,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt,
		@JsonProperty("deleted_at")
		Instant deletedAt,
		List<CommentMentionResponse> mentions,
		@JsonInclude(JsonInclude.Include.NON_NULL)
		List<CommentResponse> replies
) {
}
