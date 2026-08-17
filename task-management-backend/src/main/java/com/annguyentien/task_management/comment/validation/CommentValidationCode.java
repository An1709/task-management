package com.annguyentien.task_management.comment.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum CommentValidationCode implements ValidationCode {
	COMMENT_CONTENT_REQUIRED("Comment content is required."),
	COMMENT_CONTENT_TOO_LONG("Comment content must not exceed 5,000 characters."),
	COMMENT_PARENT_IMMUTABLE("parent_comment_id cannot be changed.");

	private final String message;

	CommentValidationCode(String message) {
		this.message = message;
	}

	@Override
	public String getKey() {
		return name();
	}
}
