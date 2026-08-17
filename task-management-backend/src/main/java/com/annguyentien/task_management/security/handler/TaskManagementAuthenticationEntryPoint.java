package com.annguyentien.task_management.security.handler;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.error.CommonErrorCode;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class TaskManagementAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final TaskManagementSecurityErrorWriter errorWriter;

	public TaskManagementAuthenticationEntryPoint(TaskManagementSecurityErrorWriter errorWriter) {
		this.errorWriter = errorWriter;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
			throws IOException, ServletException {
		errorWriter.write(request, response, CommonErrorCode.UNAUTHORIZED);
	}
}
