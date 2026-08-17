package com.annguyentien.task_management.common.exception;

import java.util.List;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.annguyentien.task_management.attachment.error.AttachmentErrorCode;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.error.ErrorCode;
import com.annguyentien.task_management.common.response.ApiErrorResponse;
import com.annguyentien.task_management.member.error.MemberErrorCode;
import com.annguyentien.task_management.project.error.ProjectErrorCode;

import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.user.error.UserErrorCode;

import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PessimisticLockException;
import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(TaskManagementException.class)
	public ResponseEntity<ApiErrorResponse> handleTaskManagementException(TaskManagementException exception, HttpServletRequest request) {
		return ResponseEntity.status(exception.getErrorCode().getHttpStatusCode())
				.body(TaskManagementErrorResponseFactory.failure(
						exception.getErrorCode(),
						exception.getDetails(),
						exception.getResponseDetails(),
						request.getRequestURI()
				));
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException exception, HttpServletRequest request) {
		if (isConstraintViolation(exception, "uk_users_email")) {
			return buildErrorResponse(UserErrorCode.EMAIL_ALREADY_EXISTS, List.of(), request);
		}
		if (isConstraintViolation(exception, "uk_project_members_project_user")) {
			return buildErrorResponse(MemberErrorCode.MEMBER_ALREADY_EXISTS, List.of(), request);
		}
		if (isConstraintViolation(exception, "uk_task_watchers_task_user")) {
			return buildErrorResponse(CommonErrorCode.CONFLICT, List.of(), request);
		}
		if (isConstraintViolation(exception, "ux_task_status_transition_requests_pending_requester_target")) {
			return buildErrorResponse(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_ALREADY_PENDING, List.of(), request);
		}
		if (isConstraintViolation(exception, "ux_project_members_one_owner")) {
			return buildErrorResponse(ProjectErrorCode.CONCURRENT_MODIFICATION, List.of(), request);
		}
		return buildErrorResponse(CommonErrorCode.INTERNAL_SERVER_ERROR, List.of(), request);
	}

	@ExceptionHandler({
			ConcurrencyFailureException.class,
			LockTimeoutException.class,
			OptimisticLockException.class,
			PessimisticLockException.class
	})
	public ResponseEntity<ApiErrorResponse> handleConcurrentModificationException(
			RuntimeException exception,
			HttpServletRequest request
	) {
		return buildErrorResponse(ProjectErrorCode.CONCURRENT_MODIFICATION, List.of(), request);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ApiErrorResponse> handleAccessDeniedException(AccessDeniedException exception, HttpServletRequest request) {
		return buildErrorResponse(CommonErrorCode.FORBIDDEN, List.of(), request);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiErrorResponse> handleHttpMessageNotReadableException(
			HttpMessageNotReadableException exception,
			HttpServletRequest request
	) {
		return buildErrorResponse(CommonErrorCode.VALIDATION_ERROR, List.of(), request);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiErrorResponse> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException exception,
			HttpServletRequest request
	) {
		return buildErrorResponse(AttachmentErrorCode.FILE_SIZE_EXCEEDED, List.of(), request);
	}

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ApiErrorResponse> handleRuntimeException(RuntimeException exception, HttpServletRequest request) {
		return buildErrorResponse(CommonErrorCode.INTERNAL_SERVER_ERROR, List.of(), request);
	}

	private ResponseEntity<ApiErrorResponse> buildErrorResponse(ErrorCode errorCode, List<ErrorDetail> details, HttpServletRequest request) {
		return ResponseEntity.status(errorCode.getHttpStatusCode())
				.body(TaskManagementErrorResponseFactory.failure(errorCode, details, request.getRequestURI()));
	}

	private boolean isConstraintViolation(DataIntegrityViolationException exception, String constraintName) {
		Throwable cause = exception;
		while (cause != null) {
			if (cause instanceof ConstraintViolationException constraintViolation
					&& constraintName.equalsIgnoreCase(constraintViolation.getConstraintName())) {
				return true;
			}
			cause = cause.getCause();
		}
		return false;
	}
}
