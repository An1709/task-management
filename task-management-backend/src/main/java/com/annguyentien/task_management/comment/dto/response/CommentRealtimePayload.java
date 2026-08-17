package com.annguyentien.task_management.comment.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.comment.entity.Comment;
import com.fasterxml.jackson.annotation.JsonProperty;

public record CommentRealtimePayload(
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
		Instant deletedAt
) {
	public static CommentRealtimePayload from(Comment comment) {
		return new CommentRealtimePayload(
				comment.getId(),
				comment.getTask().getId(),
				comment.getAuthor().getId(),
				comment.getParent() == null ? null : comment.getParent().getId(),
				comment.getContent(),
				comment.getCreatedAt(),
				comment.getUpdatedAt(),
				comment.getDeletedAt()
		);
	}
}
