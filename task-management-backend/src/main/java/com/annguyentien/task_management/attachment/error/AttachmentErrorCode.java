package com.annguyentien.task_management.attachment.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum AttachmentErrorCode implements ErrorCode {
	FILE_REQUIRED(1850, "A file must be selected.", HttpStatus.BAD_REQUEST, ErrorCategory.VALIDATION),
	FILE_SIZE_EXCEEDED(1851, "File size must not exceed 10MB.", HttpStatus.BAD_REQUEST, ErrorCategory.VALIDATION),
	FILE_TYPE_NOT_ALLOWED(1852, "File type is not allowed.", HttpStatus.BAD_REQUEST, ErrorCategory.VALIDATION),
	ATTACHMENT_LIMIT_EXCEEDED(1853, "A Task can have at most 5 active attachments.", HttpStatus.BAD_REQUEST, ErrorCategory.BUSINESS_RULE),
	STORAGE_DELETE_FAILED(1854, "Attachment file could not be deleted from storage.", HttpStatus.INTERNAL_SERVER_ERROR, ErrorCategory.SERVER),
	STORAGE_UNAVAILABLE(1855, "Attachment storage is temporarily unavailable. Please try again later.", HttpStatus.SERVICE_UNAVAILABLE, ErrorCategory.SERVER);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	AttachmentErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
