package com.annguyentien.task_management.notification.mapper;

import com.annguyentien.task_management.notification.dto.response.EmailNotificationResponse;
import com.annguyentien.task_management.notification.dto.response.NotificationResponse;
import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.Notification;
import org.springframework.stereotype.Component;

@Component
public class NotificationMapper {

    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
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

    public EmailNotificationResponse toResponse(EmailNotification emailNotification) {
        return new EmailNotificationResponse(
                emailNotification.getId(),
                emailNotification.getRecipient().getId(),
                emailNotification.getNotification() == null ? null : emailNotification.getNotification().getId(),
                emailNotification.getTask() == null ? null : emailNotification.getTask().getId(),
                emailNotification.getType(),
                emailNotification.getSubject(),
                emailNotification.getContent(),
                emailNotification.getStatus(),
                emailNotification.getErrorMessage(),
                emailNotification.getSentAt(),
                emailNotification.getCreatedAt(),
                emailNotification.getUpdatedAt()
        );
    }
}
