package com.annguyentien.task_management.common.exception;

import java.util.Map;

public record AuthorizationErrorDetails(String resource, String action) implements ErrorResponseDetails {

	public AuthorizationErrorDetails {
		if (resource == null || resource.isBlank() || action == null || action.isBlank()) {
			throw new IllegalArgumentException("Authorization error details require resource and action.");
		}
	}

	@Override
	public Map<String, Object> toResponseDetails() {
		return Map.of("resource", resource, "action", action);
	}
}
