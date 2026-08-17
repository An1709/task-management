package com.annguyentien.task_management.webhook.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEventType;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, UUID> {

    @EntityGraph(attributePaths = "project")
    List<WebhookEvent> findAllByStatusOrderByCreatedAtAscIdAsc(WebhookEventStatus status);

    @EntityGraph(attributePaths = "project")
    List<WebhookEvent> findAllByProject_IdOrderByCreatedAtDescIdDesc(UUID projectId);

    @EntityGraph(attributePaths = "project")
    @Query("""
            select event from WebhookEvent event
            where event.project.id = :projectId
              and (:eventType is null or event.eventType = :eventType)
              and (:status is null or event.status = :status)
            order by event.createdAt desc, event.id desc
            """)
    Page<WebhookEvent> findHistory(
            @Param("projectId") UUID projectId,
            @Param("eventType") WebhookEventType eventType,
            @Param("status") WebhookEventStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "project")
    Optional<WebhookEvent> findById(UUID webhookEventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select event from WebhookEvent event
            join fetch event.project
            where event.id = :webhookEventId
            """)
    Optional<WebhookEvent> findByIdForUpdate(@Param("webhookEventId") UUID webhookEventId);

    @Query("""
            select event.id from WebhookEvent event
            where event.status = :status
              and not exists (
                  select 1 from WebhookDeliveryLog log
                  where log.webhookEvent.id = event.id
              )
            order by event.createdAt asc, event.id asc
            """)
    List<UUID> findPendingIdsWithoutDeliveryLogs(
            @Param("status") WebhookEventStatus status,
            Pageable pageable
    );
}
