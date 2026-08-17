package com.annguyentien.task_management.notification.delivery;

import com.annguyentien.task_management.notification.config.EmailDeliveryProperties;
import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.EmailNotificationStatus;
import com.annguyentien.task_management.notification.repository.EmailNotificationRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailDeliveryClaimService {

    private final EmailNotificationRepository emailNotificationRepository;
    private final EmailDeliveryProperties properties;

    @Transactional(readOnly = true)
    public List<UUID> findEligiblePendingIds(int batchSize) {
        return emailNotificationRepository.findEligiblePendingIds(
                EmailNotificationStatus.PENDING,
                Instant.now(),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findDueRetryIds(int batchSize) {
        return emailNotificationRepository.findDueRetryIds(
                EmailNotificationStatus.FAILED,
                Instant.now(),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findStaleClaimIds(int batchSize) {
        return emailNotificationRepository.findStaleClaimIds(
                EmailNotificationStatus.PENDING,
                Instant.now().minus(properties.getClaimLease()),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<EmailDeliveryAttempt> claim(UUID emailNotificationId) {
        EmailNotification email = emailNotificationRepository.findByIdForUpdate(emailNotificationId).orElse(null);
        if (email == null
                || email.getStatus() != EmailNotificationStatus.PENDING
                || email.getClaimedAt() != null
                || (email.getNextRetryAt() != null && email.getNextRetryAt().isAfter(Instant.now()))) {
            return Optional.empty();
        }
        if (email.getAttemptCount() >= properties.getMaxAttempts()) {
            markTerminal(email, "Maximum email delivery attempts reached.");
            return Optional.empty();
        }
        if (!isEligibleRecipient(email)) {
            markTerminal(email, recipientFailureMessage(email));
            return Optional.empty();
        }

        Instant claimedAt = Instant.now();
        email.setClaimedAt(claimedAt);
        email.setAttemptCount(email.getAttemptCount() + 1);
        email.setErrorMessage(null);
        return Optional.of(toAttempt(email, claimedAt));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<EmailDeliveryAttempt> confirmSendEligibility(EmailDeliveryAttempt attempt) {
        EmailNotification email = emailNotificationRepository
                .findByIdForUpdate(attempt.emailNotificationId())
                .orElse(null);
        if (email == null
                || email.getStatus() != EmailNotificationStatus.PENDING
                || !attempt.claimedAt().equals(email.getClaimedAt())) {
            return Optional.empty();
        }
        if (!isEligibleRecipient(email)) {
            markTerminal(email, recipientFailureMessage(email));
            return Optional.empty();
        }
        return Optional.of(toAttempt(email, attempt.claimedAt()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recoverStaleClaim(UUID emailNotificationId) {
        EmailNotification email = emailNotificationRepository.findByIdForUpdate(emailNotificationId).orElse(null);
        if (email == null
                || email.getStatus() != EmailNotificationStatus.PENDING
                || email.getClaimedAt() == null
                || email.getClaimedAt().isAfter(Instant.now().minus(properties.getClaimLease()))) {
            return;
        }
        if (email.getAttemptCount() >= properties.getMaxAttempts()) {
            markTerminal(email, "Maximum email delivery attempts reached.");
            return;
        }
        email.setClaimedAt(null);
        email.setNextRetryAt(null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void requeueDueRetry(UUID emailNotificationId) {
        EmailNotification email = emailNotificationRepository.findByIdForUpdate(emailNotificationId).orElse(null);
        if (email == null
                || email.getStatus() != EmailNotificationStatus.FAILED
                || email.getClaimedAt() != null
                || email.getNextRetryAt() == null
                || email.getNextRetryAt().isAfter(Instant.now())) {
            return;
        }
        if (email.getAttemptCount() >= properties.getMaxAttempts()) {
            markTerminal(email, "Maximum email delivery attempts reached.");
            return;
        }
        if (!isEligibleRecipient(email)) {
            markTerminal(email, recipientFailureMessage(email));
            return;
        }
        email.setStatus(EmailNotificationStatus.PENDING);
        email.setErrorMessage(null);
        email.setSentAt(null);
        email.setNextRetryAt(null);
        email.setClaimedAt(null);
    }

    private EmailDeliveryAttempt toAttempt(EmailNotification email, Instant claimedAt) {
        return new EmailDeliveryAttempt(
                email.getId(),
                claimedAt,
                email.getRecipient().getEmail(),
                email.getSubject(),
                email.getContent()
        );
    }

    private boolean isEligibleRecipient(EmailNotification email) {
        return email.getRecipient().isActive() && isValidAddress(email.getRecipient().getEmail());
    }

    private String recipientFailureMessage(EmailNotification email) {
        return email.getRecipient().isActive()
                ? "Recipient email address is invalid."
                : "Recipient is no longer active.";
    }

    private boolean isValidAddress(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            InternetAddress address = new InternetAddress(value, true);
            address.validate();
            return value.equalsIgnoreCase(address.getAddress());
        }
        catch (AddressException exception) {
            return false;
        }
    }

    private void markTerminal(EmailNotification email, String message) {
        email.setStatus(EmailNotificationStatus.FAILED);
        email.setErrorMessage(message);
        email.setSentAt(null);
        email.setNextRetryAt(null);
        email.setClaimedAt(null);
    }
}
