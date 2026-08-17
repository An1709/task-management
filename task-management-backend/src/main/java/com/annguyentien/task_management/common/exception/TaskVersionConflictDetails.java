package com.annguyentien.task_management.common.exception;

import java.util.Map;

public record TaskVersionConflictDetails(long currentVersion) implements ErrorResponseDetails {

	@Override
	public Map<String, Object> toResponseDetails() {
		return Map.of("current_version", currentVersion);
	}
}
