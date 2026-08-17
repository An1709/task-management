package com.annguyentien.task_management.task.service;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.exception.TaskVersionConflictDetails;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.dto.request.CreateTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.dto.request.ReviewTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.dto.response.TaskStatusTransitionRequestResponse;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionDecision;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionRequest;
import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.task.repository.TaskStatusTransitionRequestRepository;
import com.annguyentien.task_management.task.validation.TaskValidationCode;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.service.WebhookService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskStatusTransitionRequestService {

	private static final int MAX_REJECTION_REASON_LENGTH = 500;

	private final TaskRepository taskRepository;
	private final TaskStatusTransitionRequestRepository transitionRequestRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final TaskAuthorizationService taskAuthorizationService;
	private final TaskStateMachine taskStateMachine;
	private final NotificationService notificationService;
	private final CurrentUserService currentUserService;
	private WebhookService webhookService;

	@Autowired
	void setWebhookService(WebhookService webhookService) {
		this.webhookService = webhookService;
	}

	@Transactional
	public TaskStatusTransitionRequestResponse createRequest(
			String taskIdValue,
			CreateTaskStatusTransitionRequest request
	) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		User currentUser = findCurrentUser();
		taskAuthorizationService.requireStatusTransitionRequester(task, currentUser);
		requireExpectedVersion(task, request == null ? null : request.expectedVersion());
		TaskStatus requestedStatus = parseStatus(request == null ? null : request.requestedStatus());
		if (!taskStateMachine.isAllowed(task.getStatus(), requestedStatus)) {
			throw new TaskManagementException(TaskErrorCode.INVALID_TASK_STATUS_TRANSITION);
		}
		if (transitionRequestRepository.existsByTask_IdAndRequestedBy_IdAndRequestedStatusAndDecisionStatus(
				task.getId(),
				currentUser.getId(),
				requestedStatus,
				TaskStatusTransitionDecision.PENDING
		)) {
			throw new TaskManagementException(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_ALREADY_PENDING);
		}

		TaskStatusTransitionRequest transitionRequest = transitionRequestRepository.saveAndFlush(
				new TaskStatusTransitionRequest(task, currentUser, requestedStatus)
		);
		notificationService.notifyTaskStatusTransitionRequested(
				transitionRequest,
				currentManagerRecipients(task)
		);
		return toResponse(transitionRequest);
	}

	@Transactional(readOnly = true)
	public List<TaskStatusTransitionRequestResponse> getRequests(String taskIdValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		taskAuthorizationService.requireActiveProjectMember(task, findCurrentUser());
		return transitionRequestRepository.findAllByTask_IdOrderByCreatedAtDescIdDesc(task.getId())
				.stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional
	public TaskStatusTransitionRequestResponse approveRequest(String requestIdValue) {
		TaskStatusTransitionRequest transitionRequest = findRequestForUpdate(parseId(requestIdValue, "request_id"));
		Task task = findActiveTaskForUpdate(transitionRequest.getTask().getId());
		User reviewer = findCurrentUser();
		taskAuthorizationService.requireTaskManager(task, reviewer, "APPROVE_STATUS_TRANSITION_REQUEST");
		requirePending(transitionRequest);
		requireCurrentTaskState(task, transitionRequest);
		if (!taskStateMachine.isAllowed(task.getStatus(), transitionRequest.getRequestedStatus())) {
			throw new TaskManagementException(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_STALE);
		}

		task.setStatus(transitionRequest.getRequestedStatus());
		task.getProject().setUpdatedAt(Instant.now());
		taskRepository.saveAndFlush(task);
		transitionRequest.setDecisionStatus(TaskStatusTransitionDecision.APPROVED);
		transitionRequest.setReviewedBy(reviewer);
		transitionRequest.setReviewedAt(Instant.now());
		transitionRequest.setRejectionReason(null);
		transitionRequestRepository.saveAndFlush(transitionRequest);
		notificationService.notifyTaskStatusTransitionApproved(transitionRequest);
		notificationService.notifyTaskStatusChanged(task);
		if (task.getStatus() == TaskStatus.DONE && webhookService != null) {
			webhookService.queueTaskDoneEvent(task);
		}
		return toResponse(transitionRequest);
	}

	@Transactional
	public TaskStatusTransitionRequestResponse rejectRequest(
			String requestIdValue,
			ReviewTaskStatusTransitionRequest request
	) {
		TaskStatusTransitionRequest transitionRequest = findRequestForUpdate(parseId(requestIdValue, "request_id"));
		Task task = findActiveTaskForUpdate(transitionRequest.getTask().getId());
		User reviewer = findCurrentUser();
		taskAuthorizationService.requireTaskManager(task, reviewer, "REJECT_STATUS_TRANSITION_REQUEST");
		requirePending(transitionRequest);
		transitionRequest.setDecisionStatus(TaskStatusTransitionDecision.REJECTED);
		transitionRequest.setReviewedBy(reviewer);
		transitionRequest.setReviewedAt(Instant.now());
		transitionRequest.setRejectionReason(validateRejectionReason(request == null ? null : request.rejectionReason()));
		transitionRequestRepository.saveAndFlush(transitionRequest);
		notificationService.notifyTaskStatusTransitionRejected(transitionRequest);
		return toResponse(transitionRequest);
	}

	private List<User> currentManagerRecipients(Task task) {
		LinkedHashSet<User> recipients = new LinkedHashSet<>();
		projectMemberRepository.findByProject_IdAndRole(task.getProject().getId(), ProjectRole.OWNER)
				.map(ProjectMember::getUser)
				.filter(User::isActive)
				.ifPresent(recipients::add);
		projectMemberRepository.findByProject_IdAndUser_Id(task.getProject().getId(), task.getCreatedBy().getId())
				.map(ProjectMember::getUser)
				.filter(User::isActive)
				.ifPresent(recipients::add);
		return List.copyOf(recipients);
	}

	private void requirePending(TaskStatusTransitionRequest transitionRequest) {
		if (transitionRequest.getDecisionStatus() != TaskStatusTransitionDecision.PENDING) {
			throw new TaskManagementException(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_ALREADY_REVIEWED);
		}
	}

	private void requireCurrentTaskState(Task task, TaskStatusTransitionRequest transitionRequest) {
		if (task.getStatus() != transitionRequest.getFromStatus()) {
			throw new TaskManagementException(
					TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_STALE,
					new TaskVersionConflictDetails(task.getVersion())
			);
		}
	}

	private TaskStatusTransitionRequest findRequestForUpdate(UUID requestId) {
		return transitionRequestRepository.findByIdForUpdate(requestId)
				.orElseThrow(() -> new TaskManagementException(
						TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_NOT_FOUND,
						new ResourceErrorDetails("TASK_STATUS_TRANSITION_REQUEST")
				));
	}

	private Task findActiveTask(UUID taskId) {
		return taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)
				.orElseThrow(() -> new TaskManagementException(TaskErrorCode.TASK_NOT_FOUND, new ResourceErrorDetails("TASK")));
	}

	private Task findActiveTaskForUpdate(UUID taskId) {
		return taskRepository.findActiveByIdForUpdate(taskId)
				.orElseThrow(() -> new TaskManagementException(TaskErrorCode.TASK_NOT_FOUND, new ResourceErrorDetails("TASK")));
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private void requireExpectedVersion(Task task, Long expectedVersion) {
		if (expectedVersion == null || expectedVersion.longValue() != task.getVersion()) {
			throw new TaskManagementException(TaskErrorCode.TASK_VERSION_CONFLICT, new TaskVersionConflictDetails(task.getVersion()));
		}
	}

	private TaskStatus parseStatus(String value) {
		try {
			return TaskStatus.valueOf(value == null ? "" : value.trim().toUpperCase());
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("requested_status", TaskValidationCode.INVALID_TASK_STATUS);
		}
	}

	private String validateRejectionReason(String value) {
		String normalized = value == null ? null : value.trim();
		if (normalized == null || normalized.isEmpty()) {
			throw new TaskManagementException("rejection_reason", TaskValidationCode.TASK_TRANSITION_REJECTION_REASON_REQUIRED);
		}
		if (normalized.length() > MAX_REJECTION_REASON_LENGTH) {
			throw new TaskManagementException("rejection_reason", TaskValidationCode.TASK_TRANSITION_REJECTION_REASON_TOO_LONG);
		}
		return normalized;
	}

	private UUID parseId(String value, String field) {
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException(field, com.annguyentien.task_management.common.validation.CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private TaskStatusTransitionRequestResponse toResponse(TaskStatusTransitionRequest transitionRequest) {
		return new TaskStatusTransitionRequestResponse(
				transitionRequest.getId(),
				transitionRequest.getTask().getId(),
				transitionRequest.getRequestedBy().getId(),
				transitionRequest.getRequestedBy().getFullName(),
				transitionRequest.getFromStatus(),
				transitionRequest.getRequestedStatus(),
				transitionRequest.getDecisionStatus(),
				transitionRequest.getTaskVersion(),
				transitionRequest.getReviewedBy() == null ? null : transitionRequest.getReviewedBy().getId(),
				transitionRequest.getReviewedBy() == null ? null : transitionRequest.getReviewedBy().getFullName(),
				transitionRequest.getReviewedAt(),
				transitionRequest.getRejectionReason(),
				transitionRequest.getCreatedAt(),
				transitionRequest.getUpdatedAt()
		);
	}
}
