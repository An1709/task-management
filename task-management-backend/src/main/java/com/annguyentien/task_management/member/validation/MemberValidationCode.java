package com.annguyentien.task_management.member.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum MemberValidationCode implements ValidationCode {
	INVALID_PROJECT_ROLE("Project member role must be EDITOR or VIEWER for this operation.");

	private final String message;

	MemberValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
