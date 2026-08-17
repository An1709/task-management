package com.annguyentien.task_management.websocket.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RealtimeSubscriptionRequest(
		@JsonProperty("project_id")
		String projectId
) {
}
