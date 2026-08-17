package com.annguyentien.task_management.admin.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum AdminErrorCode implements ErrorCode {
	ROOT_ADMIN_PROTECTED(1300, "The root administrator account is protected.", HttpStatus.CONFLICT, ErrorCategory.BUSINESS_RULE),
	ROOT_ADMIN_ALREADY_EXISTS(1301, "A root administrator account already exists.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
	LAST_ACTIVE_ADMIN_REQUIRED(1302, "At least one active administrator is required.", HttpStatus.CONFLICT, ErrorCategory.BUSINESS_RULE),
	CANNOT_MODIFY_OWN_ADMIN_STATUS(1303, "Administrators cannot remove their own administrative access.", HttpStatus.CONFLICT, ErrorCategory.BUSINESS_RULE),
	ADMIN_ACCOUNT_REQUIRED(1304, "This operation requires the root administrator account.", HttpStatus.CONFLICT, ErrorCategory.BUSINESS_RULE);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	AdminErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
