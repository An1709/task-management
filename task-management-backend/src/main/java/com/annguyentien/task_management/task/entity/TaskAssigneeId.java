package com.annguyentien.task_management.task.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public final class TaskAssigneeId implements Serializable {

	private UUID task;
	private UUID user;

	public TaskAssigneeId() {
	}

	public TaskAssigneeId(UUID task, UUID user) {
		this.task = task;
		this.user = user;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof TaskAssigneeId that)) {
			return false;
		}
		return Objects.equals(task, that.task) && Objects.equals(user, that.user);
	}

	@Override
	public int hashCode() {
		return Objects.hash(task, user);
	}
}
