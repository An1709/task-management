package com.annguyentien.task_management.common.exception;

import com.annguyentien.task_management.common.validation.ValidationCode;

public record ErrorDetail(String field, String code, String message) {

	public ErrorDetail(String field, ValidationCode validationCode) {
		this(field, validationCode.getKey(), validationCode.getMessage());
	}
}
