package com.annguyentien.task_management.webhook.delivery;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.repository.ProjectRepository;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WebhookFailureNotificationService {

    private final WebhookDeliveryLogRepository webhookDeliveryLogRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyTerminalDeliveryFailure(UUID webhookDeliveryLogId) {
        WebhookDeliveryLog log = webhookDeliveryLogRepository.findByIdForUpdate(webhookDeliveryLogId).orElse(null);
        if (!isNotifiableTerminalFailure(log)) {
            return;
        }

        Project project = projectRepository.findByIdAndDeletedAtIsNull(log.getWebhookEvent().getProject().getId())
                .orElse(null);
        if (project == null) {
            return;
        }
        ProjectMember ownerMembership = projectMemberRepository.findByProject_IdAndRole(project.getId(), ProjectRole.OWNER)
                .orElse(null);
        if (ownerMembership == null) {
            return;
        }
        User owner = userRepository.findById(ownerMembership.getUser().getId())
                .filter(User::isActive)
                .orElse(null);
        if (owner == null) {
            return;
        }

        notificationService.notifyWebhookDeliveryFailed(
                owner.getId().toString(),
                project,
                resolveRelatedTask(project, log),
                "Webhook delivery " + log.getId() + " for event " + log.getWebhookEvent().getId()
                        + " failed permanently."
        );
    }

    private boolean isNotifiableTerminalFailure(WebhookDeliveryLog log) {
        return log != null
                && log.getStatus() == WebhookDeliveryStatus.FAILED
                && log.getNextRetryAt() == null
                && !WebhookDeliveryEligibilityService.DESTINATION_NO_LONGER_ACTIVE.equals(log.getErrorMessage());
    }

    private Task resolveRelatedTask(Project project, WebhookDeliveryLog log) {
        try {
            JsonNode payload = objectMapper.readTree(log.getWebhookEvent().getPayload());
            UUID taskId = UUID.fromString(payload.path("task_id").asText());
            return taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)
                    .filter(task -> task.getProject().getId().equals(project.getId()))
                    .orElse(null);
        }
        catch (JsonProcessingException | IllegalArgumentException exception) {
            return null;
        }
    }
}
