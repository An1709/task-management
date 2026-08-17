package com.annguyentien.task_management.attachment.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.annguyentien.task_management.common.exception.GlobalExceptionHandler;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.response.ApiErrorResponse;

class AttachmentStorageErrorResponseTest {

	@Test
	void storageUnavailableUsesTheStandardStructuredErrorEnvelope() {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/tasks/task-id/attachments");
		ApiErrorResponse body = new GlobalExceptionHandler()
				.handleTaskManagementException(new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE), request)
				.getBody();

		assertThat(body).isNotNull();
		assertThat(body.success()).isFalse();
		assertThat(body.code()).isEqualTo("STORAGE_UNAVAILABLE");
		assertThat(body.message()).doesNotContain("Minio");
		assertThat(body.path()).isEqualTo("/api/v1/tasks/task-id/attachments");
		assertThat(body.requestId()).startsWith("req_");
	}
}
