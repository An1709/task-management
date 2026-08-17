package com.annguyentien.task_management.member.entity;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.project.entity.Project;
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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
		name = "project_members",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_project_members_project_user",
						columnNames = {"project_id", "user_id"}
				)
		},
		indexes = {
				@Index(name = "idx_project_members_user_id", columnList = "user_id"),
				@Index(name = "idx_project_members_project_role", columnList = "project_id, role")
		}
)
public class ProjectMember {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "project_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_project_members_project_id")
	)
	private Project project;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "user_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_project_members_user_id")
	)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 20)
	private ProjectRole role;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "invited_by",
			foreignKey = @ForeignKey(name = "fk_project_members_invited_by")
	)
	private User invitedBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public ProjectMember(Project project, User user, ProjectRole role, User invitedBy) {
		this.project = project;
		this.user = user;
		this.role = role;
		this.invitedBy = invitedBy;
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
