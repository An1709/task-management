package com.annguyentien.task_management.webhook.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.webhook.config.WebhookWorkerConfiguration;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WebhookDeliveryWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryWorker.class);

    private final WebhookDeliveryService webhookDeliveryService;

    @Async(WebhookWorkerConfiguration.EXECUTOR_NAME)
    public void requestProcessing() {
        try {
            webhookDeliveryService.processBatch();
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook delivery worker batch failed.", exception);
        }
    }
}
