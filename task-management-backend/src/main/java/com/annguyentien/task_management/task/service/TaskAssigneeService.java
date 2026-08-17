package com.annguyentien.task_management.task.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.task.repository.TaskAssigneeRepository;
import com.annguyentien.task_management.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskAssigneeService {

	private final TaskAssigneeRepository taskAssigneeRepository;
	private final TaskRepository taskRepository;

	@Transactional
	public void removeActiveAssignmentsForProjectMember(UUID projectId, UUID userId) {
		List<UUID> affectedTaskIds = taskAssigneeRepository.findActiveTaskIdsByProjectIdAndUserId(projectId, userId);
		taskAssigneeRepository.deleteActiveByProjectIdAndUserId(projectId, userId);
		touchAffectedTasks(affectedTaskIds);
	}

	@Transactional
	public void removeActiveAssignmentsForInactiveUser(UUID userId) {
		List<UUID> affectedTaskIds = taskAssigneeRepository.findActiveTaskIdsByUserId(userId);
		taskAssigneeRepository.deleteActiveByUserId(userId);
		touchAffectedTasks(affectedTaskIds);
	}

	private void touchAffectedTasks(List<UUID> affectedTaskIds) {
		if (!affectedTaskIds.isEmpty()) {
			taskRepository.touchActiveTasks(affectedTaskIds, Instant.now());
		}
	}
}
