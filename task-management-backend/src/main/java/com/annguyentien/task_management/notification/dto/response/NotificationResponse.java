package com.annguyentien.task_management.notification.dto.response;

import com.annguyentien.task_management.notification.entity.NotificationType;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        @JsonProperty("recipient_id")
        UUID recipientId,
        NotificationType type,
        String title,
        String message,
        @JsonProperty("related_project_id")
        UUID relatedProjectId,
        @JsonProperty("related_task_id")
        UUID relatedTaskId,
		@JsonProperty("related_comment_id")
		UUID relatedCommentId,
        @JsonProperty("is_read")
        boolean read,
        @JsonProperty("created_at")
        Instant createdAt,
        @JsonProperty("read_at")
        Instant readAt
) {
}
