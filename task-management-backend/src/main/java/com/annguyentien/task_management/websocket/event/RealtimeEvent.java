package com.annguyentien.task_management.websocket.event;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RealtimeEvent(
		@JsonProperty("event_id")
		UUID eventId,
		@JsonProperty("event_type")
		RealtimeEventType eventType,
		@JsonProperty("project_id")
		UUID projectId,
		@JsonProperty("recipient_id")
		UUID recipientId,
		@JsonProperty("occurred_at")
		Instant occurredAt,
		Object payload
) {
	public static RealtimeEvent projectEvent(RealtimeEventType eventType, UUID projectId, Object payload) {
		return new RealtimeEvent(UUID.randomUUID(), eventType, projectId, null, Instant.now(), payload);
	}

	public static RealtimeEvent recipientEvent(
			RealtimeEventType eventType,
			UUID projectId,
			UUID recipientId,
			Object payload
	) {
		return new RealtimeEvent(UUID.randomUUID(), eventType, projectId, recipientId, Instant.now(), payload);
	}
}
