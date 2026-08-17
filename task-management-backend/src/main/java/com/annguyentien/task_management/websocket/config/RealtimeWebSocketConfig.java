package com.annguyentien.task_management.websocket.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;
import com.annguyentien.task_management.websocket.handler.RealtimeWebSocketHandler;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class RealtimeWebSocketConfig implements WebSocketConfigurer {

	private final RealtimeWebSocketHandler realtimeWebSocketHandler;
	private final RefreshTokenCookieProperties refreshTokenCookieProperties;
	private final WebSocketOriginHandshakeInterceptor webSocketOriginHandshakeInterceptor;
	private final WebSocketTicketHandshakeHandler webSocketTicketHandshakeHandler;

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(realtimeWebSocketHandler, RealtimeWebSocketHandler.ENDPOINT)
				.addInterceptors(webSocketOriginHandshakeInterceptor)
				.setHandshakeHandler(webSocketTicketHandshakeHandler)
				.setAllowedOrigins(refreshTokenCookieProperties.getAllowedOrigins().toArray(String[]::new));
	}
}
