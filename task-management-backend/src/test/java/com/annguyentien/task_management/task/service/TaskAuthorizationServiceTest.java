package com.annguyentien.task_management.task.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.user.entity.User;

@ExtendWith(MockitoExtension.class)
class TaskAuthorizationServiceTest {

	@Mock
	private ProjectMemberRepository projectMemberRepository;

	private TaskAuthorizationService authorizationService;
	private Project project;
	private Task task;
	private User owner;
	private User creator;
	private User editor;
	private User viewer;
	private User outsider;

	@BeforeEach
	void setUp() {
		authorizationService = new TaskAuthorizationService(projectMemberRepository);
		owner = user("owner@example.com", "Owner");
		creator = user("creator@example.com", "Creator");
		editor = user("editor@example.com", "Editor");
		viewer = user("viewer@example.com", "Viewer");
		outsider = user("outsider@example.com", "Outsider");
		project = new Project("Project", null, owner);
		ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
		task = new Task(project, "Task", null, TaskPriority.MEDIUM, creator);
	}

	@Test
	void currentProjectOwnerCanManageAUsersTask() {
		givenMembership(owner, ProjectRole.OWNER);

		assertThat(authorizationService.canManageTask(task, owner)).isTrue();
		assertThat(authorizationService.canRequestStatusTransition(task, owner)).isFalse();
		authorizationService.requireTaskManager(task, owner, "UPDATE");
	}

	@Test
	void activeTaskCreatorCanManageWhileViewer() {
		givenMembership(creator, ProjectRole.VIEWER);

		assertThat(authorizationService.canManageTask(task, creator)).isTrue();
		assertThat(authorizationService.canRequestStatusTransition(task, creator)).isFalse();
		authorizationService.requireTaskManager(task, creator, "DELETE");
	}

	@Test
	void nonCreatorEditorCannotManageTask() {
		givenMembership(editor, ProjectRole.EDITOR);

		assertForbidden(editor, "UPDATE");
	}

	@Test
	void nonCreatorViewerCannotManageTask() {
		givenMembership(viewer, ProjectRole.VIEWER);

		assertForbidden(viewer, "DELETE");
	}

	@Test
	void nonManagerAssigneeCannotManageTask() {
		givenMembership(editor, ProjectRole.EDITOR);

		assertForbidden(editor, "CHANGE_STATUS");
	}

	@Test
	void nonManagerWatcherCannotManageTask() {
		givenMembership(viewer, ProjectRole.VIEWER);

		assertForbidden(viewer, "UPDATE");
	}

	@Test
	void creatorWhoLeftProjectCannotManageTask() {
		when(projectMemberRepository.findByProject_IdAndUser_Id(project.getId(), creator.getId()))
				.thenReturn(Optional.empty());

		assertThat(authorizationService.canManageTask(task, creator)).isFalse();
		assertThat(authorizationService.canRequestStatusTransition(task, creator)).isFalse();
		assertThatThrownBy(() -> authorizationService.requireTaskManager(task, creator, "DELETE"))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(ProjectErrorCode.PROJECT_NOT_FOUND);
	}

	@Test
	void outsiderCannotManageOrRequestStatusTransition() {
		when(projectMemberRepository.findByProject_IdAndUser_Id(project.getId(), outsider.getId()))
				.thenReturn(Optional.empty());

		assertThat(authorizationService.canManageTask(task, outsider)).isFalse();
		assertThat(authorizationService.canRequestStatusTransition(task, outsider)).isFalse();
		assertThatThrownBy(() -> authorizationService.requireTaskManager(task, outsider, "CHANGE_STATUS"))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(ProjectErrorCode.PROJECT_NOT_FOUND);
	}

	private void assertForbidden(User actor, String action) {
		assertThat(authorizationService.canManageTask(task, actor)).isFalse();
		assertThat(authorizationService.canRequestStatusTransition(task, actor)).isTrue();
		assertThatThrownBy(() -> authorizationService.requireTaskManager(task, actor, action))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(CommonErrorCode.FORBIDDEN);
	}

	private void givenMembership(User user, ProjectRole role) {
		when(projectMemberRepository.findByProject_IdAndUser_Id(project.getId(), user.getId()))
				.thenReturn(Optional.of(new ProjectMember(project, user, role, owner)));
	}

	private User user(String email, String fullName) {
		User user = new User(email, "hash", fullName);
		ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
		return user;
	}
}
