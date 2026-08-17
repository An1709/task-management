package com.annguyentien.task_management.task.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.dto.request.CreateTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.dto.request.ReviewTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionDecision;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionRequest;
import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.task.repository.TaskStatusTransitionRequestRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class TaskStatusTransitionRequestServiceTest {

	@Mock private TaskRepository taskRepository;
	@Mock private TaskStatusTransitionRequestRepository transitionRequestRepository;
	@Mock private ProjectMemberRepository projectMemberRepository;
	@Mock private UserRepository userRepository;
	@Mock private TaskAuthorizationService taskAuthorizationService;
	@Mock private TaskStateMachine taskStateMachine;
	@Mock private NotificationService notificationService;
	@Mock private CurrentUserService currentUserService;

	private TaskStatusTransitionRequestService service;
	private User creator;
	private Project project;
	private Task task;
	private UUID taskId;

	@BeforeEach
	void setUp() {
		service = new TaskStatusTransitionRequestService(
				taskRepository,
				transitionRequestRepository,
				projectMemberRepository,
				userRepository,
				taskAuthorizationService,
				taskStateMachine,
				notificationService,
				currentUserService
		);
		creator = user("creator@example.com", "Creator");
		project = new Project("Project", null, creator);
		ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
		task = new Task(project, "Task", null, TaskPriority.MEDIUM, creator);
		taskId = UUID.randomUUID();
		ReflectionTestUtils.setField(task, "id", taskId);
		ReflectionTestUtils.setField(task, "version", 3L);
		when(currentUserService.getCurrentUserId()).thenReturn(creator.getId());
		when(userRepository.findById(creator.getId())).thenReturn(Optional.of(creator));
	}

	@Test
	void activeNonManagerCanCreateAValidTransitionRequest() {
		givenLockedTask();
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).thenReturn(true);
		when(transitionRequestRepository.existsByTask_IdAndRequestedBy_IdAndRequestedStatusAndDecisionStatus(
				taskId, creator.getId(), TaskStatus.IN_PROGRESS, TaskStatusTransitionDecision.PENDING
		)).thenReturn(false);
		when(transitionRequestRepository.saveAndFlush(any(TaskStatusTransitionRequest.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.createRequest(taskId.toString(), new CreateTaskStatusTransitionRequest("IN_PROGRESS", 3L));

		assertThat(response.fromStatus()).isEqualTo(TaskStatus.TODO);
		assertThat(response.requestedStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
		assertThat(response.taskVersion()).isEqualTo(3L);
		verify(taskAuthorizationService).requireStatusTransitionRequester(task, creator);
	}

	@Test
	void invalidTransitionIsRejectedBeforePersistence() {
		givenLockedTask();
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.DONE)).thenReturn(false);

		assertError(TaskErrorCode.INVALID_TASK_STATUS_TRANSITION, () -> service.createRequest(
				taskId.toString(), new CreateTaskStatusTransitionRequest("DONE", 3L)
		));
		verify(transitionRequestRepository, never()).saveAndFlush(any());
	}

	@Test
	void duplicatePendingRequestIsRejected() {
		givenLockedTask();
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).thenReturn(true);
		when(transitionRequestRepository.existsByTask_IdAndRequestedBy_IdAndRequestedStatusAndDecisionStatus(
				taskId, creator.getId(), TaskStatus.IN_PROGRESS, TaskStatusTransitionDecision.PENDING
		)).thenReturn(true);

		assertError(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_ALREADY_PENDING, () -> service.createRequest(
				taskId.toString(), new CreateTaskStatusTransitionRequest("IN_PROGRESS", 3L)
		));
	}

	@Test
	void staleExpectedVersionIsRejected() {
		givenLockedTask();

		assertError(TaskErrorCode.TASK_VERSION_CONFLICT, () -> service.createRequest(
				taskId.toString(), new CreateTaskStatusTransitionRequest("IN_PROGRESS", 2L)
		));
	}

	@Test
	void managerApprovalUpdatesTaskAndRequestAtomically() {
		TaskStatusTransitionRequest request = pendingRequest();
		givenReview(request);
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).thenReturn(true);

		var response = service.approveRequest(request.getId().toString());

		assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
		assertThat(response.decisionStatus()).isEqualTo(TaskStatusTransitionDecision.APPROVED);
		verify(taskRepository).saveAndFlush(task);
		verify(transitionRequestRepository).saveAndFlush(request);
		verify(notificationService).notifyTaskStatusTransitionApproved(request);
		verify(notificationService).notifyTaskStatusChanged(task);
	}

	@Test
	void nonManagerCannotApproveRequest() {
		TaskStatusTransitionRequest request = pendingRequest();
		givenReview(request);
		org.mockito.Mockito.doThrow(new TaskManagementException(CommonErrorCode.FORBIDDEN))
				.when(taskAuthorizationService).requireTaskManager(task, creator, "APPROVE_STATUS_TRANSITION_REQUEST");

		assertError(CommonErrorCode.FORBIDDEN, () -> service.approveRequest(request.getId().toString()));
		verify(taskRepository, never()).saveAndFlush(task);
	}

	@Test
	void rejectionPreservesTaskStatusAndStoresReason() {
		TaskStatusTransitionRequest request = pendingRequest();
		givenReview(request);

		var response = service.rejectRequest(request.getId().toString(), new ReviewTaskStatusTransitionRequest("Needs more detail."));

		assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
		assertThat(response.decisionStatus()).isEqualTo(TaskStatusTransitionDecision.REJECTED);
		assertThat(response.rejectionReason()).isEqualTo("Needs more detail.");
		verify(notificationService).notifyTaskStatusTransitionRejected(request);
	}

	@Test
	void doubleApprovalOnlyAllowsOneSuccess() {
		TaskStatusTransitionRequest request = pendingRequest();
		givenReview(request);
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).thenReturn(true);
		service.approveRequest(request.getId().toString());

		assertError(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_ALREADY_REVIEWED,
				() -> service.approveRequest(request.getId().toString()));
	}

	@Test
	void staleApprovalReturnsConflictWithoutChangingTask() {
		TaskStatusTransitionRequest request = pendingRequest();
		ReflectionTestUtils.setField(task, "version", 4L);
		givenReview(request);

		assertError(TaskErrorCode.TASK_STATUS_TRANSITION_REQUEST_STALE, () -> service.approveRequest(request.getId().toString()));
		assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
		verify(taskRepository, never()).saveAndFlush(task);
	}

	@Test
	void requestNotificationRecipientsAreDeduplicatedForOwnerCreator() {
		givenLockedTask();
		when(taskStateMachine.isAllowed(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).thenReturn(true);
		when(transitionRequestRepository.existsByTask_IdAndRequestedBy_IdAndRequestedStatusAndDecisionStatus(
				taskId, creator.getId(), TaskStatus.IN_PROGRESS, TaskStatusTransitionDecision.PENDING
		)).thenReturn(false);
		when(transitionRequestRepository.saveAndFlush(any(TaskStatusTransitionRequest.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		ProjectMember membership = new ProjectMember(project, creator, ProjectRole.OWNER, creator);
		when(projectMemberRepository.findByProject_IdAndRole(project.getId(), ProjectRole.OWNER)).thenReturn(Optional.of(membership));
		when(projectMemberRepository.findByProject_IdAndUser_Id(project.getId(), creator.getId())).thenReturn(Optional.of(membership));

		service.createRequest(taskId.toString(), new CreateTaskStatusTransitionRequest("IN_PROGRESS", 3L));

		ArgumentCaptor<List<User>> recipients = ArgumentCaptor.forClass(List.class);
		verify(notificationService).notifyTaskStatusTransitionRequested(any(), recipients.capture());
		assertThat(recipients.getValue()).containsExactly(creator);
	}

	private void givenLockedTask() {
		when(taskRepository.findActiveByIdForUpdate(taskId)).thenReturn(Optional.of(task));
	}

	private TaskStatusTransitionRequest pendingRequest() {
		TaskStatusTransitionRequest request = new TaskStatusTransitionRequest(task, creator, TaskStatus.IN_PROGRESS);
		ReflectionTestUtils.setField(request, "id", UUID.randomUUID());
		return request;
	}

	private void givenReview(TaskStatusTransitionRequest request) {
		when(transitionRequestRepository.findByIdForUpdate(request.getId())).thenReturn(Optional.of(request));
		givenLockedTask();
	}

	private void assertError(com.annguyentien.task_management.common.error.ErrorCode expected, Runnable action) {
		assertThatThrownBy(action::run)
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(expected);
	}

	private User user(String email, String fullName) {
		User user = new User(email, "hash", fullName);
		ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
		return user;
	}
}
