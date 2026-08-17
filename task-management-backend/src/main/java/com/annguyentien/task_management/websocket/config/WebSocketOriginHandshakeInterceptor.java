package com.annguyentien.task_management.websocket.config;

import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WebSocketOriginHandshakeInterceptor implements HandshakeInterceptor {

	private final RefreshTokenCookieProperties refreshTokenCookieProperties;

	@Override
	public boolean beforeHandshake(
			ServerHttpRequest request,
			ServerHttpResponse response,
			WebSocketHandler wsHandler,
			java.util.Map<String, Object> attributes
	) {
		String origin = request.getHeaders().getFirst(HttpHeaders.ORIGIN);
		return origin != null && refreshTokenCookieProperties.getAllowedOrigins().contains(origin);
	}

	@Override
	public void afterHandshake(
			ServerHttpRequest request,
			ServerHttpResponse response,
			WebSocketHandler wsHandler,
			Exception exception
	) {
		// Origin validation occurs before the upgrade response is created.
	}
}
