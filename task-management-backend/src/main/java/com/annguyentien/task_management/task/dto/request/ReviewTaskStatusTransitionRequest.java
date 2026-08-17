package com.annguyentien.task_management.task.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ReviewTaskStatusTransitionRequest(
		@JsonProperty("rejection_reason")
		String rejectionReason
) {
}
