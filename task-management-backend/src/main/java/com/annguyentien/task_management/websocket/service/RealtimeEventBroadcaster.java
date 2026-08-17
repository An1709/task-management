package com.annguyentien.task_management.websocket.service;

import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.annguyentien.task_management.websocket.event.RealtimeEvent;
import com.annguyentien.task_management.websocket.event.RealtimeEventType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RealtimeEventBroadcaster {

	private final ObjectMapper objectMapper;
	private final RealtimeService realtimeService;
	private final RealtimeSessionRegistry realtimeSessionRegistry;

	public void broadcast(RealtimeEvent event) {
		String message = serialize(event);
		if (event.eventType() == RealtimeEventType.NOTIFICATION_CREATED) {
			if (event.recipientId() != null) {
				realtimeSessionRegistry.sendToUser(event.recipientId(), message);
			}
			return;
		}
		if (event.projectId() == null) {
			return;
		}

		Set<UUID> registeredUserIds = realtimeSessionRegistry.registeredUserIds(event.projectId());
		if (registeredUserIds.isEmpty()) {
			return;
		}
		Set<UUID> authorizedUserIds = realtimeService.authorizedSubscriberIds(
				event.projectId(),
				registeredUserIds
		);
		realtimeSessionRegistry.sendToProject(event.projectId(), authorizedUserIds, message);
	}

	private String serialize(RealtimeEvent event) {
		try {
			return objectMapper.writeValueAsString(event);
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Realtime event serialization failed.", exception);
		}
	}
}
