package com.annguyentien.task_management.auth.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum AuthErrorCode implements ErrorCode {
	INVALID_CREDENTIALS(1005, "Email or password is incorrect.", HttpStatus.UNAUTHORIZED, ErrorCategory.AUTHENTICATION),
	ACCOUNT_INACTIVE(1006, "This account is inactive.", HttpStatus.FORBIDDEN, ErrorCategory.AUTHENTICATION),
	REFRESH_TOKEN_INVALID(1007, "Refresh token is invalid, expired, or revoked.", HttpStatus.UNAUTHORIZED, ErrorCategory.AUTHENTICATION),
	REFRESH_TOKEN_REUSE_DETECTED(1008, "Refresh token reuse was detected. Please log in again.", HttpStatus.UNAUTHORIZED, ErrorCategory.AUTHENTICATION);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	AuthErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
