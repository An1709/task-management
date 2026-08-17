package com.annguyentien.task_management.project.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum ProjectErrorCode implements ErrorCode {
	PROJECT_NOT_FOUND(1040, "Project was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND),
	OWNER_TRANSFER_REQUIRED(1042, "Transfer project ownership first.", HttpStatus.CONFLICT, ErrorCategory.BUSINESS_RULE),
	TARGET_NOT_PROJECT_MEMBER(1043, "New owner must be an active project member.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE),
	CONCURRENT_MODIFICATION(1044, "Project ownership changed concurrently. Please retry.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	ProjectErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
