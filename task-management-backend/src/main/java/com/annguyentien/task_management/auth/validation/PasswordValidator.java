package com.annguyentien.task_management.auth.validation;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.exception.TaskManagementException;

@Component
public class PasswordValidator {

	private static final int MIN_PASSWORD_LENGTH = 8;
	private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

	public void validate(String field, String password) {
		if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
			throw new TaskManagementException(field, AuthValidationCode.PASSWORD_TOO_SHORT);
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
			throw new TaskManagementException(field, AuthValidationCode.PASSWORD_TOO_LONG);
		}
	}
}
