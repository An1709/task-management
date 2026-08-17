package com.annguyentien.task_management.notification.delivery;

import com.annguyentien.task_management.notification.config.EmailDeliveryConfiguration;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailDeliveryWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailDeliveryWorker.class);

    private final EmailDeliveryService emailDeliveryService;

    @Async(EmailDeliveryConfiguration.EXECUTOR_NAME)
    public void requestProcessing() {
        try {
            emailDeliveryService.processBatch();
        }
        catch (RuntimeException exception) {
            LOGGER.error("Email delivery worker batch failed.", exception);
        }
    }
}
