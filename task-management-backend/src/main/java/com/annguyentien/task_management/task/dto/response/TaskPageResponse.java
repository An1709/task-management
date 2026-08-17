package com.annguyentien.task_management.task.dto.response;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskPageResponse(
		@JsonProperty("start_at")
		int startAt,
		@JsonProperty("max_results")
		int maxResults,
		long total,
		@JsonProperty("is_last")
		boolean last,
		List<TaskResponse> items
) {
}
