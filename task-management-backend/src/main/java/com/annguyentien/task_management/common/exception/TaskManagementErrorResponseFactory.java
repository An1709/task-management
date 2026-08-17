package com.annguyentien.task_management.common.exception;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;
import com.annguyentien.task_management.common.response.ApiErrorResponse;

public final class TaskManagementErrorResponseFactory {

	private TaskManagementErrorResponseFactory() {
	}

	public static ApiErrorResponse failure(ErrorCode errorCode, List<ErrorDetail> details, String path) {
		return failure(errorCode, details, Map.of(), path);
	}

	public static ApiErrorResponse failure(
			ErrorCode errorCode,
			List<ErrorDetail> details,
			Map<String, Object> responseDetails,
			String path
	) {
		List<ErrorDetail> fieldErrors = details == null ? List.of() : details;
		boolean validationError = errorCode.getCategory() == ErrorCategory.VALIDATION;
		return ApiErrorResponse.failure(
				errorCode.getKey(),
				errorCode.getMessage(),
				validationError ? Map.of("field_errors", fieldErrors) : responseDetails,
				Instant.now(),
				path,
				"req_" + UUID.randomUUID()
		);
	}
}
