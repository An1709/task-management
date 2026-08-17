package com.annguyentien.task_management.webhook.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;

public interface WebhookDeliveryLogRepository extends JpaRepository<WebhookDeliveryLog, UUID> {

    @EntityGraph(attributePaths = {"webhookEvent", "webhookSubscription"})
    List<WebhookDeliveryLog> findAllByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAscIdAsc(
            WebhookDeliveryStatus status,
            Instant nextRetryAt
    );

    @EntityGraph(attributePaths = {"webhookEvent", "webhookSubscription"})
    List<WebhookDeliveryLog> findAllByWebhookEvent_IdOrderByCreatedAtAscIdAsc(UUID webhookEventId);

    @EntityGraph(attributePaths = {"webhookEvent", "webhookEvent.project", "webhookSubscription"})
    Optional<WebhookDeliveryLog> findById(UUID webhookDeliveryLogId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select log from WebhookDeliveryLog log
            join fetch log.webhookEvent event
            join fetch event.project
            join fetch log.webhookSubscription
            where log.id = :webhookDeliveryLogId
            """)
    Optional<WebhookDeliveryLog> findByIdForUpdate(@Param("webhookDeliveryLogId") UUID webhookDeliveryLogId);

    boolean existsByWebhookEvent_Id(UUID webhookEventId);

    @Query("""
            select log.id from WebhookDeliveryLog log
            where log.status = :status
              and log.claimedAt is null
              and (log.nextRetryAt is null or log.nextRetryAt <= :now)
            order by log.createdAt asc, log.id asc
            """)
    List<UUID> findEligibleUnclaimedIds(
            @Param("status") WebhookDeliveryStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    @Query("""
            select log.id from WebhookDeliveryLog log
            where log.status = :status
              and log.claimedAt is null
              and log.nextRetryAt is not null
              and log.nextRetryAt <= :now
            order by log.nextRetryAt asc, log.id asc
            """)
    List<UUID> findDueRetryIds(
            @Param("status") WebhookDeliveryStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    @Query("""
            select log.id from WebhookDeliveryLog log
            where log.status = :status
              and log.claimedAt is not null
              and log.claimedAt <= :leaseExpiry
            order by log.claimedAt asc, log.id asc
            """)
    List<UUID> findStaleClaimIds(
            @Param("status") WebhookDeliveryStatus status,
            @Param("leaseExpiry") Instant leaseExpiry,
            Pageable pageable
    );
}
