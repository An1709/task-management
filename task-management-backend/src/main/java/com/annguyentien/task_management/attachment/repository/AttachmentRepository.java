package com.annguyentien.task_management.attachment.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.annguyentien.task_management.attachment.entity.Attachment;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

	@EntityGraph(attributePaths = {"task", "task.project", "uploadedBy"})
	Optional<Attachment> findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(
			UUID attachmentId
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@EntityGraph(attributePaths = {"task", "task.project", "uploadedBy"})
	@Query("""
			select attachment
			from Attachment attachment
			where attachment.id = :attachmentId
			  and attachment.deletedAt is null
			  and attachment.task.deletedAt is null
			  and attachment.task.project.deletedAt is null
			""")
	Optional<Attachment> findActiveByIdForUpdate(@Param("attachmentId") UUID attachmentId);

	@EntityGraph(attributePaths = {"uploadedBy"})
	List<Attachment> findAllByTask_IdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(UUID taskId);

	long countByTask_IdAndDeletedAtIsNull(UUID taskId);

	boolean existsByStoredFilename(String storedFilename);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Attachment attachment
			set attachment.deletedAt = :deletedAt,
			    attachment.storageCleanupNextAttemptAt = :deletedAt,
			    attachment.storageCleanupClaimedAt = null,
			    attachment.storageCleanupError = null
			where attachment.task.id = :taskId
			  and attachment.deletedAt is null
			""")
	int enqueueActiveStorageCleanupByTaskId(
			@Param("taskId") UUID taskId,
			@Param("deletedAt") Instant deletedAt
	);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Attachment attachment
			set attachment.deletedAt = :deletedAt,
			    attachment.storageCleanupNextAttemptAt = :deletedAt,
			    attachment.storageCleanupClaimedAt = null,
			    attachment.storageCleanupError = null
			where attachment.task.project.id = :projectId
			  and attachment.deletedAt is null
			""")
	int enqueueActiveStorageCleanupByProjectId(
			@Param("projectId") UUID projectId,
			@Param("deletedAt") Instant deletedAt
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select attachment
			from Attachment attachment
			where attachment.deletedAt is not null
			  and attachment.storageDeletedAt is null
			  and (attachment.storageCleanupNextAttemptAt is null
			       or attachment.storageCleanupNextAttemptAt <= :now)
			  and (attachment.storageCleanupClaimedAt is null
			       or attachment.storageCleanupClaimedAt < :staleBefore)
			order by attachment.storageCleanupNextAttemptAt asc, attachment.id asc
			""")
	List<Attachment> findDueStorageCleanupForUpdate(
			@Param("now") Instant now,
			@Param("staleBefore") Instant staleBefore,
			Pageable pageable
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select attachment from Attachment attachment where attachment.id = :attachmentId")
	Optional<Attachment> findByIdForStorageCleanupUpdate(@Param("attachmentId") UUID attachmentId);
}
