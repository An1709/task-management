package com.annguyentien.task_management.task.entity;

import java.time.Instant;

import com.annguyentien.task_management.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@IdClass(TaskAssigneeId.class)
@Table(name = "task_assignees")
public class TaskAssignee {

	@Id
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "task_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_task_assignees_task_id")
	)
	private Task task;

	@Id
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "user_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_task_assignees_user_id")
	)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "assigned_by",
			foreignKey = @ForeignKey(name = "fk_task_assignees_assigned_by")
	)
	private User assignedBy;

	@Column(name = "assigned_at", nullable = false, updatable = false)
	private Instant assignedAt;

	public TaskAssignee(Task task, User user, User assignedBy, Instant assignedAt) {
		this.task = task;
		this.user = user;
		this.assignedBy = assignedBy;
		this.assignedAt = assignedAt;
	}
}
