package com.annguyentien.task_management.task.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.task.dto.response.TaskCreatorResponse;
import com.annguyentien.task_management.task.dto.response.TaskAssigneeResponse;
import com.annguyentien.task_management.task.dto.response.TaskResponse;
import com.annguyentien.task_management.task.dto.response.TaskWatcherResponse;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskAssignee;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskWatcher;
import com.annguyentien.task_management.member.entity.ProjectRole;

@Component
public class TaskMapper {

	public TaskResponse toResponse(
			Task task,
			List<TaskStatus> allowedNextStatuses,
			List<TaskAssigneeResponse> assignees,
			boolean canManage,
			boolean canRequestStatusTransition,
			boolean isWatching
	) {
		return new TaskResponse(
				task.getId(),
				task.getProject().getId(),
				task.getTitle(),
				task.getDescription(),
				task.getStatus(),
				allowedNextStatuses,
				canManage,
				canRequestStatusTransition,
				isWatching,
				task.getPriority(),
				assignees,
				task.getCreatedBy().getId(),
				new TaskCreatorResponse(
						task.getCreatedBy().getId(),
						task.getCreatedBy().getFullName(),
						task.getCreatedBy().getAvatarUrl()
				),
				task.getCreatedAt(),
				task.getUpdatedAt(),
				task.getDeletedAt(),
				task.getVersion()
		);
	}

	public TaskAssigneeResponse toResponse(TaskAssignee assignment, ProjectRole role) {
		return new TaskAssigneeResponse(
				assignment.getUser().getId(),
				assignment.getUser().getFullName(),
				assignment.getUser().getAvatarUrl(),
				role
		);
	}

	public TaskWatcherResponse toResponse(TaskWatcher watcher) {
		return new TaskWatcherResponse(
				watcher.getId(),
				watcher.getTask().getId(),
				watcher.getUser().getId(),
				watcher.getCreatedAt()
		);
	}
}
