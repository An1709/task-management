package com.annguyentien.task_management.task.dto.request;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateTaskRequest(
		String title,
		String description,
		String priority,
		@JsonProperty("assignee_ids")
		List<String> assigneeIds,
		@JsonProperty("due_date")
		String dueDate
) {
}
