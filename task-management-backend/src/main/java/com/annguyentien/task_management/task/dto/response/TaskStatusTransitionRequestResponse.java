package com.annguyentien.task_management.task.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionDecision;
import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskStatusTransitionRequestResponse(
		UUID id,
		@JsonProperty("task_id")
		UUID taskId,
		@JsonProperty("requested_by")
		UUID requestedBy,
		@JsonProperty("requested_by_full_name")
		String requestedByFullName,
		@JsonProperty("from_status")
		TaskStatus fromStatus,
		@JsonProperty("requested_status")
		TaskStatus requestedStatus,
		@JsonProperty("decision_status")
		TaskStatusTransitionDecision decisionStatus,
		@JsonProperty("task_version")
		long taskVersion,
		@JsonProperty("reviewed_by")
		UUID reviewedBy,
		@JsonProperty("reviewed_by_full_name")
		String reviewedByFullName,
		@JsonProperty("reviewed_at")
		Instant reviewedAt,
		@JsonProperty("rejection_reason")
		String rejectionReason,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt
) {
}
