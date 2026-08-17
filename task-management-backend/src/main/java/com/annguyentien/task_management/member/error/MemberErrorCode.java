package com.annguyentien.task_management.member.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum MemberErrorCode implements ErrorCode {
	MEMBER_ALREADY_EXISTS(1022, "This user is already a project member.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	MEMBER_NOT_FOUND(1041, "Project member was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	MemberErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
