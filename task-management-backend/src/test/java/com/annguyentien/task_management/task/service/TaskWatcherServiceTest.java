package com.annguyentien.task_management.task.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.service.ProjectAccessService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.dto.response.TaskResponse;
import com.annguyentien.task_management.task.dto.response.TaskWatcherResponse;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.entity.TaskWatcher;
import com.annguyentien.task_management.task.mapper.TaskMapper;
import com.annguyentien.task_management.task.repository.TaskAssigneeRepository;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.task.repository.TaskWatcherRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class TaskWatcherServiceTest {

	@Mock
	private TaskRepository taskRepository;
	@Mock
	private TaskAssigneeRepository taskAssigneeRepository;
	@Mock
	private TaskWatcherRepository taskWatcherRepository;
	@Mock
	private ProjectAccessService projectAccessService;
	@Mock
	private ProjectMemberRepository projectMemberRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private TaskMapper taskMapper;
	@Mock
	private TaskStateMachine taskStateMachine;
	@Mock
	private TaskAuthorizationService taskAuthorizationService;
	@Mock
	private NotificationService notificationService;
	@Mock
	private CurrentUserService currentUserService;

	private TaskService taskService;
	private Task task;
	private User member;
	private UUID taskId;
	private UUID projectId;

	@BeforeEach
	void setUp() {
		taskService = new TaskService(
				taskRepository,
				taskAssigneeRepository,
				taskWatcherRepository,
				projectAccessService,
				projectMemberRepository,
				userRepository,
				taskMapper,
				taskStateMachine,
				taskAuthorizationService,
				notificationService,
				currentUserService
		);
		taskId = UUID.randomUUID();
		projectId = UUID.randomUUID();
		member = new User("member@example.com", "hash", "Member");
		ReflectionTestUtils.setField(member, "id", UUID.randomUUID());
		User creator = new User("creator@example.com", "hash", "Creator");
		Project project = new Project("Project", null, creator);
		ReflectionTestUtils.setField(project, "id", projectId);
		task = new Task(project, "Task", null, TaskPriority.MEDIUM, creator);
		ReflectionTestUtils.setField(task, "id", taskId);
	}

	@Test
	void watchPersistsOneWatcherForTheCurrentUser() {
		givenMember(member.getId(), ProjectRole.VIEWER);
		when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
		when(taskWatcherRepository.existsByTask_IdAndUser_Id(taskId, member.getId())).thenReturn(false);
		when(userRepository.findById(member.getId())).thenReturn(Optional.of(member));
		when(taskWatcherRepository.save(any(TaskWatcher.class))).thenAnswer(invocation -> invocation.getArgument(0));
		TaskWatcherResponse response = new TaskWatcherResponse(UUID.randomUUID(), taskId, member.getId(), null);
		when(taskMapper.toResponse(any(TaskWatcher.class))).thenReturn(response);
		when(currentUserService.getCurrentUserId()).thenReturn(member.getId());

		assertThat(taskService.watchTask(taskId.toString())).isSameAs(response);
		verify(taskWatcherRepository).save(any(TaskWatcher.class));
	}

	@Test
	void taskDetailsReturnCurrentUsersWatchState() {
		givenMember(member.getId(), ProjectRole.VIEWER);
		givenTaskDetails(member.getId(), true);
		TaskResponse response = response(true);
		when(taskMapper.toResponse(eq(task), anyList(), anyList(), anyBoolean(), anyBoolean(), eq(true))).thenReturn(response);

		assertThat(taskService.getTask(taskId.toString()).isWatching()).isTrue();
	}

	@Test
	void unwatchRemovesWatcherAndSubsequentTaskDetailsReturnFalse() {
		givenMember(member.getId(), ProjectRole.VIEWER);
		when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
		when(currentUserService.getCurrentUserId()).thenReturn(member.getId());
		TaskWatcher watcher = new TaskWatcher(task, member);
		when(taskWatcherRepository.findByTask_IdAndUser_Id(taskId, member.getId())).thenReturn(Optional.of(watcher));
		taskService.unwatchTask(taskId.toString());
		verify(taskWatcherRepository).delete(watcher);

		givenTaskDetails(member.getId(), false);
		TaskResponse response = response(false);
		when(taskMapper.toResponse(eq(task), anyList(), anyList(), anyBoolean(), anyBoolean(), eq(false))).thenReturn(response);
		assertThat(taskService.getTask(taskId.toString()).isWatching()).isFalse();
	}

	@Test
	void twoUsersReceiveIndependentWatchStates() {
		UUID secondUserId = UUID.randomUUID();
		givenMember(member.getId(), ProjectRole.VIEWER);
		givenTaskDetails(member.getId(), true);
		when(taskMapper.toResponse(eq(task), anyList(), anyList(), anyBoolean(), anyBoolean(), eq(true))).thenReturn(response(true));
		assertThat(taskService.getTask(taskId.toString()).isWatching()).isTrue();

		User secondUser = new User("second@example.com", "hash", "Second");
		ReflectionTestUtils.setField(secondUser, "id", secondUserId);
		givenMember(secondUserId, ProjectRole.VIEWER);
		givenTaskDetails(secondUserId, false);
		when(taskMapper.toResponse(eq(task), anyList(), anyList(), anyBoolean(), anyBoolean(), eq(false))).thenReturn(response(false));
		assertThat(taskService.getTask(taskId.toString()).isWatching()).isFalse();
	}

	@Test
	void duplicateWatchDoesNotSaveAnotherWatcher() {
		givenMember(member.getId(), ProjectRole.VIEWER);
		when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
		when(currentUserService.getCurrentUserId()).thenReturn(member.getId());
		when(taskWatcherRepository.existsByTask_IdAndUser_Id(taskId, member.getId())).thenReturn(true);

		assertThatThrownBy(() -> taskService.watchTask(taskId.toString()))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(CommonErrorCode.CONFLICT);
		verify(taskWatcherRepository, never()).save(any(TaskWatcher.class));
	}

	@Test
	void outsiderCannotWatchTask() {
		when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
		when(currentUserService.getCurrentUserId()).thenReturn(member.getId());
		when(projectMemberRepository.findByProject_IdAndUser_Id(projectId, member.getId())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> taskService.watchTask(taskId.toString()))
				.isInstanceOf(TaskManagementException.class);
		verify(taskWatcherRepository, never()).save(any(TaskWatcher.class));
	}

	private void givenTaskDetails(UUID userId, boolean isWatching) {
		when(currentUserService.getCurrentUserId()).thenReturn(userId);
		when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
		when(taskWatcherRepository.existsByTask_IdAndUser_Id(taskId, userId)).thenReturn(isWatching);
		when(taskAssigneeRepository.findAllByTask_IdOrderByUser_Id(taskId)).thenReturn(List.of());
	}

	private void givenMember(UUID userId, ProjectRole role) {
		User membershipUser = member;
		if (!member.getId().equals(userId)) {
			membershipUser = new User("member-" + userId + "@example.com", "hash", "Member");
			ReflectionTestUtils.setField(membershipUser, "id", userId);
		}
		when(projectMemberRepository.findByProject_IdAndUser_Id(projectId, userId))
				.thenReturn(Optional.of(new ProjectMember(task.getProject(), membershipUser, role, member)));
	}

	private TaskResponse response(boolean isWatching) {
		return new TaskResponse(taskId, projectId, task.getTitle(), task.getDescription(), task.getStatus(), List.of(), false, true, isWatching,
				task.getPriority(), List.of(), task.getCreatedBy().getId(), null, null, null, null, task.getVersion());
	}
}
