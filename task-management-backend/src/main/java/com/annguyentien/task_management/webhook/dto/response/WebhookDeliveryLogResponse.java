package com.annguyentien.task_management.webhook.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public record WebhookDeliveryLogResponse(
        UUID id,
        @JsonProperty("webhook_event_id")
        UUID webhookEventId,
        @JsonProperty("webhook_subscription_id")
        UUID webhookSubscriptionId,
        @JsonProperty("request_payload")
        JsonNode requestPayload,
        @JsonProperty("response_status")
        Integer responseStatus,
        @JsonProperty("response_body")
        String responseBody,
        String status,
        @JsonProperty("error_message")
        String errorMessage,
        @JsonProperty("attempt_count")
        int attemptCount,
        @JsonProperty("next_retry_at")
        Instant nextRetryAt,
        @JsonProperty("delivered_at")
        Instant deliveredAt,
        @JsonProperty("created_at")
        Instant createdAt
) {
}
