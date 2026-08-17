package com.annguyentien.task_management.webhook.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public record WebhookEventResponse(
        UUID id,
        @JsonProperty("project_id")
        UUID projectId,
        @JsonProperty("event_type")
        String eventType,
        JsonNode payload,
        String status,
        @JsonProperty("created_at")
        Instant createdAt,
        @JsonProperty("processed_at")
        Instant processedAt
) {
}
