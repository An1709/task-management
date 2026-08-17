package com.annguyentien.task_management.notification.delivery;

import com.annguyentien.task_management.notification.config.EmailDeliveryProperties;
import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.EmailNotificationStatus;
import com.annguyentien.task_management.notification.repository.EmailNotificationRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
public class EmailDeliveryResultService {

    private final EmailNotificationRepository emailNotificationRepository;
    private final EmailDeliveryProperties properties;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordResult(EmailDeliveryAttempt attempt, EmailDeliveryResult result) {
        EmailNotification email = emailNotificationRepository
                .findByIdForUpdate(attempt.emailNotificationId())
                .orElse(null);
        if (email == null
                || email.getStatus() != EmailNotificationStatus.PENDING
                || !attempt.claimedAt().equals(email.getClaimedAt())) {
            return;
        }

        email.setClaimedAt(null);
        if (result.successful()) {
            email.setStatus(EmailNotificationStatus.SENT);
            email.setSentAt(Instant.now());
            email.setErrorMessage(null);
            email.setNextRetryAt(null);
            return;
        }

        email.setStatus(EmailNotificationStatus.FAILED);
        email.setSentAt(null);
        email.setErrorMessage(result.failureMessage());
        email.setNextRetryAt(result.retryable() && email.getAttemptCount() < properties.getMaxAttempts()
                ? Instant.now().plus(retryDelay(email.getAttemptCount()))
                : null);
    }

    private Duration retryDelay(int attemptCount) {
        Duration delay = properties.getRetryDelay();
        for (int attempt = 1;
                attempt < attemptCount && delay.compareTo(properties.getMaxRetryDelay()) < 0;
                attempt++) {
            delay = delay.multipliedBy(2);
        }
        return delay.compareTo(properties.getMaxRetryDelay()) > 0
                ? properties.getMaxRetryDelay()
                : delay;
    }
}
