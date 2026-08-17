package com.annguyentien.task_management.security.handler;

import java.io.IOException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.error.CommonErrorCode;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class TaskManagementAccessDeniedHandler implements AccessDeniedHandler {

	private final TaskManagementSecurityErrorWriter errorWriter;

	public TaskManagementAccessDeniedHandler(TaskManagementSecurityErrorWriter errorWriter) {
		this.errorWriter = errorWriter;
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
			throws IOException, ServletException {
		errorWriter.write(request, response, CommonErrorCode.FORBIDDEN);
	}
}
