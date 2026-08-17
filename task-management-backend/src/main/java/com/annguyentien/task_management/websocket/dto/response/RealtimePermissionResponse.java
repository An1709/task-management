package com.annguyentien.task_management.websocket.dto.response;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RealtimePermissionResponse(
		@JsonProperty("project_id")
		UUID projectId,
		@JsonProperty("can_subscribe")
		boolean canSubscribe
) {
}
