package com.annguyentien.task_management.project.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum ProjectValidationCode implements ValidationCode {
	PROJECT_NAME_REQUIRED("Project name is required."),
	PROJECT_DESCRIPTION_INVALID("Project description is invalid."),
	INVALID_SEARCH_KEYWORD("Search keyword is invalid."),
	NEW_OWNER_ID_REQUIRED("new_owner_id is required."),
	OWNER_TRANSFER_TO_SELF_NOT_ALLOWED("New owner must be different from the current Owner.");

	private final String message;

	ProjectValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
