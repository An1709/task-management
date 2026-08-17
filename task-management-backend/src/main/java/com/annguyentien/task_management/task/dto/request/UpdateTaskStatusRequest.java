package com.annguyentien.task_management.task.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateTaskStatusRequest(
		String status,
		@JsonProperty("expected_version")
		Long expectedVersion
) {
}
