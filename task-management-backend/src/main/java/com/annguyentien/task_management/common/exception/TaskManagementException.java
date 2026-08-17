package com.annguyentien.task_management.common.exception;

import java.util.List;
import java.util.Map;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.error.ErrorCode;
import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public class TaskManagementException extends RuntimeException {

	private final ErrorCode errorCode;
	private final List<ErrorDetail> details;
	private final Map<String, Object> responseDetails;

	public TaskManagementException(ErrorCode errorCode) {
		this(errorCode, List.of(), Map.of());
	}

	public TaskManagementException(ErrorCode errorCode, List<ErrorDetail> details) {
		this(errorCode, details, Map.of());
	}

	public TaskManagementException(ErrorCode errorCode, ErrorResponseDetails responseDetails) {
		this(errorCode, List.of(), responseDetails.toResponseDetails());
	}

	public TaskManagementException(String field, ValidationCode validationCode) {
		this(CommonErrorCode.VALIDATION_ERROR, List.of(new ErrorDetail(field, validationCode)), Map.of());
	}

	private TaskManagementException(ErrorCode errorCode, List<ErrorDetail> details, Map<String, Object> responseDetails) {
		super(errorCode.getMessage());
		this.errorCode = errorCode;
		this.details = List.copyOf(details);
		this.responseDetails = Map.copyOf(responseDetails);
	}
}
