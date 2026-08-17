package com.annguyentien.task_management.task.dto.request;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateTaskAssigneesRequest(
		@JsonProperty("assignee_ids")
		List<String> assigneeIds,
		@JsonProperty("expected_version")
		Long expectedVersion
) {
}
