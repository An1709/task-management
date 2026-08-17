package com.annguyentien.task_management.notification.delivery;

import java.time.Instant;
import java.util.UUID;

public record EmailDeliveryAttempt(
        UUID emailNotificationId,
        Instant claimedAt,
        String recipientEmail,
        String subject,
        String content
) {
}
