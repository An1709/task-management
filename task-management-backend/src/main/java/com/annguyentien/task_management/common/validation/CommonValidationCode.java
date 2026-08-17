package com.annguyentien.task_management.common.validation;

import lombok.Getter;

@Getter
public enum CommonValidationCode implements ValidationCode {
	INVALID_PAGINATION("Pagination parameters are invalid."),
	INVALID_ID_FORMAT("Resource identifier format is invalid.");

	private final String message;

	CommonValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
