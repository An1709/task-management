package com.annguyentien.task_management.notification.service;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.comment.dto.response.CommentRealtimePayload;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.dto.response.EmailNotificationPageResponse;
import com.annguyentien.task_management.notification.dto.response.EmailNotificationResponse;
import com.annguyentien.task_management.notification.dto.response.NotificationRealtimePayload;
import com.annguyentien.task_management.notification.dto.response.NotificationPageResponse;
import com.annguyentien.task_management.notification.dto.response.NotificationResponse;
import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.EmailNotificationStatus;
import com.annguyentien.task_management.notification.entity.Notification;
import com.annguyentien.task_management.notification.entity.NotificationType;
import com.annguyentien.task_management.notification.error.NotificationErrorCode;
import com.annguyentien.task_management.notification.mapper.NotificationMapper;
import com.annguyentien.task_management.notification.repository.EmailNotificationRepository;
import com.annguyentien.task_management.notification.repository.NotificationRepository;
import com.annguyentien.task_management.notification.validation.NotificationValidationCode;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.dto.response.TaskRealtimePayload;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskAssignee;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionRequest;
import com.annguyentien.task_management.task.entity.TaskWatcher;
import com.annguyentien.task_management.task.repository.TaskAssigneeRepository;
import com.annguyentien.task_management.task.repository.TaskWatcherRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.websocket.event.RealtimeEvent;
import com.annguyentien.task_management.websocket.event.RealtimeEventType;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int DEFAULT_MAX_RESULTS = 20;
    private static final int MAX_MAX_RESULTS = 100;

    private final NotificationRepository notificationRepository;
    private final EmailNotificationRepository emailNotificationRepository;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskWatcherRepository taskWatcherRepository;
    private final NotificationMapper notificationMapper;
    private final CurrentUserService currentUserService;

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    private TaskAssigneeRepository taskAssigneeRepository;

    @Transactional(readOnly = true)
    public NotificationPageResponse getNotifications(
            Boolean isRead,
            String startAtValue,
            String maxResultsValue
    ) {
        User currentUser = findCurrentUser();
        int startAt = parsePagination(startAtValue, 0);
        int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
        validatePagination(startAt, maxResults);
        OffsetPageRequest pageable = new OffsetPageRequest(
                startAt,
                maxResults,
                null
        );
        Page<Notification> page = isRead == null
                ? notificationRepository.findAllByRecipient_IdOrderByCreatedAtDescIdDesc(currentUser.getId(), pageable)
                : notificationRepository.findAllByRecipient_IdAndReadOrderByCreatedAtDescIdDesc(
                        currentUser.getId(),
                        isRead,
                        pageable
                );
        List<NotificationResponse> items = page.getContent().stream().map(notificationMapper::toResponse).toList();
        boolean last = (long) startAt + items.size() >= page.getTotalElements();
        return new NotificationPageResponse(startAt, maxResults, page.getTotalElements(), last, items);
    }

    @Transactional
    public NotificationResponse markNotificationRead(String notificationIdValue) {
        Notification notification = notificationRepository.findById(parseId(notificationIdValue, "notification_id"))
                .orElseThrow(() -> new TaskManagementException(
                        NotificationErrorCode.NOTIFICATION_NOT_FOUND,
                        new ResourceErrorDetails("NOTIFICATION")
                ));
        if (!notification.getRecipient().getId().equals(currentUserService.getCurrentUserId())) {
            throw forbidden("MARK_READ");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notificationRepository.saveAndFlush(notification);
        }
        return notificationMapper.toResponse(notification);
    }

    @Transactional(readOnly = true)
    public EmailNotificationPageResponse getEmailNotifications(
            String statusValue,
            String startAtValue,
            String maxResultsValue
    ) {
        User currentUser = findCurrentUser();
        int startAt = parsePagination(startAtValue, 0);
        int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
        validatePagination(startAt, maxResults);
        EmailNotificationStatus status = parseEmailNotificationStatus(statusValue);
        OffsetPageRequest pageable = new OffsetPageRequest(
                startAt,
                maxResults,
                null
        );
        Page<EmailNotification> page = status == null
                ? emailNotificationRepository.findAllByRecipient_IdOrderByCreatedAtDescIdDesc(currentUser.getId(), pageable)
                : emailNotificationRepository.findAllByRecipient_IdAndStatusOrderByCreatedAtDescIdDesc(
                        currentUser.getId(),
                        status,
                        pageable
                );
        List<EmailNotificationResponse> items = page.getContent().stream()
                .map(notificationMapper::toResponse)
                .toList();
        boolean last = (long) startAt + items.size() >= page.getTotalElements();
        return new EmailNotificationPageResponse(startAt, maxResults, page.getTotalElements(), last, items);
    }

    @Transactional
    public void notifyTaskAssigned(Task task, Collection<User> recipients) {
        createNotifications(
                NotificationType.TASK_ASSIGNED,
                task,
                recipients,
                "Task assigned",
                "You were assigned to " + task.getTitle() + "."
        );
    }

    @Transactional
    public void notifyTaskStatusChanged(Task task) {
        publishRealtimeEvent(RealtimeEvent.projectEvent(
                RealtimeEventType.TASK_STATUS_CHANGED,
                task.getProject().getId(),
                TaskRealtimePayload.from(task)
        ));
        createNotifications(
                NotificationType.TASK_STATUS_CHANGED,
                task,
                currentActiveWatchers(task),
                "Task status changed",
                "Task " + task.getTitle() + " is now " + task.getStatus().name() + "."
        );
    }

    @Transactional
    public void notifyNewComment(Task task) {
        createNotifications(
                NotificationType.NEW_COMMENT,
                task,
                currentActiveWatchers(task),
                "New comment",
                "A new comment was added to " + task.getTitle() + "."
        );
    }

    @Transactional
    public void notifyCommentCreated(Comment comment, Collection<User> mentionedUsers) {
        publishRealtimeEvent(RealtimeEvent.projectEvent(
                RealtimeEventType.COMMENT_CREATED,
                comment.getTask().getProject().getId(),
                CommentRealtimePayload.from(comment)
        ));
        List<User> mentionRecipients = recipientsOtherThanAuthor(comment, mentionedUsers);
        LinkedHashSet<UUID> mentionRecipientIds = mentionRecipients.stream()
                .map(User::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<User> commentRecipients = currentActiveCommentRecipients(comment.getTask()).stream()
                .filter(recipient -> !recipient.getId().equals(comment.getAuthor().getId()))
                .filter(recipient -> !mentionRecipientIds.contains(recipient.getId()))
                .toList();
        createNotifications(
                NotificationType.NEW_COMMENT,
                comment.getTask(),
                commentRecipients,
                "New comment",
                "A new comment was added to " + comment.getTask().getTitle() + "."
        );
        notifyCommentMentions(comment, mentionRecipients);
    }

    @Transactional
    public void notifyCommentMentions(Comment comment, Collection<User> mentionedUsers) {
        createNotifications(
                NotificationType.COMMENT_MENTION,
                comment.getTask(),
                recipientsOtherThanAuthor(comment, mentionedUsers),
                "You were mentioned in a comment",
                comment.getAuthor().getFullName() + " mentioned you in a comment on task \""
                        + comment.getTask().getTitle() + "\"",
                comment
        );
    }

	@Transactional
	public void notifyTaskStatusTransitionRequested(
			TaskStatusTransitionRequest request,
			Collection<User> recipients
	) {
		createNotifications(
				NotificationType.TASK_STATUS_TRANSITION_REQUESTED,
				request.getTask(),
				recipients,
				"Task transition requested",
				request.getRequestedBy().getFullName() + " requested " + request.getRequestedStatus().name()
						+ " for " + request.getTask().getTitle() + "."
		);
	}

	@Transactional
	public void notifyTaskStatusTransitionApproved(TaskStatusTransitionRequest request) {
		createNotifications(
				NotificationType.TASK_STATUS_TRANSITION_APPROVED,
				request.getTask(),
				List.of(request.getRequestedBy()),
				"Task transition approved",
				"Your requested move to " + request.getRequestedStatus().name() + " was approved."
		);
	}

	@Transactional
	public void notifyTaskStatusTransitionRejected(TaskStatusTransitionRequest request) {
		createNotifications(
				NotificationType.TASK_STATUS_TRANSITION_REJECTED,
				request.getTask(),
				List.of(request.getRequestedBy()),
				"Task transition rejected",
				"Your requested move to " + request.getRequestedStatus().name() + " was rejected."
		);
	}

    @Transactional
    public void notifyWebhookDeliveryFailed(
            String recipientIdValue,
            Project relatedProject,
            Task relatedTask
    ) {
        notifyWebhookDeliveryFailed(
                recipientIdValue,
                relatedProject,
                relatedTask,
                "A webhook delivery failed for this project."
        );
    }

    @Transactional
    public void notifyWebhookDeliveryFailed(
            String recipientIdValue,
            Project relatedProject,
            Task relatedTask,
            String message
    ) {
        User recipient = findActiveRecipient(parseId(recipientIdValue, "recipient_id"));
        if (relatedProject == null || notificationRepository.existsByRecipient_IdAndTypeAndRelatedProject_IdAndMessage(
                recipient.getId(), NotificationType.WEBHOOK_DELIVERY_FAILED, relatedProject.getId(), message)) {
            return;
        }
        Notification notification = notificationRepository.saveAndFlush(new Notification(
                recipient,
                NotificationType.WEBHOOK_DELIVERY_FAILED,
                "Webhook delivery failed",
                message,
                relatedProject,
                relatedTask,
                null
        ));
        publishNotificationCreated(notification);
    }

    private void createNotifications(
            NotificationType type,
            Task relatedTask,
            Collection<User> recipients,
            String title,
            String message
    ) {
        createNotifications(type, relatedTask, recipients, title, message, relatedTask.getProject(), null);
    }

    private void createNotifications(
            NotificationType type,
            Task relatedTask,
            Collection<User> recipients,
            String title,
            String message,
            Comment relatedComment
    ) {
        createNotifications(type, relatedTask, recipients, title, message, relatedTask.getProject(), relatedComment);
    }

    private void createNotifications(
            NotificationType type,
            Task relatedTask,
            Collection<User> recipients,
            String title,
            String message,
            Project relatedProject,
            Comment relatedComment
    ) {
        List<User> activeRecipients = resolveActiveRecipients(recipients);
        if (activeRecipients.isEmpty()) {
            return;
        }
        List<Notification> notifications = notificationRepository.saveAll(activeRecipients.stream()
                .map(recipient -> new Notification(
                        recipient,
                        type,
                        title,
                        message,
                        relatedProject,
                        relatedTask,
                        relatedComment
                ))
                .toList());
        notifications.forEach(this::publishNotificationCreated);
        emailNotificationRepository.saveAll(notifications.stream()
                .map(notification -> new EmailNotification(
                        notification.getRecipient(),
                        notification,
                        relatedTask,
                        type,
                        title,
                        message
                ))
                .toList());
    }

    private void publishNotificationCreated(Notification notification) {
        publishRealtimeEvent(RealtimeEvent.recipientEvent(
                RealtimeEventType.NOTIFICATION_CREATED,
                notification.getRelatedProject() == null ? null : notification.getRelatedProject().getId(),
                notification.getRecipient().getId(),
                NotificationRealtimePayload.from(notification)
        ));
    }

    private void publishRealtimeEvent(RealtimeEvent event) {
        if (applicationEventPublisher != null) {
            applicationEventPublisher.publishEvent(event);
        }
    }

    private List<User> currentActiveWatchers(Task task) {
        List<UUID> watcherIds = taskWatcherRepository.findAllByTask_IdOrderByUser_Id(task.getId()).stream()
                .map(TaskWatcher::getUser)
                .map(User::getId)
                .toList();
        if (watcherIds.isEmpty()) {
            return List.of();
        }
        return projectMemberRepository.findAllByProject_IdAndUser_IdIn(task.getProject().getId(), watcherIds).stream()
                .map(ProjectMember::getUser)
                .filter(User::isActive)
                .toList();
    }

    private List<User> currentActiveCommentRecipients(Task task) {
        LinkedHashSet<UUID> recipientIds = currentActiveWatchers(task).stream()
                .map(User::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (taskAssigneeRepository != null) {
            taskAssigneeRepository.findAllByTask_IdOrderByUser_Id(task.getId()).stream()
                    .map(TaskAssignee::getUser)
                    .map(User::getId)
                    .forEach(recipientIds::add);
        }
        if (recipientIds.isEmpty()) {
            return List.of();
        }
        Map<UUID, User> activeMembersById = projectMemberRepository
                .findAllByProject_IdAndUser_IdIn(task.getProject().getId(), recipientIds)
                .stream()
                .map(ProjectMember::getUser)
                .filter(User::isActive)
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return recipientIds.stream()
                .map(activeMembersById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private List<User> recipientsOtherThanAuthor(Comment comment, Collection<User> recipients) {
        if (recipients == null || recipients.isEmpty()) {
            return List.of();
        }
        return recipients.stream()
                .filter(recipient -> recipient != null && !recipient.getId().equals(comment.getAuthor().getId()))
                .toList();
    }

    private List<User> resolveActiveRecipients(Collection<User> recipients) {
        if (recipients == null || recipients.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<UUID> recipientIds = recipients.stream()
                .map(recipient -> recipient == null ? null : recipient.getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (recipientIds.contains(null)) {
            throw new TaskManagementException(NotificationErrorCode.NOTIFICATION_RECIPIENT_INVALID);
        }
        Map<UUID, User> usersById = userRepository.findAllById(recipientIds).stream()
                .filter(User::isActive)
                .collect(Collectors.toMap(User::getId, Function.identity()));
        if (usersById.size() != recipientIds.size()) {
            throw new TaskManagementException(NotificationErrorCode.NOTIFICATION_RECIPIENT_INVALID);
        }
        return recipientIds.stream().map(usersById::get).toList();
    }

    private User findActiveRecipient(UUID recipientId) {
        return userRepository.findById(recipientId)
                .filter(User::isActive)
                .orElseThrow(() -> new TaskManagementException(NotificationErrorCode.NOTIFICATION_RECIPIENT_INVALID));
    }
    private User findCurrentUser() {
        return userRepository.findById(currentUserService.getCurrentUserId())
                .orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
    }

    private EmailNotificationStatus parseEmailNotificationStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return EmailNotificationStatus.valueOf(value);
        }
        catch (IllegalArgumentException exception) {
            throw new TaskManagementException("status", NotificationValidationCode.INVALID_EMAIL_NOTIFICATION_STATUS);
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

    private TaskManagementException forbidden(String action) {
        return new TaskManagementException(
                CommonErrorCode.FORBIDDEN,
                new AuthorizationErrorDetails("NOTIFICATION", action)
        );
    }
}
