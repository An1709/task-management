package com.annguyentien.task_management.task.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateTaskRequest(
		String title,
		String description,
		String priority,
		@JsonProperty("expected_version")
		Long expectedVersion,
		@JsonProperty("due_date")
		String dueDate
) {
}
