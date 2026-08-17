package com.annguyentien.task_management.attachment.service;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.annguyentien.task_management.attachment.dto.response.AttachmentDownloadResponse;
import com.annguyentien.task_management.attachment.dto.response.AttachmentResponse;
import com.annguyentien.task_management.attachment.entity.Attachment;
import com.annguyentien.task_management.attachment.error.AttachmentErrorCode;
import com.annguyentien.task_management.attachment.mapper.AttachmentMapper;
import com.annguyentien.task_management.attachment.repository.AttachmentRepository;
import com.annguyentien.task_management.attachment.storage.StorageOperationException;
import com.annguyentien.task_management.attachment.storage.StorageService;
import com.annguyentien.task_management.attachment.storage.StoredObject;
import com.annguyentien.task_management.attachment.storage.StorageUnavailableException;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AttachmentService {

	private static final Logger LOGGER = LoggerFactory.getLogger(AttachmentService.class);
	private static final long MAX_FILE_SIZE = 10L * 1024L * 1024L;
	private static final long MAX_ACTIVE_ATTACHMENTS = 5L;
	private static final Map<String, String> ALLOWED_TYPES = Map.of(
			"jpg", "image/jpeg",
			"png", "image/png",
			"pdf", "application/pdf",
			"docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
	);

	private final AttachmentRepository attachmentRepository;
	private final TaskRepository taskRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final CurrentUserService currentUserService;
	private final StorageService storageService;
	private final AttachmentMapper attachmentMapper;

	@Transactional
	public AttachmentResponse uploadAttachment(String taskIdValue, MultipartFile file) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		requireEditor(task, "UPLOAD");
		validateFile(file);
		if (attachmentRepository.countByTask_IdAndDeletedAtIsNull(task.getId()) >= MAX_ACTIVE_ATTACHMENTS) {
			throw new TaskManagementException(AttachmentErrorCode.ATTACHMENT_LIMIT_EXCEEDED);
		}

		User uploader = findCurrentUser();
		String originalFilename = originalFilename(file);
		String extension = extension(originalFilename);
		String objectName = "tasks/" + task.getId() + "/" + UUID.randomUUID() + "." + extension;
		StoredObject storedObject;
		try (InputStream inputStream = file.getInputStream()) {
			storedObject = storageService.upload(objectName, inputStream, file.getSize(), file.getContentType());
		}
		catch (IOException | StorageUnavailableException exception) {
			LOGGER.error("Attachment upload failed for Task {}.", task.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE);
		}
		catch (StorageOperationException exception) {
			LOGGER.error("Attachment upload failed for Task {}.", task.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE);
		}

		Attachment attachment = new Attachment(
				task,
				uploader,
				originalFilename,
				storedObject.storedFilename(),
				storedObject.fileUrl(),
				file.getSize(),
				file.getContentType(),
				storedObject.storageProvider()
		);
		try {
			return attachmentMapper.toResponse(attachmentRepository.saveAndFlush(attachment));
		}
		catch (RuntimeException persistenceFailure) {
			compensateUpload(storedObject.storedFilename(), task.getId());
			throw persistenceFailure;
		}
	}

	@Transactional(readOnly = true)
	public List<AttachmentResponse> getTaskAttachments(String taskIdValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		requireMembership(task, "VIEW");
		return attachmentRepository.findAllByTask_IdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(task.getId()).stream()
				.map(attachmentMapper::toResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public AttachmentDownloadResponse getDownload(String attachmentIdValue) {
		Attachment attachment = findActiveAttachment(parseId(attachmentIdValue, "attachment_id"));
		requireMembership(attachment.getTask(), "DOWNLOAD");
		try {
			return new AttachmentDownloadResponse(
					storageService.createDownloadUrl(attachment.getStoredFilename()),
					attachmentMapper.toResponse(attachment)
			);
		}
		catch (StorageUnavailableException exception) {
			LOGGER.error("Attachment download URL creation failed for Attachment {}.", attachment.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE);
		}
		catch (StorageOperationException exception) {
			LOGGER.error("Attachment download URL creation failed for Attachment {}.", attachment.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE);
		}
	}

	@Transactional
	public void deleteAttachment(String attachmentIdValue) {
		Attachment attachment = attachmentRepository.findActiveByIdForUpdate(parseId(attachmentIdValue, "attachment_id"))
				.orElseThrow(this::attachmentNotFound);
		requireEditor(attachment.getTask(), "DELETE");
		try {
			storageService.delete(attachment.getStoredFilename());
		}
		catch (StorageUnavailableException exception) {
			LOGGER.error("Attachment storage delete unavailable for Attachment {}.", attachment.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_UNAVAILABLE);
		}
		catch (StorageOperationException exception) {
			LOGGER.error("Attachment storage delete failed for Attachment {}.", attachment.getId(), exception);
			throw new TaskManagementException(AttachmentErrorCode.STORAGE_DELETE_FAILED);
		}
		Instant deletedAt = Instant.now();
		attachment.setDeletedAt(deletedAt);
		attachment.setStorageDeletedAt(deletedAt);
		attachment.setStorageCleanupNextAttemptAt(null);
		attachment.setStorageCleanupClaimedAt(null);
		attachment.setStorageCleanupError(null);
		attachmentRepository.saveAndFlush(attachment);
	}

	private void validateFile(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_REQUIRED);
		}
		if (file.getSize() > MAX_FILE_SIZE) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_SIZE_EXCEEDED);
		}
		String filename = originalFilename(file);
		String extension = extension(filename);
		String expectedContentType = ALLOWED_TYPES.get(extension);
		if (expectedContentType == null || !expectedContentType.equalsIgnoreCase(file.getContentType())) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_TYPE_NOT_ALLOWED);
		}
	}

	private String originalFilename(MultipartFile file) {
		String value = file.getOriginalFilename();
		if (value == null || value.isBlank()) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_REQUIRED);
		}
		String normalized = value.replace('\\', '/');
		String filename = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
		if (filename.isEmpty()) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_REQUIRED);
		}
		if (filename.length() > 255) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_TYPE_NOT_ALLOWED);
		}
		return filename;
	}

	private String extension(String filename) {
		int separator = filename.lastIndexOf('.');
		if (separator < 1 || separator == filename.length() - 1) {
			throw new TaskManagementException(AttachmentErrorCode.FILE_TYPE_NOT_ALLOWED);
		}
		return filename.substring(separator + 1).toLowerCase(Locale.ROOT);
	}

	private Task findActiveTask(UUID taskId) {
		return taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)
				.orElseThrow(this::taskNotFound);
	}

	private Task findActiveTaskForUpdate(UUID taskId) {
		return taskRepository.findActiveByIdForUpdate(taskId)
				.orElseThrow(this::taskNotFound);
	}

	private Attachment findActiveAttachment(UUID attachmentId) {
		return attachmentRepository.findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(attachmentId)
				.orElseThrow(this::attachmentNotFound);
	}

	private ProjectMember requireMembership(Task task, String action) {
		return projectMemberRepository.findByProject_IdAndUser_Id(task.getProject().getId(), currentUserService.getCurrentUserId())
				.orElseThrow(() -> forbidden(action));
	}

	private void requireEditor(Task task, String action) {
		ProjectMember member = requireMembership(task, action);
		if (member.getRole() == ProjectRole.VIEWER) {
			throw forbidden(action);
		}
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.filter(User::isActive)
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private UUID parseId(String value, String field) {
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException(field, CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private void compensateUpload(String objectName, UUID taskId) {
		try {
			storageService.delete(objectName);
		}
		catch (RuntimeException compensationFailure) {
			LOGGER.error("Attachment upload compensation failed for Task {}.", taskId, compensationFailure);
		}
	}

	private TaskManagementException forbidden(String action) {
		return new TaskManagementException(
				CommonErrorCode.FORBIDDEN,
				new AuthorizationErrorDetails("ATTACHMENT", action)
		);
	}

	private TaskManagementException taskNotFound() {
		return new TaskManagementException(TaskErrorCode.TASK_NOT_FOUND, new ResourceErrorDetails("TASK"));
	}

	private TaskManagementException attachmentNotFound() {
		return new TaskManagementException(CommonErrorCode.NOT_FOUND, new ResourceErrorDetails("ATTACHMENT"));
	}
}
