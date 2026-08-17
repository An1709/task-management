package com.annguyentien.task_management.task.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskResponse(
		UUID id,
		@JsonProperty("project_id")
		UUID projectId,
		String title,
		String description,
		TaskStatus status,
		@JsonProperty("allowed_next_statuses")
		List<TaskStatus> allowedNextStatuses,
		@JsonProperty("can_manage")
		boolean canManage,
		@JsonProperty("can_request_status_transition")
		boolean canRequestStatusTransition,
		@JsonProperty("is_watching")
		boolean isWatching,
		TaskPriority priority,
		List<TaskAssigneeResponse> assignees,
		@JsonProperty("created_by")
		UUID createdBy,
		TaskCreatorResponse creator,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt,
		@JsonProperty("deleted_at")
		Instant deletedAt,
		long version
) {
}
