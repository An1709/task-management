package com.annguyentien.task_management.task.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum TaskErrorCode implements ErrorCode {
	ASSIGNEE_NOT_PROJECT_MEMBER(1035, "Every task assignee must be a current active member of the project.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE),
	INVALID_TASK_STATUS_TRANSITION(1039, "Task status transition is not allowed.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE),
	TASK_STATUS_TRANSITION_REQUEST_NOT_FOUND(1049, "Task status transition request was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND),
	TASK_STATUS_TRANSITION_REQUEST_ALREADY_PENDING(1050, "A matching task status transition request is already pending.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	TASK_STATUS_TRANSITION_REQUEST_ALREADY_REVIEWED(1051, "Task status transition request has already been reviewed.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	TASK_STATUS_TRANSITION_REQUEST_STALE(1052, "Task status transition request is stale.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	TASK_VERSION_CONFLICT(1048, "Task has changed since it was loaded.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	TASK_NOT_FOUND(1047, "Task was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	TaskErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
