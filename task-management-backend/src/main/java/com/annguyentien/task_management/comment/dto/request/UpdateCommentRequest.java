package com.annguyentien.task_management.comment.dto.request;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateCommentRequest(
		String content,
		@JsonProperty("parent_comment_id")
		String parentCommentId,
		@JsonProperty("mentioned_user_ids")
		List<String> mentionedUserIds
) {
}
