package com.annguyentien.task_management.common.validation;

import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.exception.TaskManagementException;

@Component
public class EmailValidator {

	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);

	public String validateAndNormalize(String email, ValidationCode validationCode) {
		String normalizedEmail = normalize(email);
		if (normalizedEmail == null || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
			throw new TaskManagementException("email", validationCode);
		}
		return normalizedEmail;
	}

	public String normalize(String email) {
		if (email == null) {
			return null;
		}

		String trimmedEmail = email.trim();
		if (trimmedEmail.isEmpty()) {
			return null;
		}
		return trimmedEmail.toLowerCase();
	}
}
