package com.annguyentien.task_management.security.filter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.annguyentien.task_management.auth.service.AccessTokenService;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.security.config.SecurityEndpoints;
import com.annguyentien.task_management.security.handler.TaskManagementSecurityErrorWriter;
import com.annguyentien.task_management.security.service.ActiveUserProvider;
import com.annguyentien.task_management.websocket.service.WebSocketTicketService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final AccessTokenService accessTokenService;
	private final ActiveUserProvider activeUserProvider;
	private final WebSocketTicketService webSocketTicketService;
	private final TaskManagementSecurityErrorWriter errorWriter;

	public JwtAuthenticationFilter(
			AccessTokenService accessTokenService,
			ActiveUserProvider activeUserProvider,
			WebSocketTicketService webSocketTicketService,
			TaskManagementSecurityErrorWriter errorWriter
	) {
		this.accessTokenService = accessTokenService;
		this.activeUserProvider = activeUserProvider;
		this.webSocketTicketService = webSocketTicketService;
		this.errorWriter = errorWriter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return CorsUtils.isPreFlightRequest(request) || SecurityEndpoints.isPublicAuthEndpoint(request);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
		String accessToken = extractBearerToken(authorizationHeader);
		if (accessToken == null) {
			UUID ticketUserId = authenticateWebSocketTicket(request);
			if (ticketUserId != null) {
				continueAsAuthenticatedUser(ticketUserId, request, response, filterChain);
				return;
			}
			if (SecurityEndpoints.isRealtimeWebSocketUpgrade(request)) {
				errorWriter.write(request, response, CommonErrorCode.UNAUTHORIZED);
				return;
			}
			filterChain.doFilter(request, response);
			return;
		}

		UUID userId = accessTokenService.validateAccessToken(accessToken).orElse(null);
		if (userId == null || !activeUserProvider.isActive(userId)) {
			errorWriter.write(request, response, CommonErrorCode.UNAUTHORIZED);
			return;
		}

		continueAsAuthenticatedUser(userId, request, response, filterChain);
	}

	private UUID authenticateWebSocketTicket(HttpServletRequest request) {
		if (!SecurityEndpoints.isRealtimeWebSocketUpgrade(request)) {
			return null;
		}
		return webSocketTicketService.authenticateAndConsume(
				extractWebSocketTicket(request.getHeader("Sec-WebSocket-Protocol")),
				request.getHeader(HttpHeaders.ORIGIN)
		).orElse(null);
	}

	private void continueAsAuthenticatedUser(
			UUID userId,
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws IOException, ServletException {
		UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
				userId.toString(),
				null,
				List.of()
		);
		SecurityContextHolder.getContext().setAuthentication(authentication);

		try {
			filterChain.doFilter(request, response);
		}
		finally {
			SecurityContextHolder.clearContext();
		}
	}

	private String extractBearerToken(String authorizationHeader) {
		if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
			return null;
		}
		String token = authorizationHeader.substring("Bearer ".length()).trim();
		return token.isEmpty() ? null : token;
	}

	private String extractWebSocketTicket(String protocolHeader) {
		if (protocolHeader == null || protocolHeader.contains(",")) {
			return null;
		}
		String ticket = protocolHeader.trim();
		return ticket.isEmpty() ? null : ticket;
	}

}
