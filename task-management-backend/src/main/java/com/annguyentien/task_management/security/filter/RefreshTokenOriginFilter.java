package com.annguyentien.task_management.security.filter;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;
import com.annguyentien.task_management.auth.service.RefreshTokenCookieService;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.security.handler.TaskManagementSecurityErrorWriter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Applies CSRF-style Origin validation to auth requests that carry the refresh
 * cookie. Missing cookies are deliberately left to the auth service so they
 * retain the approved refresh-token-invalid response.
 */
@Component
public class RefreshTokenOriginFilter extends OncePerRequestFilter {

	private final RefreshTokenCookieProperties cookieProperties;
	private final RefreshTokenCookieService refreshTokenCookieService;
	private final TaskManagementSecurityErrorWriter errorWriter;

	public RefreshTokenOriginFilter(
			RefreshTokenCookieProperties cookieProperties,
			RefreshTokenCookieService refreshTokenCookieService,
			TaskManagementSecurityErrorWriter errorWriter
	) {
		this.cookieProperties = cookieProperties;
		this.refreshTokenCookieService = refreshTokenCookieService;
		this.errorWriter = errorWriter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !HttpMethod.POST.matches(request.getMethod())
				|| !("/auth/refresh".equals(request.getServletPath()) || "/auth/logout".equals(request.getServletPath()))
				|| !refreshTokenCookieService.hasCookie(request);
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {
		String origin = request.getHeader(HttpHeaders.ORIGIN);
		if (!cookieProperties.getAllowedOrigins().contains(origin)) {
			errorWriter.write(request, response, CommonErrorCode.FORBIDDEN);
			return;
		}
		filterChain.doFilter(request, response);
	}
}
