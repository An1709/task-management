package com.annguyentien.task_management.task.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskRealtimePayload(
		UUID id,
		@JsonProperty("project_id")
		UUID projectId,
		TaskStatus status,
		@JsonProperty("updated_at")
		Instant updatedAt,
		long version
) {
	public static TaskRealtimePayload from(Task task) {
		return new TaskRealtimePayload(
				task.getId(),
				task.getProject().getId(),
				task.getStatus(),
				task.getUpdatedAt(),
				task.getVersion()
		);
	}
}
