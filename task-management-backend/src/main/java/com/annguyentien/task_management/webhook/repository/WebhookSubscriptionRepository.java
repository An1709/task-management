package com.annguyentien.task_management.webhook.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.entity.WebhookEventType;
import com.annguyentien.task_management.webhook.entity.WebhookProvider;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscription, UUID> {

    @EntityGraph(attributePaths = {"project", "createdBy"})
    List<WebhookSubscription> findAllByProject_IdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(UUID projectId);

    boolean existsByProject_IdAndEventTypeAndDeletedAtIsNull(UUID projectId, com.annguyentien.task_management.webhook.entity.WebhookEventType eventType);

    boolean existsByProject_IdAndEventTypeAndActiveTrueAndDeletedAtIsNull(UUID projectId, WebhookEventType eventType);

    @EntityGraph(attributePaths = {"project", "createdBy"})
    Optional<WebhookSubscription> findByIdAndDeletedAtIsNull(UUID subscriptionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select subscription from WebhookSubscription subscription
            join fetch subscription.project project
            where subscription.id = :subscriptionId
              and project.id = :projectId
              and subscription.active = true
              and subscription.deletedAt is null
              and project.deletedAt is null
            """)
    Optional<WebhookSubscription> findActiveByIdAndProjectIdForDeliveryUpdate(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("projectId") UUID projectId
    );

    @EntityGraph(attributePaths = {"project", "createdBy"})
    List<WebhookSubscription> findAllByProject_IdAndEventTypeAndActiveTrueAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(
            UUID projectId,
            WebhookEventType eventType
    );

    boolean existsByProject_IdAndProviderAndEventTypeAndDeletedAtIsNull(
            UUID projectId,
            WebhookProvider provider,
            WebhookEventType eventType
    );

    boolean existsByProject_IdAndProviderAndEventTypeAndDeletedAtIsNullAndIdNot(
            UUID projectId,
            WebhookProvider provider,
            WebhookEventType eventType,
            UUID subscriptionId
    );

    @Modifying(flushAutomatically = true)
    @Query("""
            update WebhookSubscription subscription
            set subscription.active = false,
                subscription.deletedAt = :deletedAt,
                subscription.updatedAt = :deletedAt
            where subscription.project.id = :projectId
              and subscription.deletedAt is null
            """)
    int disableAndSoftDeleteActiveByProjectId(
            @Param("projectId") UUID projectId,
            @Param("deletedAt") Instant deletedAt
    );
}
