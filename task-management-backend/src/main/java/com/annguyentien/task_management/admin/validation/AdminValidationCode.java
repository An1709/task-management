package com.annguyentien.task_management.admin.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum AdminValidationCode implements ValidationCode {
	EMAIL_REQUIRED("Email is required."),
	INVALID_SYSTEM_ROLE("System role must be USER or ADMIN."),
	INVALID_FILTER_VALUE("Filter or sorting value is invalid.");

	private final String message;

	AdminValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
