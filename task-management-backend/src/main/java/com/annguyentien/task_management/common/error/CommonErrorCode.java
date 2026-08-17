package com.annguyentien.task_management.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import lombok.Getter;

@Getter
public enum CommonErrorCode implements ErrorCode {
	VALIDATION_ERROR(1000, "Request validation failed", HttpStatus.BAD_REQUEST, ErrorCategory.VALIDATION),
	UNAUTHORIZED(1010, "Access token is missing, expired, or invalid.", HttpStatus.UNAUTHORIZED, ErrorCategory.AUTHENTICATION),
	FORBIDDEN(1011, "Current user does not have permission for this resource.", HttpStatus.FORBIDDEN, ErrorCategory.AUTHORIZATION),
	CONFLICT(1037, "Resource conflict occurred.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	RATE_LIMITED(1038, "Too many requests. Please try again later.", HttpStatus.TOO_MANY_REQUESTS, ErrorCategory.BUSINESS_RULE),
	INTERNAL_SERVER_ERROR(1098, "An unexpected error occurred.", HttpStatus.INTERNAL_SERVER_ERROR, ErrorCategory.SERVER),
	NOT_FOUND(1099, "Resource was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	CommonErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
		this.code = code;
		this.message = message;
		this.httpStatusCode = httpStatusCode;
		this.category = category;
	}

	@Override
	public String getKey() {
		return name();
	}
}
