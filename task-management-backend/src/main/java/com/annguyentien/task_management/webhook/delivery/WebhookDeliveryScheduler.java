package com.annguyentien.task_management.webhook.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WebhookDeliveryScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryScheduler.class);

    private final WebhookDeliveryWorker webhookDeliveryWorker;

    @Scheduled(fixedDelayString = "${task-management.webhook.worker-interval-ms:1000}")
    public void schedulePendingWork() {
        try {
            webhookDeliveryWorker.requestProcessing();
        }
        catch (TaskRejectedException exception) {
            LOGGER.debug("Webhook delivery worker is busy; durable work remains queued.");
        }
    }
}
