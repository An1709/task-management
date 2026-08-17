package com.annguyentien.task_management.webhook.delivery;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.annguyentien.task_management.webhook.config.WebhookProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookDeliveryService {

	private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryService.class);

	private final WebhookDeliveryClaimService webhookDeliveryClaimService;
	private final WebhookDeliveryResultService webhookDeliveryResultService;
	private final WebhookHttpClient webhookHttpClient;
	private final WebhookProperties properties;

    public void processBatch() {
        int batchSize = Math.max(1, properties.getWorkerBatchSize());
        webhookDeliveryClaimService.findStaleClaimIds(batchSize).forEach(this::recoverStaleClaim);
        webhookDeliveryClaimService.findDueRetryIds(batchSize).forEach(this::requeueDueRetry);
        webhookDeliveryClaimService.findPendingEventIds(batchSize).forEach(this::prepareInitialDelivery);
        webhookDeliveryClaimService.findEligibleDeliveryLogIds(batchSize).forEach(this::deliverClaimedWork);
    }

    private void prepareInitialDelivery(UUID webhookEventId) {
        try {
            webhookDeliveryClaimService.prepareInitialDeliveryLogs(webhookEventId);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook delivery preparation failed for Event {}.", webhookEventId, exception);
        }
    }

    private void recoverStaleClaim(UUID webhookDeliveryLogId) {
        try {
            webhookDeliveryClaimService.recoverStaleClaim(webhookDeliveryLogId);
            LOGGER.warn("Webhook DeliveryLog {} stale claim recovery requested.", webhookDeliveryLogId);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook stale claim recovery failed for DeliveryLog {}.", webhookDeliveryLogId, exception);
        }
    }

    private void requeueDueRetry(UUID webhookDeliveryLogId) {
        try {
            webhookDeliveryClaimService.requeueDueRetry(webhookDeliveryLogId);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook retry recovery failed for DeliveryLog {}.", webhookDeliveryLogId, exception);
        }
    }

    private void deliverClaimedWork(UUID webhookDeliveryLogId) {
        try {
            webhookDeliveryClaimService.claim(webhookDeliveryLogId).ifPresent(this::deliverWithoutTransaction);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook delivery claim failed for DeliveryLog {}.", webhookDeliveryLogId, exception);
        }
    }

    private void deliverWithoutTransaction(WebhookDeliveryAttempt attempt) {
        try {
			java.util.Optional<WebhookDeliveryAttempt> confirmedAttempt =
					webhookDeliveryClaimService.confirmSendEligibility(attempt);
			if (confirmedAttempt.isEmpty()) {
				LOGGER.info("Webhook DeliveryLog {} is no longer eligible at the final send boundary.",
						attempt.deliveryLogId());
				return;
			}
			WebhookDeliveryAttempt currentAttempt = confirmedAttempt.get();
			WebhookHttpResponse response = webhookHttpClient.postJson(
					currentAttempt.webhookUrl(),
					currentAttempt.requestPayload()
			);
			webhookDeliveryResultService.recordResult(currentAttempt, response);
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook delivery result handling failed for DeliveryLog {}.", attempt.deliveryLogId(), exception);
        }
    }

}
