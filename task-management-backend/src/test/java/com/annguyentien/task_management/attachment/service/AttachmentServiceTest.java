package com.annguyentien.task_management.attachment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.attachment.dto.response.AttachmentResponse;
import com.annguyentien.task_management.attachment.entity.Attachment;
import com.annguyentien.task_management.attachment.entity.StorageProvider;
import com.annguyentien.task_management.attachment.error.AttachmentErrorCode;
import com.annguyentien.task_management.attachment.mapper.AttachmentMapper;
import com.annguyentien.task_management.attachment.repository.AttachmentRepository;
import com.annguyentien.task_management.attachment.storage.StorageService;
import com.annguyentien.task_management.attachment.storage.StoredObject;
import com.annguyentien.task_management.attachment.storage.StorageUnavailableException;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private TaskRepository taskRepository;
	@Mock
	private ProjectMemberRepository projectMemberRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private CurrentUserService currentUserService;
	@Mock
	private StorageService storageService;
	@Mock
	private AttachmentMapper attachmentMapper;

	private AttachmentService attachmentService;
	private Fixture fixture;

	@BeforeEach
	void setUp() {
		attachmentService = new AttachmentService(
				attachmentRepository,
				taskRepository,
				projectMemberRepository,
				userRepository,
				currentUserService,
				storageService,
				attachmentMapper
		);
		fixture = new Fixture();
	}

	@Test
	void uploadPersistsMetadataOnlyAfterObjectStorageSucceeds() {
		fixture.stubUploadAccess(ProjectRole.EDITOR);
		MockMultipartFile file = validFile();
		AttachmentResponse response = response();
		when(storageService.upload(any(String.class), any(InputStream.class), eq(file.getSize()), eq(file.getContentType())))
				.thenReturn(new StoredObject("tasks/object.pdf", "minio://taskflow-attachments/tasks/object.pdf", StorageProvider.MINIO));
		when(attachmentRepository.saveAndFlush(any(Attachment.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(attachmentMapper.toResponse(any(Attachment.class))).thenReturn(response);

		assertThat(attachmentService.uploadAttachment(fixture.taskId().toString(), file)).isSameAs(response);
		verify(attachmentRepository).saveAndFlush(any(Attachment.class));
	}

	@Test
	void missingStorageConfigurationReturnsStorageUnavailableAndDoesNotPersistMetadata() {
		fixture.stubUploadAccess(ProjectRole.EDITOR);
		when(storageService.upload(any(String.class), any(InputStream.class), anyLong(), any(String.class)))
				.thenThrow(new StorageUnavailableException("Object storage is not configured."));

		assertStorageUnavailable(() -> attachmentService.uploadAttachment(fixture.taskId().toString(), validFile()));
		verify(attachmentRepository, never()).saveAndFlush(any(Attachment.class));
	}

	@Test
	void unreachableStorageReturnsStorageUnavailableAndDoesNotPersistMetadata() {
		fixture.stubUploadAccess(ProjectRole.EDITOR);
		when(storageService.upload(any(String.class), any(InputStream.class), anyLong(), any(String.class)))
				.thenThrow(new StorageUnavailableException("Object storage upload failed."));

		assertStorageUnavailable(() -> attachmentService.uploadAttachment(fixture.taskId().toString(), validFile()));
		verify(attachmentRepository, never()).saveAndFlush(any(Attachment.class));
	}

	@Test
	void viewerCannotUpload() {
		fixture.stubUploadAuthorization(ProjectRole.VIEWER);

		assertThatThrownBy(() -> attachmentService.uploadAttachment(fixture.taskId().toString(), validFile()))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(CommonErrorCode.FORBIDDEN);
		verify(storageService, never()).upload(any(), any(), anyLong(), any());
	}

	@Test
	void outsiderCannotListOrDownload() {
		fixture.stubViewAccess(false, ProjectRole.EDITOR);

		assertThatThrownBy(() -> attachmentService.getTaskAttachments(fixture.taskId().toString()))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(CommonErrorCode.FORBIDDEN);

		Attachment attachment = new Attachment(
				fixture.task(), fixture.user(), "document.pdf", "tasks/document.pdf",
				"minio://taskflow-attachments/tasks/document.pdf", 100L, "application/pdf", StorageProvider.MINIO
		);
		ReflectionTestUtils.setField(attachment, "id", UUID.randomUUID());
		when(attachmentRepository.findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(attachment.getId()))
				.thenReturn(Optional.of(attachment));

		assertThatThrownBy(() -> attachmentService.getDownload(attachment.getId().toString()))
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(CommonErrorCode.FORBIDDEN);
		verify(storageService, never()).createDownloadUrl(any());
	}

	private void assertStorageUnavailable(ThrowingRunnable action) {
		assertThatThrownBy(action::run)
				.isInstanceOf(TaskManagementException.class)
				.extracting(exception -> ((TaskManagementException) exception).getErrorCode())
				.isEqualTo(AttachmentErrorCode.STORAGE_UNAVAILABLE);
	}

	private MockMultipartFile validFile() {
		return new MockMultipartFile("file", "document.pdf", "application/pdf", "content".getBytes());
	}

	private AttachmentResponse response() {
		return new AttachmentResponse(UUID.randomUUID(), fixture.taskId(), fixture.userId(), "document.pdf", "tasks/object.pdf",
				"minio://taskflow-attachments/tasks/object.pdf", 7L, "application/pdf", StorageProvider.MINIO, null, null);
	}

	private final class Fixture {

		private final UUID taskId = UUID.randomUUID();
		private final UUID userId = UUID.randomUUID();
		private final Task task = newTask();
		private final User user = newUser();

		Fixture() {
			ReflectionTestUtils.setField(task, "id", taskId);
			ReflectionTestUtils.setField(task.getProject(), "id", UUID.randomUUID());
			ReflectionTestUtils.setField(user, "id", userId);
		}

		void stubUploadAccess(ProjectRole role) {
			stubUploadAuthorization(role);
			when(attachmentRepository.countByTask_IdAndDeletedAtIsNull(taskId)).thenReturn(0L);
			when(userRepository.findById(userId)).thenReturn(Optional.of(user));
		}

		void stubUploadAuthorization(ProjectRole role) {
			when(taskRepository.findActiveByIdForUpdate(taskId)).thenReturn(Optional.of(task));
			when(currentUserService.getCurrentUserId()).thenReturn(userId);
			stubMembership(true, role);
		}

		void stubViewAccess(boolean isMember, ProjectRole role) {
			when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
			when(currentUserService.getCurrentUserId()).thenReturn(userId);
			stubMembership(isMember, role);
		}

		void stubMembership(boolean isMember, ProjectRole role) {
			when(projectMemberRepository.findByProject_IdAndUser_Id(task.getProject().getId(), userId))
					.thenReturn(isMember
							? Optional.of(new ProjectMember(task.getProject(), user, role, user))
							: Optional.empty());
		}

		UUID taskId() {
			return taskId;
		}

		UUID userId() {
			return userId;
		}

		Task task() {
			return task;
		}

		User user() {
			return user;
		}

		private static User newUser() {
			return new User("member@example.com", "hash", "Member");
		}

		private static Task newTask() {
			User creator = new User("creator@example.com", "hash", "Creator");
			return new Task(new Project("Project", null, creator), "Task", null, TaskPriority.MEDIUM, creator);
		}
	}

	@FunctionalInterface
	private interface ThrowingRunnable {
		void run();
	}
}
