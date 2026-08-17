package com.annguyentien.task_management.webhook.event;

import java.util.UUID;

public record WebhookDeliveryTerminalFailure(UUID webhookDeliveryLogId) {
}
