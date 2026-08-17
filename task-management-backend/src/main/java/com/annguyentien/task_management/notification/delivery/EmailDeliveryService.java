package com.annguyentien.task_management.notification.delivery;

import com.annguyentien.task_management.notification.config.EmailDeliveryProperties;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailDeliveryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailDeliveryService.class);

    private final EmailDeliveryClaimService emailDeliveryClaimService;
    private final EmailDeliveryResultService emailDeliveryResultService;
    private final SmtpEmailSender smtpEmailSender;
    private final EmailDeliveryProperties properties;

    public void processBatch() {
        int batchSize = properties.getWorkerBatchSize();
        emailDeliveryClaimService.findStaleClaimIds(batchSize).forEach(this::recoverStaleClaim);
        emailDeliveryClaimService.findDueRetryIds(batchSize).forEach(this::requeueDueRetry);
        emailDeliveryClaimService.findEligiblePendingIds(batchSize).forEach(this::deliverClaimedWork);
    }

    private void recoverStaleClaim(UUID emailNotificationId) {
        try {
            emailDeliveryClaimService.recoverStaleClaim(emailNotificationId);
            LOGGER.warn("EmailNotification {} stale claim recovery requested.", emailNotificationId);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Email stale claim recovery failed for EmailNotification {}.", emailNotificationId, exception);
        }
    }

    private void requeueDueRetry(UUID emailNotificationId) {
        try {
            emailDeliveryClaimService.requeueDueRetry(emailNotificationId);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Email retry recovery failed for EmailNotification {}.", emailNotificationId, exception);
        }
    }

    private void deliverClaimedWork(UUID emailNotificationId) {
        try {
            emailDeliveryClaimService.claim(emailNotificationId).ifPresent(this::deliverWithoutTransaction);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Email delivery claim failed for EmailNotification {}.", emailNotificationId, exception);
        }
    }

    private void deliverWithoutTransaction(EmailDeliveryAttempt attempt) {
        try {
            Optional<EmailDeliveryAttempt> confirmedAttempt =
                    emailDeliveryClaimService.confirmSendEligibility(attempt);
            if (confirmedAttempt.isEmpty()) {
                return;
            }
            EmailDeliveryAttempt currentAttempt = confirmedAttempt.get();
            EmailDeliveryResult result = smtpEmailSender.send(currentAttempt);
            emailDeliveryResultService.recordResult(currentAttempt, result);
            LOGGER.info(
                    "EmailNotification {} completed attempt with {}.",
                    currentAttempt.emailNotificationId(),
                    result.successful() ? "SENT" : result.retryable() ? "RETRY_SCHEDULED" : "TERMINAL_FAILURE"
            );
        }
        catch (RuntimeException exception) {
            LOGGER.error(
                    "Email delivery result handling failed for EmailNotification {}.",
                    attempt.emailNotificationId(),
                    exception
            );
        }
    }
}
