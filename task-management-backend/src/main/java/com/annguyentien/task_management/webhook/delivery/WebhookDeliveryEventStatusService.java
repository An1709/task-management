package com.annguyentien.task_management.webhook.delivery;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookDeliveryEventStatusService {

    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;

    public void refresh(WebhookEvent event) {
        List<WebhookDeliveryLog> logs = webhookDeliveryLogRepository
                .findAllByWebhookEvent_IdOrderByCreatedAtAscIdAsc(event.getId());
        if (logs.stream().anyMatch(log -> log.getStatus() == WebhookDeliveryStatus.PENDING)) {
            event.setStatus(WebhookEventStatus.PENDING);
            event.setProcessedAt(null);
            return;
        }
        if (logs.stream().allMatch(log -> log.getStatus() == WebhookDeliveryStatus.SUCCESS)) {
            event.setStatus(WebhookEventStatus.PROCESSED);
            event.setProcessedAt(Instant.now());
            return;
        }
        event.setStatus(WebhookEventStatus.FAILED);
        event.setProcessedAt(Instant.now());
    }
}
