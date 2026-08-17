package com.annguyentien.task_management.notification.dto.response;

import com.annguyentien.task_management.notification.entity.EmailNotificationStatus;
import com.annguyentien.task_management.notification.entity.NotificationType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public record EmailNotificationResponse(
        UUID id,
        @JsonProperty("recipient_id")
        UUID recipientId,
        @JsonProperty("notification_id")
        UUID notificationId,
        @JsonProperty("task_id")
        UUID taskId,
        NotificationType type,
        String subject,
        String content,
        EmailNotificationStatus status,
        @JsonProperty("error_message")
        String errorMessage,
        @JsonProperty("sent_at")
        Instant sentAt,
        @JsonProperty("created_at")
        Instant createdAt,
        @JsonProperty("updated_at")
        Instant updatedAt
) {
}
