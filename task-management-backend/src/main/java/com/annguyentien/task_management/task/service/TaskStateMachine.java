package com.annguyentien.task_management.task.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.task.entity.TaskStatus;

@Component
public class TaskStateMachine {

	private static final Map<TaskStatus, List<TaskStatus>> ALLOWED_TRANSITIONS = Map.of(
			TaskStatus.TODO, List.of(TaskStatus.IN_PROGRESS),
			TaskStatus.IN_PROGRESS, List.of(TaskStatus.TODO, TaskStatus.DONE),
			TaskStatus.DONE, List.of(TaskStatus.IN_PROGRESS)
	);

	public boolean isAllowed(TaskStatus currentStatus, TaskStatus requestedStatus) {
		return allowedNextStatuses(currentStatus).contains(requestedStatus);
	}

	public List<TaskStatus> allowedNextStatuses(TaskStatus currentStatus) {
		return ALLOWED_TRANSITIONS.getOrDefault(currentStatus, List.of());
	}
}
