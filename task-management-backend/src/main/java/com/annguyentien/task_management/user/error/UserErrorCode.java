package com.annguyentien.task_management.user.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum UserErrorCode implements ErrorCode {
	EMAIL_ALREADY_EXISTS(1004, "An account with this email already exists.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	USER_NOT_FOUND(1012, "Target user was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	UserErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
