package com.annguyentien.task_management.security.handler;

import java.io.IOException;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.error.ErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementErrorResponseFactory;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class TaskManagementSecurityErrorWriter {

	private final ObjectMapper objectMapper;

	public TaskManagementSecurityErrorWriter(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode errorCode) throws IOException {
		if (response.isCommitted()) {
			return;
		}
		response.setStatus(errorCode.getHttpStatusCode().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(
				response.getOutputStream(),
				TaskManagementErrorResponseFactory.failure(errorCode, List.of(), request.getRequestURI())
		);
	}
}
