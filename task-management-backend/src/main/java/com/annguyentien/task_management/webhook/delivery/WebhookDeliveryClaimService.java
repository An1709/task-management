package com.annguyentien.task_management.webhook.delivery;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.webhook.config.WebhookProperties;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;
import com.annguyentien.task_management.webhook.repository.WebhookEventRepository;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;
import com.annguyentien.task_management.webhook.event.WebhookDeliveryTerminalFailure;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookDeliveryClaimService {

    private final WebhookEventRepository webhookEventRepository;
    private final WebhookSubscriptionRepository webhookSubscriptionRepository;
    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;
    private final WebhookDeliveryEligibilityService webhookDeliveryEligibilityService;
    private final WebhookDeliveryEventStatusService webhookDeliveryEventStatusService;
    private final WebhookProperties properties;
    private final SlackWebhookPayloadMapper slackWebhookPayloadMapper;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Transactional(readOnly = true)
    public List<UUID> findPendingEventIds(int batchSize) {
        return webhookEventRepository.findPendingIdsWithoutDeliveryLogs(
                WebhookEventStatus.PENDING,
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findEligibleDeliveryLogIds(int batchSize) {
        return webhookDeliveryLogRepository.findEligibleUnclaimedIds(
                WebhookDeliveryStatus.PENDING,
                Instant.now(),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findDueRetryIds(int batchSize) {
        return webhookDeliveryLogRepository.findDueRetryIds(
                WebhookDeliveryStatus.FAILED,
                Instant.now(),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(readOnly = true)
    public List<UUID> findStaleClaimIds(int batchSize) {
        return webhookDeliveryLogRepository.findStaleClaimIds(
                WebhookDeliveryStatus.PENDING,
                Instant.now().minus(properties.getClaimLease()),
                PageRequest.of(0, batchSize)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void prepareInitialDeliveryLogs(UUID webhookEventId) {
        WebhookEvent event = webhookEventRepository.findByIdForUpdate(webhookEventId).orElse(null);
        if (event == null || event.getStatus() != WebhookEventStatus.PENDING
                || webhookDeliveryLogRepository.existsByWebhookEvent_Id(event.getId())) {
            return;
        }

        List<WebhookSubscription> subscriptions = webhookSubscriptionRepository
                .findAllByProject_IdAndEventTypeAndActiveTrueAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(
                        event.getProject().getId(), event.getEventType()
                );
        if (subscriptions.isEmpty()) {
            event.setStatus(WebhookEventStatus.PROCESSED);
            event.setProcessedAt(Instant.now());
            return;
        }

        List<WebhookDeliveryLog> logs = subscriptions.stream()
                .map(subscription -> new WebhookDeliveryLog(event, subscription, event.getPayload()))
                .toList();
        webhookDeliveryLogRepository.saveAllAndFlush(logs);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<WebhookDeliveryAttempt> claim(UUID webhookDeliveryLogId) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(webhookDeliveryLogId).orElse(null);
        if (log == null || log.getStatus() != WebhookDeliveryStatus.PENDING || log.getClaimedAt() != null
                || (log.getNextRetryAt() != null && log.getNextRetryAt().isAfter(Instant.now()))) {
            return Optional.empty();
        }

        Optional<WebhookSubscription> subscription = webhookDeliveryEligibilityService
                .findEligibleSubscriptionForDelivery(log);
        if (subscription.isEmpty()) {
            webhookDeliveryEligibilityService.markDestinationIneligible(log);
            webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
            return Optional.empty();
        }

        Instant claimedAt = Instant.now();
        String requestPayload = slackWebhookPayloadMapper.toPayload(log.getWebhookEvent());
        log.setClaimedAt(claimedAt);
        log.setAttemptCount(log.getAttemptCount() + 1);
        log.setRequestPayload(requestPayload);
        return Optional.of(new WebhookDeliveryAttempt(
                log.getId(),
                claimedAt,
                subscription.get().getWebhookUrl(),
                requestPayload
        ));
    }

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Optional<WebhookDeliveryAttempt> confirmSendEligibility(WebhookDeliveryAttempt attempt) {
		WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(attempt.deliveryLogId()).orElse(null);
		if (log == null || log.getStatus() != WebhookDeliveryStatus.PENDING
				|| !attempt.claimedAt().equals(log.getClaimedAt())) {
			return Optional.empty();
		}
		Optional<WebhookSubscription> subscription = webhookDeliveryEligibilityService
				.findEligibleSubscriptionForDelivery(log);
		if (subscription.isPresent()) {
			return Optional.of(new WebhookDeliveryAttempt(
					attempt.deliveryLogId(),
					attempt.claimedAt(),
					subscription.get().getWebhookUrl(),
					attempt.requestPayload()
			));
		}

		webhookDeliveryEligibilityService.markDestinationIneligible(log);
		webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
		return Optional.empty();
	}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recoverStaleClaim(UUID webhookDeliveryLogId) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(webhookDeliveryLogId).orElse(null);
        if (log == null || log.getStatus() != WebhookDeliveryStatus.PENDING || log.getClaimedAt() == null
                || log.getClaimedAt().isAfter(Instant.now().minus(properties.getClaimLease()))) {
            return;
        }
        if (log.getAttemptCount() >= properties.getMaxAttempts()) {
            markMaximumAttemptsReached(log);
            return;
        }
        log.setClaimedAt(null);
        log.setNextRetryAt(null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void requeueDueRetry(UUID webhookDeliveryLogId) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(webhookDeliveryLogId).orElse(null);
        if (log == null || log.getStatus() != WebhookDeliveryStatus.FAILED || log.getClaimedAt() != null
                || log.getNextRetryAt() == null || log.getNextRetryAt().isAfter(Instant.now())) {
            return;
        }
        if (!WebhookHttpResponse.isRetryableStatus(log.getResponseStatus())
                || log.getAttemptCount() >= properties.getMaxAttempts()) {
            markMaximumAttemptsReached(log);
            return;
        }
        if (webhookDeliveryEligibilityService.findEligibleSubscriptionForDelivery(log).isEmpty()) {
            webhookDeliveryEligibilityService.markDestinationIneligible(log);
            webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
            return;
        }

        log.setStatus(WebhookDeliveryStatus.PENDING);
        log.setResponseStatus(null);
        log.setResponseBody(null);
        log.setErrorMessage(null);
        log.setDeliveredAt(null);
        log.setNextRetryAt(null);
        log.setClaimedAt(null);
        webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
    }

    private void markMaximumAttemptsReached(WebhookDeliveryLog log) {
        log.setStatus(WebhookDeliveryStatus.FAILED);
        log.setClaimedAt(null);
        log.setNextRetryAt(null);
        log.setErrorMessage("Maximum webhook delivery attempts reached.");
        webhookDeliveryEventStatusService.refresh(log.getWebhookEvent());
        applicationEventPublisher.publishEvent(new WebhookDeliveryTerminalFailure(log.getId()));
    }
}
