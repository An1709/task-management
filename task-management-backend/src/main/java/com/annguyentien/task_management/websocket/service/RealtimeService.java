package com.annguyentien.task_management.websocket.service;

import java.util.UUID;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.service.ProjectAccessService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.websocket.dto.response.RealtimePermissionResponse;
import com.annguyentien.task_management.websocket.dto.response.RealtimeSubscriptionResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RealtimeService {

	private static final String PROJECT_UPDATES_SUBSCRIPTION = "project_updates";

	private final CurrentUserService currentUserService;
	private final ProjectAccessService projectAccessService;
	private final ProjectMemberRepository projectMemberRepository;

	@Transactional(readOnly = true)
	public RealtimePermissionResponse getPermission(String projectIdValue) {
		UUID projectId = parseProjectId(projectIdValue);
		authorizeSubscription(currentUserService.getCurrentUserId(), projectId);
		return new RealtimePermissionResponse(projectId, true);
	}

	@Transactional(readOnly = true)
	public RealtimeSubscriptionResponse subscribe(UUID currentUserId, String projectIdValue) {
		UUID projectId = parseProjectId(projectIdValue);
		authorizeSubscription(currentUserId, projectId);
		return new RealtimeSubscriptionResponse(projectId, PROJECT_UPDATES_SUBSCRIPTION);
	}

	@Transactional(readOnly = true)
	public Set<UUID> authorizedSubscriberIds(UUID projectId, Collection<UUID> candidateUserIds) {
		if (candidateUserIds == null || candidateUserIds.isEmpty()) {
			return Set.of();
		}
		projectAccessService.findActiveProject(projectId);
		return projectMemberRepository.findAllByProject_IdAndUser_IdIn(projectId, candidateUserIds).stream()
				.filter(member -> member.getUser().isActive())
				.map(member -> member.getUser().getId())
				.collect(Collectors.toUnmodifiableSet());
	}

	private void authorizeSubscription(UUID currentUserId, UUID projectId) {
		projectAccessService.findActiveProject(projectId);
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(projectId, currentUserId)) {
			throw projectNotFound();
		}
	}

	private UUID parseProjectId(String projectIdValue) {
		try {
			return UUID.fromString(projectIdValue);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("project_id", CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private TaskManagementException projectNotFound() {
		return new TaskManagementException(
				ProjectErrorCode.PROJECT_NOT_FOUND,
				new ResourceErrorDetails("PROJECT")
		);
	}
}
