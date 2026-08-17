package com.annguyentien.task_management.webhook.event;

import java.util.UUID;

public record WebhookEventQueued(UUID webhookEventId) {
}
