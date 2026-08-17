package com.annguyentien.task_management.auth.entity;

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
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
		name = "refresh_tokens",
		uniqueConstraints = {
				@UniqueConstraint(name = "uk_refresh_tokens_token_hash", columnNames = "token_hash")
		},
		indexes = {
				@Index(name = "idx_refresh_tokens_token_hash", columnList = "token_hash"),
				@Index(name = "idx_refresh_tokens_user_revoked_expires", columnList = "user_id, revoked_at, expires_at"),
				@Index(name = "idx_refresh_tokens_expires_at", columnList = "expires_at"),
				@Index(name = "idx_refresh_tokens_session_id", columnList = "session_id"),
				@Index(name = "idx_refresh_tokens_family_id", columnList = "family_id"),
				@Index(name = "idx_refresh_tokens_user_session_family_revoked", columnList = "user_id, session_id, family_id, revoked_at")
		}
)
public class RefreshToken {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "user_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_refresh_tokens_user_id")
	)
	private User user;

	@Column(name = "token_hash", nullable = false, length = 255)
	private String tokenHash;

	@Column(name = "session_id", nullable = false, updatable = false)
	private UUID sessionId;

	@Column(name = "family_id", nullable = false, updatable = false)
	private UUID familyId;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "compromised_at")
	private Instant compromisedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "replaced_by_token_id",
			foreignKey = @ForeignKey(name = "fk_refresh_tokens_replaced_by_token_id")
	)
	private RefreshToken replacedByToken;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "created_by_ip", length = 45)
	private String createdByIp;

	@Column(name = "user_agent")
	private String userAgent;

	public RefreshToken(User user, String tokenHash, Instant expiresAt, UUID sessionId, UUID familyId) {
		this.user = user;
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
		this.sessionId = sessionId;
		this.familyId = familyId;
	}

	@PrePersist
	void prePersist() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
