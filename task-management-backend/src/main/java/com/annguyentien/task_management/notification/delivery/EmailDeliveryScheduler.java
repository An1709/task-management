package com.annguyentien.task_management.notification.delivery;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailDeliveryScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailDeliveryScheduler.class);

    private final EmailDeliveryWorker emailDeliveryWorker;

    @Scheduled(fixedDelayString = "${task-management.notification.email.worker-interval-ms:5000}")
    public void schedulePendingWork() {
        try {
            emailDeliveryWorker.requestProcessing();
        }
        catch (TaskRejectedException exception) {
            LOGGER.debug("Email delivery worker is busy; durable work remains queued.");
        }
    }
}
