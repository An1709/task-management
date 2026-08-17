package com.annguyentien.task_management.task.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Nationalized;

import com.annguyentien.task_management.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
		name = "task_status_transition_requests",
		indexes = {
				@Index(
						name = "idx_task_status_transition_requests_task_decision_created_at",
						columnList = "task_id, decision_status, created_at"
				),
				@Index(
						name = "idx_task_status_transition_requests_requested_by_created_at",
						columnList = "requested_by, created_at"
				)
		}
)
public class TaskStatusTransitionRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "task_id", nullable = false, foreignKey = @ForeignKey(name = "fk_task_status_transition_requests_task_id"))
	private Task task;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "requested_by", nullable = false, foreignKey = @ForeignKey(name = "fk_task_status_transition_requests_requested_by"))
	private User requestedBy;

	@Enumerated(EnumType.STRING)
	@Column(name = "from_status", nullable = false, length = 30)
	private TaskStatus fromStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "requested_status", nullable = false, length = 30)
	private TaskStatus requestedStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "decision_status", nullable = false, length = 20)
	private TaskStatusTransitionDecision decisionStatus = TaskStatusTransitionDecision.PENDING;

	@Column(name = "task_version", nullable = false)
	private long taskVersion;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "reviewed_by", foreignKey = @ForeignKey(name = "fk_task_status_transition_requests_reviewed_by"))
	private User reviewedBy;

	@Column(name = "reviewed_at")
	private Instant reviewedAt;

	@Nationalized
	@Column(name = "rejection_reason", length = 500)
	private String rejectionReason;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public TaskStatusTransitionRequest(Task task, User requestedBy, TaskStatus requestedStatus) {
		this.task = task;
		this.requestedBy = requestedBy;
		this.fromStatus = task.getStatus();
		this.requestedStatus = requestedStatus;
		this.taskVersion = task.getVersion();
	}

	@PrePersist
	void prePersist() {
		Instant now = Instant.now();
		if (createdAt == null) {
			createdAt = now;
		}
		if (updatedAt == null) {
			updatedAt = now;
		}
	}

	@PreUpdate
	void preUpdate() {
		updatedAt = Instant.now();
	}
}
