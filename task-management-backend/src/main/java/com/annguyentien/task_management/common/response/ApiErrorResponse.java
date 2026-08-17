package com.annguyentien.task_management.common.response;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ApiErrorResponse(
		boolean success,
		String code,
		String message,
		Map<String, Object> details,
		Instant timestamp,
		String path,
		@JsonProperty("request_id")
		String requestId
) {
	public static ApiErrorResponse failure(
			String code,
			String message,
			Map<String, Object> details,
			Instant timestamp,
			String path,
			String requestId
	) {
		return new ApiErrorResponse(false, code, message, Map.copyOf(details), timestamp, path, requestId);
	}
}
