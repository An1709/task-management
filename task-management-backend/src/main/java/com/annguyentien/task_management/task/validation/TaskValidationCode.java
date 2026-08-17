package com.annguyentien.task_management.task.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum TaskValidationCode implements ValidationCode {
	TASK_TITLE_REQUIRED("Task title is required."),
	TASK_DESCRIPTION_INVALID("Task description is invalid."),
	INVALID_TASK_PRIORITY("Task priority must be LOW, MEDIUM, or HIGH."),
	INVALID_FILTER_VALUE("Filter value is invalid."),
	INVALID_SEARCH_KEYWORD("Search keyword is invalid."),
	DUE_DATE_NOT_SUPPORTED("Due date is not supported in the current Task Management baseline."),
	INVALID_TASK_STATUS("Task status must be TODO, IN_PROGRESS, or DONE."),
	TASK_TRANSITION_REJECTION_REASON_REQUIRED("A rejection reason is required."),
	TASK_TRANSITION_REJECTION_REASON_TOO_LONG("Rejection reason must not exceed 500 characters.");

	private final String message;

	TaskValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
