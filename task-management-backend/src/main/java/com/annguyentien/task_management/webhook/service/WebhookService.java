package com.annguyentien.task_management.webhook.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.service.ProjectAccessService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.dto.request.CreateWebhookSubscriptionRequest;
import com.annguyentien.task_management.webhook.dto.request.UpdateWebhookSubscriptionRequest;
import com.annguyentien.task_management.webhook.dto.response.WebhookDeliveryLogResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookEventResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookEventPageResponse;
import com.annguyentien.task_management.webhook.dto.response.WebhookSubscriptionResponse;
import com.annguyentien.task_management.webhook.delivery.WebhookDeliveryEligibilityService;
import com.annguyentien.task_management.webhook.config.WebhookProperties;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.delivery.WebhookHttpResponse;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEventType;
import com.annguyentien.task_management.webhook.entity.WebhookProvider;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.error.WebhookErrorCode;
import com.annguyentien.task_management.webhook.event.WebhookDeliveryRetryQueued;
import com.annguyentien.task_management.webhook.event.WebhookEventQueued;
import com.annguyentien.task_management.webhook.mapper.WebhookMapper;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;
import com.annguyentien.task_management.webhook.repository.WebhookEventRepository;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;
import com.annguyentien.task_management.webhook.validation.SlackWebhookUrlValidator;
import com.annguyentien.task_management.webhook.validation.WebhookValidationCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;

@Service
@RequiredArgsConstructor
public class WebhookService {

    private static final int DEFAULT_MAX_RESULTS = 20;
    private static final int MAX_MAX_RESULTS = 100;

    private final WebhookSubscriptionRepository webhookSubscriptionRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;
    private final ProjectAccessService projectAccessService;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final WebhookDeliveryEligibilityService webhookDeliveryEligibilityService;
    private final WebhookProperties webhookProperties;
    private final SlackWebhookUrlValidator slackWebhookUrlValidator;
    private final WebhookMapper webhookMapper;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Transactional(readOnly = true)
    public List<WebhookSubscriptionResponse> getSubscriptions(String projectIdValue) {
        Project project = projectAccessService.findActiveProject(parseId(projectIdValue, "project_id"));
        requireOwner(project, "VIEW");
        return webhookSubscriptionRepository.findAllByProject_IdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(project.getId())
                .stream().map(webhookMapper::toResponse).toList();
    }

    @Transactional
    public WebhookSubscriptionResponse createSubscription(
            String projectIdValue,
            CreateWebhookSubscriptionRequest request
    ) {
        Project project = projectAccessService.findActiveProjectForUpdate(parseId(projectIdValue, "project_id"));
        User currentUser = requireOwner(project, "CONFIGURE");
        rejectSecretToken(request == null ? null : request.secretToken());
        WebhookProvider provider = parseProvider(request == null ? null : request.provider());
        WebhookEventType eventType = parseEventType(request == null ? null : request.eventType());
        String webhookUrl = slackWebhookUrlValidator.validate(request == null ? null : request.webhookUrl());
        if (webhookSubscriptionRepository.existsByProject_IdAndProviderAndEventTypeAndDeletedAtIsNull(
                project.getId(), provider, eventType)) {
            throw new TaskManagementException(WebhookErrorCode.WEBHOOK_SUBSCRIPTION_ALREADY_EXISTS);
        }
        WebhookSubscription subscription = new WebhookSubscription(project, webhookUrl, eventType, currentUser);
        subscription.setProvider(provider);
        subscription.setActive(request.isActive() == null || request.isActive());
        return webhookMapper.toResponse(webhookSubscriptionRepository.saveAndFlush(subscription));
    }

    @Transactional
    public WebhookSubscriptionResponse updateSubscription(
            String subscriptionIdValue,
            UpdateWebhookSubscriptionRequest request
    ) {
        WebhookSubscription subscription = findActiveSubscription(parseId(subscriptionIdValue, "webhook_subscription_id"));
        Project project = projectAccessService.findActiveProjectForUpdate(subscription.getProject().getId());
        requireOwner(project, "CONFIGURE");
        rejectSecretToken(request == null ? null : request.secretToken());
        WebhookEventType eventType = parseEventType(request == null ? null : request.eventType());
        if (webhookSubscriptionRepository.existsByProject_IdAndProviderAndEventTypeAndDeletedAtIsNullAndIdNot(
                project.getId(), subscription.getProvider(), eventType, subscription.getId())) {
            throw new TaskManagementException(WebhookErrorCode.WEBHOOK_SUBSCRIPTION_ALREADY_EXISTS);
        }
        subscription.setWebhookUrl(slackWebhookUrlValidator.validate(request.webhookUrl()));
        subscription.setEventType(eventType);
        subscription.setActive(request.isActive() == null || request.isActive());
        return webhookMapper.toResponse(webhookSubscriptionRepository.saveAndFlush(subscription));
    }

    @Transactional
    public void deleteSubscription(String subscriptionIdValue) {
        WebhookSubscription subscription = findActiveSubscription(parseId(subscriptionIdValue, "webhook_subscription_id"));
        Project project = projectAccessService.findActiveProjectForUpdate(subscription.getProject().getId());
        requireOwner(project, "CONFIGURE");
        subscription.setDeletedAt(Instant.now());
        webhookSubscriptionRepository.saveAndFlush(subscription);
    }

    @Transactional(readOnly = true)
    public WebhookEventPageResponse getEvents(
            String projectIdValue,
            String eventTypeValue,
            String statusValue,
            String startAtValue,
            String maxResultsValue
    ) {
        Project project = projectAccessService.findActiveProject(parseId(projectIdValue, "project_id"));
        requireOwner(project, "VIEW_EVENTS");
        int startAt = parsePagination(startAtValue, 0);
        int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
        validatePagination(startAt, maxResults);
        Page<WebhookEvent> page = webhookEventRepository.findHistory(
                project.getId(),
                parseEventTypeFilter(eventTypeValue),
                parseEventStatusFilter(statusValue),
                new OffsetPageRequest(startAt, maxResults, null)
        );
        List<WebhookEventResponse> items = page.getContent().stream().map(webhookMapper::toResponse).toList();
        return new WebhookEventPageResponse(
                startAt,
                maxResults,
                page.getTotalElements(),
                (long) startAt + items.size() >= page.getTotalElements(),
                items
        );
    }

    @Transactional(readOnly = true)
    public List<WebhookDeliveryLogResponse> getDeliveryLogs(String webhookEventIdValue) {
        WebhookEvent event = findEvent(parseId(webhookEventIdValue, "webhook_event_id"));
        requireOwner(event.getProject(), "VIEW_DELIVERY_LOGS");
        return webhookDeliveryLogRepository.findAllByWebhookEvent_IdOrderByCreatedAtAscIdAsc(event.getId())
                .stream().map(webhookMapper::toResponse).toList();
    }

    @Transactional
    public WebhookDeliveryLogResponse retryDelivery(String webhookDeliveryLogIdValue) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository
                .findByIdForUpdate(parseId(webhookDeliveryLogIdValue, "webhook_delivery_log_id"))
                .orElseThrow(() -> new TaskManagementException(
                        CommonErrorCode.NOT_FOUND,
                        new ResourceErrorDetails("WEBHOOK_DELIVERY_LOG")
                ));
        Project project = projectAccessService.findActiveProjectForUpdate(log.getWebhookEvent().getProject().getId());
        requireOwner(project, "RETRY");
		if (log.getStatus() != WebhookDeliveryStatus.FAILED
				|| !isRetryableFailure(log)
				|| log.getAttemptCount() >= webhookProperties.getMaxAttempts()
				|| log.getClaimedAt() != null
				|| webhookDeliveryEligibilityService.isTerminalLifecycleFailure(log)
				|| (log.getNextRetryAt() != null && log.getNextRetryAt().isAfter(Instant.now()))) {
            throw new TaskManagementException(WebhookErrorCode.WEBHOOK_RETRY_NOT_ALLOWED);
        }
        if (webhookDeliveryEligibilityService.findEligibleSubscriptionForDelivery(log).isEmpty()) {
            webhookDeliveryEligibilityService.markDestinationIneligible(log);
            log.getWebhookEvent().setStatus(WebhookEventStatus.FAILED);
            log.getWebhookEvent().setProcessedAt(Instant.now());
            return webhookMapper.toResponse(webhookDeliveryLogRepository.saveAndFlush(log));
        }
        log.setStatus(WebhookDeliveryStatus.PENDING);
        log.setResponseStatus(null);
        log.setResponseBody(null);
        log.setErrorMessage(null);
        log.setDeliveredAt(null);
        log.setNextRetryAt(null);
        log.setClaimedAt(null);
        log.getWebhookEvent().setStatus(WebhookEventStatus.PENDING);
        log.getWebhookEvent().setProcessedAt(null);
        WebhookDeliveryLog saved = webhookDeliveryLogRepository.saveAndFlush(log);
        applicationEventPublisher.publishEvent(new WebhookDeliveryRetryQueued(saved.getId()));
        return webhookMapper.toResponse(saved);
    }

    @Transactional
    public void queueTaskDoneEvent(Task task) {
        queueEvent(task.getProject(), WebhookEventType.TASK_DONE, Map.of(
                "task_id", task.getId(),
                "task_title", task.getTitle(),
                "status", task.getStatus().name()
        ));
    }

    @Transactional
    public void queueNewCommentEvent(Comment comment) {
        queueEvent(comment.getTask().getProject(), WebhookEventType.NEW_COMMENT, Map.of(
                "comment_id", comment.getId(),
                "task_id", comment.getTask().getId(),
                "author_id", comment.getAuthor().getId(),
                "content", comment.getContent()
        ));
    }

    private void queueEvent(Project project, WebhookEventType eventType, Map<String, Object> payload) {
        if (!webhookSubscriptionRepository.existsByProject_IdAndEventTypeAndActiveTrueAndDeletedAtIsNull(
                project.getId(), eventType)) {
            return;
        }
        WebhookEvent event = webhookEventRepository.saveAndFlush(new WebhookEvent(
                project,
                eventType,
                writePayload(payload)
        ));
        applicationEventPublisher.publishEvent(new WebhookEventQueued(event.getId()));
    }

    private User requireOwner(Project project, String action) {
        UUID currentUserId = currentUserService.getCurrentUserId();
        ProjectMember membership = projectMemberRepository.findByProject_IdAndUser_Id(project.getId(), currentUserId)
                .orElseThrow(this::projectNotFound);
        if (membership.getRole() != ProjectRole.OWNER) {
            throw new TaskManagementException(
                    CommonErrorCode.FORBIDDEN,
                    new AuthorizationErrorDetails("WEBHOOK", action)
            );
        }
        return userRepository.findById(currentUserId)
                .filter(User::isActive)
                .orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
    }

    private WebhookSubscription findActiveSubscription(UUID subscriptionId) {
        return webhookSubscriptionRepository.findByIdAndDeletedAtIsNull(subscriptionId)
                .orElseThrow(() -> new TaskManagementException(
                        CommonErrorCode.NOT_FOUND,
                        new ResourceErrorDetails("WEBHOOK_SUBSCRIPTION")
                ));
    }

    private WebhookEvent findEvent(UUID eventId) {
        return webhookEventRepository.findById(eventId)
                .orElseThrow(() -> new TaskManagementException(
                        CommonErrorCode.NOT_FOUND,
                        new ResourceErrorDetails("WEBHOOK_EVENT")
                ));
    }

    private WebhookDeliveryLog findDeliveryLog(UUID deliveryLogId) {
        return webhookDeliveryLogRepository.findById(deliveryLogId)
                .orElseThrow(() -> new TaskManagementException(
                        CommonErrorCode.NOT_FOUND,
                        new ResourceErrorDetails("WEBHOOK_DELIVERY_LOG")
                ));
    }

    private WebhookProvider parseProvider(String value) {
        try {
            return WebhookProvider.valueOf(value == null ? "" : value.trim());
        }
        catch (IllegalArgumentException exception) {
            throw new TaskManagementException("provider", WebhookValidationCode.INVALID_WEBHOOK_PROVIDER);
        }
    }

    private WebhookEventType parseEventType(String value) {
        try {
            return WebhookEventType.valueOf(value == null ? "" : value.trim());
        }
        catch (IllegalArgumentException exception) {
            throw new TaskManagementException("event_type", WebhookValidationCode.INVALID_WEBHOOK_EVENT_TYPE);
        }
    }

    private WebhookEventType parseEventTypeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseEventType(value);
    }

    private WebhookEventStatus parseEventStatusFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return WebhookEventStatus.valueOf(value.trim());
        }
        catch (IllegalArgumentException exception) {
            throw new TaskManagementException("status", WebhookValidationCode.INVALID_WEBHOOK_EVENT_STATUS);
        }
    }

    private void rejectSecretToken(String secretToken) {
        if (secretToken != null) {
            throw new TaskManagementException("secret_token", WebhookValidationCode.SECRET_TOKEN_NOT_SUPPORTED);
        }
    }

	private String writePayload(Map<String, Object> payload) {
		try {
			return objectMapper.writeValueAsString(payload);
		}
		catch (JsonProcessingException exception) {
			throw new TaskManagementException(CommonErrorCode.INTERNAL_SERVER_ERROR);
		}
	}

	private boolean isRetryableFailure(WebhookDeliveryLog log) {
		return WebhookHttpResponse.isRetryableStatus(log.getResponseStatus());
	}

    private int parsePagination(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        }
        catch (NumberFormatException exception) {
            throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
        }
    }

    private void validatePagination(int startAt, int maxResults) {
        if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
            throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
        }
    }

    private UUID parseId(String value, String field) {
        try {
            return UUID.fromString(value);
        }
        catch (IllegalArgumentException | NullPointerException exception) {
            throw new TaskManagementException(field, CommonValidationCode.INVALID_ID_FORMAT);
        }
    }

    private TaskManagementException projectNotFound() {
        return new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT"));
    }
}
