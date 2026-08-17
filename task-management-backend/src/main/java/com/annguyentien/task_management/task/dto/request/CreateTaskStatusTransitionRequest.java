package com.annguyentien.task_management.task.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateTaskStatusTransitionRequest(
		@JsonProperty("requested_status")
		String requestedStatus,
		@JsonProperty("expected_version")
		Long expectedVersion
) {
}
