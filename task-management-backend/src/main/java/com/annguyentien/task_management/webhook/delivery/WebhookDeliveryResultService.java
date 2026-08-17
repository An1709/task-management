package com.annguyentien.task_management.webhook.delivery;

import java.time.Instant;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.webhook.config.WebhookProperties;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;
import com.annguyentien.task_management.webhook.event.WebhookDeliveryTerminalFailure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookDeliveryResultService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryResultService.class);

    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;
    private final WebhookProperties properties;
    private final WebhookDeliveryEventStatusService webhookDeliveryEventStatusService;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordResult(WebhookDeliveryAttempt attempt, WebhookHttpResponse response) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(attempt.deliveryLogId()).orElse(null);
        if (log == null || log.getStatus() != WebhookDeliveryStatus.PENDING
                || !attempt.claimedAt().equals(log.getClaimedAt())) {
            return;
        }

        log.setResponseStatus(response.statusCode());
        log.setResponseBody(response.responseBody());
        log.setClaimedAt(null);
        if (response.isSuccessful()) {
            log.setStatus(WebhookDeliveryStatus.SUCCESS);
            log.setDeliveredAt(Instant.now());
            log.setErrorMessage(null);
            log.setNextRetryAt(null);
        }
        else {
            log.setStatus(WebhookDeliveryStatus.FAILED);
            log.setDeliveredAt(null);
            log.setErrorMessage(response.failureMessage() == null
                    ? "Webhook endpoint returned HTTP " + response.statusCode() + "."
                    : response.failureMessage());
            log.setNextRetryAt(response.isRetryableFailure() && log.getAttemptCount() < properties.getMaxAttempts()
                    ? Instant.now().plus(retryDelay(log.getAttemptCount()))
                    : null);
        }
        webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
        if (!response.isSuccessful() && log.getNextRetryAt() == null) {
            applicationEventPublisher.publishEvent(new WebhookDeliveryTerminalFailure(log.getId()));
        }
        LOGGER.info(
                "Webhook DeliveryLog {} for Project {}, Event {}, and Subscription {} completed attempt {} with {}.",
                log.getId(),
                log.getWebhookEvent().getProject().getId(),
                log.getWebhookEvent().getId(),
                log.getWebhookSubscription().getId(),
                log.getAttemptCount(),
                outcome(response, log)
        );
    }

    private java.time.Duration retryDelay(int attemptCount) {
        java.time.Duration delay = properties.getRetryDelay();
        for (int attempt = 1; attempt < attemptCount && delay.compareTo(properties.getMaxRetryDelay()) < 0; attempt++) {
            delay = delay.multipliedBy(2);
        }
        return delay.compareTo(properties.getMaxRetryDelay()) > 0 ? properties.getMaxRetryDelay() : delay;
    }

    private String outcome(WebhookHttpResponse response, WebhookDeliveryLog log) {
        if (response.isSuccessful()) {
            return "SUCCESS";
        }
        return log.getNextRetryAt() == null ? "TERMINAL_FAILURE" : "RETRY_SCHEDULED";
    }
}
