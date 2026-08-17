package com.annguyentien.task_management.websocket.dto.response;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RealtimeSubscriptionResponse(
		@JsonProperty("project_id")
		UUID projectId,
		String subscription
) {
}
