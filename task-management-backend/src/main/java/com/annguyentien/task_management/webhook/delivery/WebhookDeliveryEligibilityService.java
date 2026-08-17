package com.annguyentien.task_management.webhook.delivery;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.annguyentien.task_management.project.repository.ProjectRepository;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookProvider;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;
import com.annguyentien.task_management.webhook.validation.SlackWebhookUrlValidator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookDeliveryEligibilityService {

    public static final String DESTINATION_NO_LONGER_ACTIVE = "Webhook destination is no longer active.";

    private final ProjectRepository projectRepository;
    private final WebhookSubscriptionRepository webhookSubscriptionRepository;
    private final SlackWebhookUrlValidator slackWebhookUrlValidator;

    public Optional<WebhookSubscription> findEligibleSubscriptionForDelivery(WebhookDeliveryLog log) {
        WebhookEvent event = log.getWebhookEvent();
        WebhookSubscription historicalSubscription = log.getWebhookSubscription();
        if (event == null || event.getProject() == null || historicalSubscription == null
                || historicalSubscription.getProject() == null) {
            return Optional.empty();
        }

        UUID projectId = event.getProject().getId();
        UUID subscriptionProjectId = historicalSubscription.getProject().getId();
        if (projectId == null || !projectId.equals(subscriptionProjectId)) {
            return Optional.empty();
        }
        if (projectRepository.findByIdAndDeletedAtIsNullForUpdate(projectId).isEmpty()) {
            return Optional.empty();
        }

        return webhookSubscriptionRepository
                .findActiveByIdAndProjectIdForDeliveryUpdate(historicalSubscription.getId(), projectId)
                .filter(this::hasValidProviderConfiguration);
    }

    public boolean isTerminalLifecycleFailure(WebhookDeliveryLog log) {
        return DESTINATION_NO_LONGER_ACTIVE.equals(log.getErrorMessage());
    }

    public void markDestinationIneligible(WebhookDeliveryLog log) {
        log.setStatus(WebhookDeliveryStatus.FAILED);
		log.setClaimedAt(null);
        log.setDeliveredAt(null);
        log.setNextRetryAt(null);
        log.setErrorMessage(DESTINATION_NO_LONGER_ACTIVE);
    }

    private boolean hasValidProviderConfiguration(WebhookSubscription subscription) {
        return subscription.getProvider() == WebhookProvider.SLACK
                && slackWebhookUrlValidator.isValid(subscription.getWebhookUrl());
    }
}
