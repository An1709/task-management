package com.annguyentien.task_management.auth.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum AuthValidationCode implements ValidationCode {
	EMAIL_INVALID("Email is required and must be a valid email address."),
	PASSWORD_TOO_SHORT("Password must be at least 8 characters long."),
	PASSWORD_TOO_LONG("Password must not exceed 72 bytes.");

	private final String message;

	AuthValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
