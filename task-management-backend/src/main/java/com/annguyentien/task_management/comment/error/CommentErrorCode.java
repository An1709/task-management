package com.annguyentien.task_management.comment.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum CommentErrorCode implements ErrorCode {
	COMMENT_NOT_FOUND(1800, "Comment was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND),
	COMMENT_PARENT_NOT_FOUND(1801, "Parent Comment was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND),
	COMMENT_REPLY_DEPTH_EXCEEDED(1802, "Comment replies cannot be nested beyond one reply level.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE),
	COMMENT_PARENT_TASK_MISMATCH(1803, "Parent Comment belongs to a different Task.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE),
	COMMENT_MENTION_NOT_PROJECT_MEMBER(1804, "Mentioned User must be an active Project member.", HttpStatus.UNPROCESSABLE_ENTITY, ErrorCategory.BUSINESS_RULE);

	private final int code;
	private final String message;
	private final HttpStatusCode httpStatusCode;
	private final ErrorCategory category;

	CommentErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
