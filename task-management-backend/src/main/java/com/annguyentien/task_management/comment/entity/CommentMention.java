package com.annguyentien.task_management.comment.entity;

import java.time.Instant;
import java.util.UUID;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(
		name = "comment_mentions",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_comment_mentions_comment_user",
						columnNames = {"comment_id", "mentioned_user_id"}
				)
		},
		indexes = {
				@Index(name = "idx_comment_mentions_mentioned_user_id", columnList = "mentioned_user_id")
		}
)
public class CommentMention {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "comment_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_comment_mentions_comment_id")
	)
	private Comment comment;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "mentioned_user_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_comment_mentions_user_id")
	)
	private User mentionedUser;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	public CommentMention(Comment comment, User mentionedUser) {
		this.comment = comment;
		this.mentionedUser = mentionedUser;
	}

	@PrePersist
	void prePersist() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
