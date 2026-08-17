package com.annguyentien.task_management.notification.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.notification.entity.Notification;
import com.annguyentien.task_management.notification.entity.NotificationType;
import com.fasterxml.jackson.annotation.JsonProperty;

public record NotificationRealtimePayload(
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
	public static NotificationRealtimePayload from(Notification notification) {
		return new NotificationRealtimePayload(
				notification.getId(),
				notification.getRecipient().getId(),
				notification.getType(),
				notification.getTitle(),
				notification.getMessage(),
				notification.getRelatedProject() == null ? null : notification.getRelatedProject().getId(),
				notification.getRelatedTask() == null ? null : notification.getRelatedTask().getId(),
				notification.getRelatedComment() == null ? null : notification.getRelatedComment().getId(),
				notification.isRead(),
				notification.getCreatedAt(),
				notification.getReadAt()
		);
	}
}
