package com.annguyentien.task_management.webhook.mapper;

import com.annguyentien.task_management.webhook.dto.response.WebhookDeliveryLogResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookEventResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookSubscriptionResponse;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebhookMapper {

    private static final String MASK = "********";

    private final ObjectMapper objectMapper;

    public WebhookSubscriptionResponse toResponse(WebhookSubscription subscription) {
        return new WebhookSubscriptionResponse(
                subscription.getId(),
                subscription.getProject().getId(),
                subscription.getProvider().name(),
                maskWebhookUrl(subscription.getWebhookUrl()),
                subscription.getEventType().name(),
                subscription.isActive(),
                subscription.getCreatedBy().getId(),
                subscription.getCreatedAt(),
                subscription.getUpdatedAt()
        );
    }

    public WebhookEventResponse toResponse(WebhookEvent event) {
        return new WebhookEventResponse(
                event.getId(),
                event.getProject().getId(),
                event.getEventType().name(),
                json(event.getPayload()),
                event.getStatus().name(),
                event.getCreatedAt(),
                event.getProcessedAt()
        );
    }

    public WebhookDeliveryLogResponse toResponse(WebhookDeliveryLog log) {
        return new WebhookDeliveryLogResponse(
                log.getId(),
                log.getWebhookEvent().getId(),
                log.getWebhookSubscription().getId(),
                json(log.getRequestPayload()),
                log.getResponseStatus(),
				null,
                log.getStatus().name(),
                log.getErrorMessage(),
                log.getAttemptCount(),
                log.getNextRetryAt(),
                log.getDeliveredAt(),
                log.getCreatedAt()
        );
    }

    private JsonNode json(String value) {
        try {
            return objectMapper.readTree(value);
        }
        catch (JsonProcessingException exception) {
            return JsonNodeFactory.instance.textNode(value == null ? "" : value);
        }
    }

    private String maskWebhookUrl(String webhookUrl) {
        if (webhookUrl == null || webhookUrl.isBlank()) {
            return MASK;
        }
        int servicesPath = webhookUrl.indexOf("/services/");
        return servicesPath < 0 ? MASK : webhookUrl.substring(0, servicesPath + "/services/".length()) + MASK;
    }
}
