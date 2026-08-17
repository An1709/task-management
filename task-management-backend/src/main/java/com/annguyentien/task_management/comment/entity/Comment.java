package com.annguyentien.task_management.comment.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Nationalized;

import com.annguyentien.task_management.task.entity.Task;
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
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
		name = "comments",
		indexes = {
				@Index(
						name = "idx_comments_task_created_at",
						columnList = "task_id, created_at"
				),
				@Index(
						name = "idx_comments_parent_created_at",
						columnList = "parent_comment_id, created_at"
				)
		}
)
public class Comment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "task_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_comments_task_id")
	)
	private Task task;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "author_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_comments_author_id")
	)
	private User author;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "parent_comment_id",
			foreignKey = @ForeignKey(name = "fk_comments_parent_comment_id")
	)
	private Comment parent;

	@NotBlank
	@Size(max = 5000)
	@Lob
	@Column(name = "content", nullable = false)
	@Nationalized
	private String content;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	public Comment(Task task, User author, String content) {
		this(task, author, null, content);
	}

	public Comment(Task task, User author, Comment parent, String content) {
		this.task = task;
		this.author = author;
		this.parent = parent;
		this.content = content;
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
