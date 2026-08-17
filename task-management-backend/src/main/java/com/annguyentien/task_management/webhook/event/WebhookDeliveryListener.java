package com.annguyentien.task_management.webhook.event;

import org.springframework.stereotype.Component;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.annguyentien.task_management.webhook.delivery.WebhookDeliveryWorker;
import com.annguyentien.task_management.webhook.delivery.WebhookFailureNotificationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class WebhookDeliveryListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryListener.class);

    private final WebhookDeliveryWorker webhookDeliveryWorker;
    private final WebhookFailureNotificationService webhookFailureNotificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliverQueuedEvent(WebhookEventQueued event) {
        requestWorker();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deliverQueuedRetry(WebhookDeliveryRetryQueued event) {
        requestWorker();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyTerminalDeliveryFailure(WebhookDeliveryTerminalFailure event) {
        try {
            webhookFailureNotificationService.notifyTerminalDeliveryFailure(event.webhookDeliveryLogId());
        }
        catch (RuntimeException exception) {
            LOGGER.error("Webhook failure notification could not be created for DeliveryLog {}.",
                    event.webhookDeliveryLogId(), exception);
        }
    }

    private void requestWorker() {
        try {
            webhookDeliveryWorker.requestProcessing();
        }
        catch (TaskRejectedException exception) {
            // The scheduled worker will recover the durable event/log rows.
        }
    }
}
