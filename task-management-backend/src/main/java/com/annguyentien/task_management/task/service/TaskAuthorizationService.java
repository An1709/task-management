package com.annguyentien.task_management.task.service;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskAuthorizationService {

	private final ProjectMemberRepository projectMemberRepository;

	public boolean canManageTask(Task task, User currentUser) {
		return findActiveMembership(task, currentUser)
				.map(membership -> canManageTask(task, membership))
				.orElse(false);
	}

	public boolean canManageTask(Task task, ProjectMember membership) {
		return membership != null
				&& (membership.getRole() == ProjectRole.OWNER
						|| task.getCreatedBy().getId().equals(membership.getUser().getId()));
	}

	public void requireTaskManager(Task task, User currentUser, String action) {
		ProjectMember membership = requireActiveProjectMember(task, currentUser);
		if (!canManageTask(task, membership)) {
			throw new TaskManagementException(CommonErrorCode.FORBIDDEN, new AuthorizationErrorDetails("TASK", action));
		}
	}

	public void requireTaskManager(Task task, User currentUser) {
		requireTaskManager(task, currentUser, "MANAGE");
	}

	public boolean canRequestStatusTransition(Task task, User currentUser) {
		return findActiveMembership(task, currentUser)
				.map(membership -> !canManageTask(task, membership))
				.orElse(false);
	}

	public boolean canRequestStatusTransition(Task task, ProjectMember membership) {
		return membership != null && !canManageTask(task, membership);
	}

	public ProjectMember requireActiveProjectMember(Task task, User currentUser) {
		return findActiveMembership(task, currentUser)
				.orElseThrow(() -> new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND));
	}

	public void requireStatusTransitionRequester(Task task, User currentUser) {
		ProjectMember membership = requireActiveProjectMember(task, currentUser);
		if (!canRequestStatusTransition(task, membership)) {
			throw new TaskManagementException(
					CommonErrorCode.FORBIDDEN,
					new AuthorizationErrorDetails("TASK", "REQUEST_STATUS_TRANSITION")
			);
		}
	}

	private java.util.Optional<ProjectMember> findActiveMembership(Task task, User currentUser) {
		return projectMemberRepository.findByProject_IdAndUser_Id(task.getProject().getId(), currentUser.getId());
	}
}
