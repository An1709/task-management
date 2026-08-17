package com.annguyentien.task_management.notification.repository;

import com.annguyentien.task_management.notification.entity.Notification;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @EntityGraph(attributePaths = {"relatedProject", "relatedTask", "relatedComment"})
    Page<Notification> findAllByRecipient_IdOrderByCreatedAtDescIdDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"relatedProject", "relatedTask", "relatedComment"})
    Page<Notification> findAllByRecipient_IdAndReadOrderByCreatedAtDescIdDesc(
            UUID recipientId,
            boolean read,
            Pageable pageable
    );

    long countByRecipient_IdAndReadFalse(UUID recipientId);

    boolean existsByRecipient_IdAndTypeAndRelatedTask_Id(UUID recipientId, com.annguyentien.task_management.notification.entity.NotificationType type, UUID taskId);

    boolean existsByRecipient_IdAndTypeAndRelatedProject_IdAndMessage(
            UUID recipientId,
            com.annguyentien.task_management.notification.entity.NotificationType type,
            UUID projectId,
            String message
    );
}
