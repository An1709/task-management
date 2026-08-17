package com.annguyentien.task_management.comment.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CommentPageResponse(
		@JsonProperty("start_at")
		int startAt,
		@JsonProperty("max_results")
		int maxResults,
		long total,
		@JsonProperty("is_last")
		boolean last,
		List<CommentResponse> items
) {
}
