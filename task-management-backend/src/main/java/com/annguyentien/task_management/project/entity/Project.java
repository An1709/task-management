package com.annguyentien.task_management.project.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Nationalized;

import com.annguyentien.task_management.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(
		name = "projects",
		indexes = {
				@Index(name = "idx_projects_deleted_at", columnList = "deleted_at")
		}
)
public class Project {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@NotBlank
	@Size(max = 150)
	@Column(name = "name", nullable = false, length = 150)
	@Nationalized
	@lombok.Setter
	private String name;

	@Lob
	@Column(name = "description")
	@Nationalized
	@lombok.Setter
	private String description;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "created_by",
			nullable = false,
			updatable = false,
			foreignKey = @ForeignKey(name = "fk_projects_created_by")
	)
	private User createdBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	@lombok.Setter
	private Instant updatedAt;

	@Column(name = "deleted_at")
	@lombok.Setter
	private Instant deletedAt;

	public Project(String name, String description, User createdBy) {
		this.name = name;
		this.description = description;
		this.createdBy = createdBy;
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
