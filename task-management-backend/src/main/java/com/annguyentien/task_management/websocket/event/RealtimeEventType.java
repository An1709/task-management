package com.annguyentien.task_management.websocket.event;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RealtimeEventType {

	TASK_STATUS_CHANGED("task.status_changed"),
	COMMENT_CREATED("comment.created"),
	NOTIFICATION_CREATED("notification.created");

	private final String eventName;

	RealtimeEventType(String eventName) {
		this.eventName = eventName;
	}

	@JsonValue
	public String eventName() {
		return eventName;
	}
}
