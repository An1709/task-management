package com.annguyentien.task_management.attachment.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Nationalized;

import com.annguyentien.task_management.task.entity.Task;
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
import jakarta.persistence.Lob;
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
		name = "attachments",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_attachments_stored_filename",
						columnNames = "stored_filename"
				)
		},
		indexes = {
				@Index(
						name = "idx_attachments_task_id",
						columnList = "task_id"
				)
		}
)
public class Attachment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "task_id",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_attachments_task_id")
	)
	private Task task;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "uploaded_by",
			nullable = false,
			foreignKey = @ForeignKey(name = "fk_attachments_uploaded_by")
	)
	private User uploadedBy;

	@Nationalized
	@Column(name = "original_filename", nullable = false, length = 255)
	private String originalFilename;

	@Column(name = "stored_filename", nullable = false, length = 255)
	private String storedFilename;

	@Lob
	@Column(name = "file_url", nullable = false)
	private String fileUrl;

	@Column(name = "file_size", nullable = false)
	private long fileSize;

	@Column(name = "content_type", nullable = false, length = 100)
	private String contentType;

	@Enumerated(EnumType.STRING)
	@ColumnDefault("'MINIO'")
	@Column(name = "storage_provider", nullable = false, length = 30)
	private StorageProvider storageProvider = StorageProvider.MINIO;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	@Column(name = "storage_deleted_at")
	private Instant storageDeletedAt;

	@ColumnDefault("0")
	@Column(name = "storage_cleanup_attempt_count", nullable = false)
	private int storageCleanupAttemptCount;

	@Column(name = "storage_cleanup_next_attempt_at")
	private Instant storageCleanupNextAttemptAt;

	@Column(name = "storage_cleanup_claimed_at")
	private Instant storageCleanupClaimedAt;

	@Nationalized
	@Column(name = "storage_cleanup_error", length = 500)
	private String storageCleanupError;

	public Attachment(
			Task task,
			User uploadedBy,
			String originalFilename,
			String storedFilename,
			String fileUrl,
			long fileSize,
			String contentType,
			StorageProvider storageProvider
	) {
		this.task = task;
		this.uploadedBy = uploadedBy;
		this.originalFilename = originalFilename;
		this.storedFilename = storedFilename;
		this.fileUrl = fileUrl;
		this.fileSize = fileSize;
		this.contentType = contentType;
		this.storageProvider = storageProvider;
	}

	@PrePersist
	void prePersist() {
		if (storageProvider == null) {
			storageProvider = StorageProvider.MINIO;
		}
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
