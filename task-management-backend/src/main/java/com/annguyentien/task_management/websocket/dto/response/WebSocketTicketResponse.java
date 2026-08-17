package com.annguyentien.task_management.websocket.dto.response;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WebSocketTicketResponse(
		String ticket,
		@JsonProperty("expires_at")
		Instant expiresAt
) {
}
