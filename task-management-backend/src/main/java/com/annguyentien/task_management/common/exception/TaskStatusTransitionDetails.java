package com.annguyentien.task_management.common.exception;

import java.util.List;
import java.util.Map;

public record TaskStatusTransitionDetails(List<String> allowedNextStatuses) implements ErrorResponseDetails {

	public TaskStatusTransitionDetails {
		allowedNextStatuses = List.copyOf(allowedNextStatuses);
	}

	@Override
	public Map<String, Object> toResponseDetails() {
		return Map.of("allowed_next_statuses", allowedNextStatuses);
	}
}
