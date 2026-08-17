package com.annguyentien.task_management.task.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.attachment.repository.AttachmentRepository;
import com.annguyentien.task_management.comment.repository.CommentRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.task.repository.TaskWatcherRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskCascadeCleanupService {

	private final TaskRepository taskRepository;
	private final TaskWatcherRepository taskWatcherRepository;
	private final CommentRepository commentRepository;
	private final AttachmentRepository attachmentRepository;

	@Transactional(propagation = Propagation.MANDATORY)
	public void deleteTask(Task task, Instant deletedAt) {
		taskWatcherRepository.deleteAllByTask_Id(task.getId());
		commentRepository.softDeleteActiveByTaskId(task.getId(), deletedAt);
		attachmentRepository.enqueueActiveStorageCleanupByTaskId(task.getId(), deletedAt);
		task.setDeletedAt(deletedAt);
		task.getProject().setUpdatedAt(deletedAt);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void deleteProjectTasks(Project project, Instant deletedAt) {
		UUID projectId = project.getId();
		taskWatcherRepository.deleteAllByProjectId(projectId);
		commentRepository.softDeleteActiveByProjectId(projectId, deletedAt);
		attachmentRepository.enqueueActiveStorageCleanupByProjectId(projectId, deletedAt);
		taskRepository.softDeleteActiveByProjectId(projectId, deletedAt);
	}
}
