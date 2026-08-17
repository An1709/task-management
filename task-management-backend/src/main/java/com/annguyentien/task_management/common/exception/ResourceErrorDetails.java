package com.annguyentien.task_management.common.exception;

import java.util.Map;

public record ResourceErrorDetails(String resource) implements ErrorResponseDetails {

	public ResourceErrorDetails {
		if (resource == null || resource.isBlank()) {
			throw new IllegalArgumentException("Resource error details require a resource.");
		}
	}

	@Override
	public Map<String, Object> toResponseDetails() {
		return Map.of("resource", resource);
	}
}
