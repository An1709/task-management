package com.annguyentien.task_management.user.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum UserValidationCode implements ValidationCode {
	FULL_NAME_REQUIRED("Full name is required."),
	FULL_NAME_TOO_LONG("Full name must not exceed 150 characters."),
	AVATAR_URL_INVALID("Avatar URL must be an absolute HTTP or HTTPS URL.");

	private final String message;

	UserValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
