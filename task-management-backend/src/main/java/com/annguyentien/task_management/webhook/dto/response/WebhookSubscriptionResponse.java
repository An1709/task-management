package com.annguyentien.task_management.webhook.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WebhookSubscriptionResponse(
        UUID id,
        @JsonProperty("project_id")
        UUID projectId,
        String provider,
        @JsonProperty("webhook_url")
        String webhookUrl,
        @JsonProperty("event_type")
        String eventType,
        @JsonProperty("is_active")
        boolean isActive,
        @JsonProperty("created_by")
        UUID createdBy,
        @JsonProperty("created_at")
        Instant createdAt,
        @JsonProperty("updated_at")
        Instant updatedAt
) {
}
