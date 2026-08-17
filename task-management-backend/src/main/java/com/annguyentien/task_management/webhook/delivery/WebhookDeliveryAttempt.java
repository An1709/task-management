package com.annguyentien.task_management.webhook.delivery;

import java.time.Instant;
import java.util.UUID;

record WebhookDeliveryAttempt(
        UUID deliveryLogId,
        Instant claimedAt,
        String webhookUrl,
        String requestPayload
) {
}
