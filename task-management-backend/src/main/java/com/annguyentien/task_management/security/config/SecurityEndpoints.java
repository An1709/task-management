package com.annguyentien.task_management.security.config;

import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

import jakarta.servlet.http.HttpServletRequest;

public final class SecurityEndpoints {

	public static final String ERROR_ENDPOINT = "/error";
	public static final String REALTIME_WEBSOCKET_ENDPOINT = "/ws/taskflow";

	public static final String[] PUBLIC_AUTH_POST_ENDPOINTS = {
			"/auth/register",
			"/auth/login",
			"/auth/refresh",
			"/auth/logout"
	};

	private static final Set<String> PUBLIC_AUTH_POST_ENDPOINT_SET = Set.of(PUBLIC_AUTH_POST_ENDPOINTS);

	private SecurityEndpoints() {
	}

	public static boolean isPublicAuthEndpoint(HttpServletRequest request) {
		return HttpMethod.POST.matches(request.getMethod())
				&& PUBLIC_AUTH_POST_ENDPOINT_SET.contains(request.getServletPath());
	}

	public static boolean isRealtimeWebSocketUpgrade(HttpServletRequest request) {
		return REALTIME_WEBSOCKET_ENDPOINT.equals(request.getServletPath())
				&& "websocket".equalsIgnoreCase(request.getHeader(HttpHeaders.UPGRADE));
	}
}
