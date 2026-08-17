package com.annguyentien.task_management.websocket.handler;

import java.io.IOException;
import java.security.Principal;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementErrorResponseFactory;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.websocket.dto.request.RealtimeSubscriptionRequest;
import com.annguyentien.task_management.websocket.dto.response.RealtimeSubscriptionResponse;
import com.annguyentien.task_management.websocket.service.RealtimeService;
import com.annguyentien.task_management.websocket.service.RealtimeSessionRegistry;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RealtimeWebSocketHandler extends TextWebSocketHandler {

	public static final String ENDPOINT = "/ws/taskflow";

	private final ObjectMapper objectMapper;
	private final RealtimeService realtimeService;
	private final RealtimeSessionRegistry realtimeSessionRegistry;

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
		try {
			RealtimeSubscriptionRequest request = readSubscriptionRequest(message);
			UUID currentUserId = getCurrentUserId(session);
			RealtimeSubscriptionResponse response = realtimeService.subscribe(
					currentUserId,
					request.projectId()
			);
			realtimeSessionRegistry.register(response.projectId(), currentUserId, session);
			try {
				send(session, ApiResponse.success("Realtime subscription accepted.", response));
			}
			catch (IOException exception) {
				realtimeSessionRegistry.unregister(session);
				throw exception;
			}
		}
		catch (TaskManagementException exception) {
			realtimeSessionRegistry.unregister(session);
			send(session, TaskManagementErrorResponseFactory.failure(
					exception.getErrorCode(),
					exception.getDetails(),
					exception.getResponseDetails(),
					ENDPOINT
			));
			session.close(CloseStatus.POLICY_VIOLATION);
		}
		catch (RuntimeException exception) {
			realtimeSessionRegistry.unregister(session);
			send(session, TaskManagementErrorResponseFactory.failure(
					CommonErrorCode.INTERNAL_SERVER_ERROR,
					java.util.List.of(),
					ENDPOINT
			));
			session.close(CloseStatus.SERVER_ERROR);
		}
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
		realtimeSessionRegistry.unregister(session);
		if (session.isOpen()) {
			session.close(CloseStatus.SERVER_ERROR);
		}
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		realtimeSessionRegistry.unregister(session);
	}

	private RealtimeSubscriptionRequest readSubscriptionRequest(TextMessage message) {
		try {
			RealtimeSubscriptionRequest request = objectMapper.readValue(
					message.getPayload(),
					RealtimeSubscriptionRequest.class
			);
			if (request == null) {
				throw new TaskManagementException("project_id", CommonValidationCode.INVALID_ID_FORMAT);
			}
			return request;
		}
		catch (JsonProcessingException exception) {
			throw new TaskManagementException("project_id", CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private UUID getCurrentUserId(WebSocketSession session) {
		Principal principal = session.getPrincipal();
		if (principal == null) {
			throw new TaskManagementException(CommonErrorCode.UNAUTHORIZED);
		}
		try {
			return UUID.fromString(principal.getName());
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException(CommonErrorCode.UNAUTHORIZED);
		}
	}

	private void send(WebSocketSession session, Object response) throws IOException {
		session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
	}
}
