package com.annguyentien.task_management.webhook.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CreateWebhookSubscriptionRequest(
        String provider,
        @JsonProperty("webhook_url")
        String webhookUrl,
        @JsonProperty("event_type")
        String eventType,
        @JsonProperty("is_active")
        Boolean isActive,
        @JsonProperty("secret_token")
        String secretToken
) {
}
