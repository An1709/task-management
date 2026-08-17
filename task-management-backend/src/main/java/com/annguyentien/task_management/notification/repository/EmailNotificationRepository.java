package com.annguyentien.task_management.notification.repository;

import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.EmailNotificationStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailNotificationRepository extends JpaRepository<EmailNotification, UUID> {

    @EntityGraph(attributePaths = {"notification", "task"})
    Page<EmailNotification> findAllByRecipient_IdOrderByCreatedAtDescIdDesc(UUID recipientId, Pageable pageable);

    @EntityGraph(attributePaths = {"notification", "task"})
    Page<EmailNotification> findAllByRecipient_IdAndStatusOrderByCreatedAtDescIdDesc(
            UUID recipientId,
            EmailNotificationStatus status,
            Pageable pageable
    );

    Page<EmailNotification> findAllByStatusOrderByCreatedAtAscIdAsc(
            EmailNotificationStatus status,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"recipient"})
    @Query("select email from EmailNotification email where email.id = :emailNotificationId")
    Optional<EmailNotification> findByIdForUpdate(
            @Param("emailNotificationId") UUID emailNotificationId
    );

    @Query("""
            select email.id from EmailNotification email
            where email.status = :status
              and email.claimedAt is null
              and (email.nextRetryAt is null or email.nextRetryAt <= :now)
            order by email.createdAt asc, email.id asc
            """)
    List<UUID> findEligiblePendingIds(
            @Param("status") EmailNotificationStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    @Query("""
            select email.id from EmailNotification email
            where email.status = :status
              and email.claimedAt is null
              and email.nextRetryAt is not null
              and email.nextRetryAt <= :now
            order by email.nextRetryAt asc, email.id asc
            """)
    List<UUID> findDueRetryIds(
            @Param("status") EmailNotificationStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    @Query("""
            select email.id from EmailNotification email
            where email.status = :status
              and email.claimedAt is not null
              and email.claimedAt <= :leaseExpiry
            order by email.claimedAt asc, email.id asc
            """)
    List<UUID> findStaleClaimIds(
            @Param("status") EmailNotificationStatus status,
            @Param("leaseExpiry") Instant leaseExpiry,
            Pageable pageable
    );
}
