package com.annguyentien.task_management.security.filter;

import java.io.IOException;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.security.config.SecurityEndpoints;
import com.annguyentien.task_management.security.handler.TaskManagementSecurityErrorWriter;
import com.annguyentien.task_management.security.service.UserTokenBucketRateLimiter;
import com.annguyentien.task_management.security.service.UserTokenBucketRateLimiter.RateLimitDecision;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class AuthenticatedUserRateLimitFilter extends OncePerRequestFilter {

	private final UserTokenBucketRateLimiter rateLimiter;
	private final TaskManagementSecurityErrorWriter errorWriter;

	public AuthenticatedUserRateLimitFilter(
			UserTokenBucketRateLimiter rateLimiter,
			TaskManagementSecurityErrorWriter errorWriter
	) {
		this.rateLimiter = rateLimiter;
		this.errorWriter = errorWriter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return CorsUtils.isPreFlightRequest(request)
				|| SecurityEndpoints.isPublicAuthEndpoint(request)
				|| SecurityEndpoints.ERROR_ENDPOINT.equals(request.getServletPath())
				|| SecurityEndpoints.isRealtimeWebSocketUpgrade(request);
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {
		UUID userId = authenticatedUserId();
		if (userId == null) {
			filterChain.doFilter(request, response);
			return;
		}

		RateLimitDecision decision = rateLimiter.tryAcquire(userId);
		if (decision.allowed()) {
			filterChain.doFilter(request, response);
			return;
		}

		response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(decision.retryAfterSeconds()));
		errorWriter.write(request, response, CommonErrorCode.RATE_LIMITED);
	}

	private UUID authenticatedUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			return null;
		}
		try {
			return UUID.fromString(authentication.getName());
		}
		catch (IllegalArgumentException exception) {
			return null;
		}
	}
}
