package com.annguyentien.task_management.task.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskWatcherResponse(
		UUID id,
		@JsonProperty("task_id")
		UUID taskId,
		@JsonProperty("user_id")
		UUID userId,
		@JsonProperty("created_at")
		Instant createdAt
) {
}
