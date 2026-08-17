package com.annguyentien.task_management.webhook.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.webhook.dto.request.CreateWebhookSubscriptionRequest;
import com.annguyentien.task_management.webhook.dto.request.UpdateWebhookSubscriptionRequest;
import com.annguyentien.task_management.webhook.dto.response.WebhookDeliveryLogResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookEventPageResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookSubscriptionResponse;
import com.annguyentien.task_management.webhook.service.WebhookService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookService webhookService;

    @GetMapping("/projects/{project_id}/webhook-subscriptions")
    public ResponseEntity<ApiResponse<List<WebhookSubscriptionResponse>>> getSubscriptions(
            @PathVariable("project_id") String projectId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Webhook subscriptions returned.", webhookService.getSubscriptions(projectId)));
    }

    @PostMapping("/projects/{project_id}/webhook-subscriptions")
    public ResponseEntity<ApiResponse<WebhookSubscriptionResponse>> createSubscription(
            @PathVariable("project_id") String projectId,
            @RequestBody CreateWebhookSubscriptionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Webhook subscription created.", webhookService.createSubscription(projectId, request)));
    }

    @PutMapping("/webhook-subscriptions/{webhook_subscription_id}")
    public ResponseEntity<ApiResponse<WebhookSubscriptionResponse>> updateSubscription(
            @PathVariable("webhook_subscription_id") String subscriptionId,
            @RequestBody UpdateWebhookSubscriptionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success("Webhook subscription updated.", webhookService.updateSubscription(subscriptionId, request)));
    }

    @DeleteMapping("/webhook-subscriptions/{webhook_subscription_id}")
    public ResponseEntity<ApiResponse<Void>> deleteSubscription(
            @PathVariable("webhook_subscription_id") String subscriptionId
    ) {
        webhookService.deleteSubscription(subscriptionId);
        return ResponseEntity.ok(ApiResponse.success("Webhook subscription deleted.", null));
    }

    @GetMapping("/projects/{project_id}/webhook-events")
    public ResponseEntity<ApiResponse<WebhookEventPageResponse>> getEvents(
            @PathVariable("project_id") String projectId,
            @RequestParam(name = "event_type", required = false) String eventType,
            @RequestParam(required = false) String status,
            @RequestParam(name = "start_at", required = false) String startAt,
            @RequestParam(name = "max_results", required = false) String maxResults
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Page returned.",
                webhookService.getEvents(projectId, eventType, status, startAt, maxResults)
        ));
    }

    @GetMapping("/webhook-events/{webhook_event_id}/delivery-logs")
    public ResponseEntity<ApiResponse<List<WebhookDeliveryLogResponse>>> getDeliveryLogs(
            @PathVariable("webhook_event_id") String eventId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Webhook delivery logs returned.", webhookService.getDeliveryLogs(eventId)));
    }

    @PostMapping("/webhook-delivery-logs/{webhook_delivery_log_id}/retry")
    public ResponseEntity<ApiResponse<WebhookDeliveryLogResponse>> retryDelivery(
            @PathVariable("webhook_delivery_log_id") String deliveryLogId
    ) {
        return ResponseEntity.ok(ApiResponse.success("Webhook delivery retry queued.", webhookService.retryDelivery(deliveryLogId)));
    }
}
