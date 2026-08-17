package com.annguyentien.task_management.task.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.task.entity.Task;

import jakarta.persistence.LockModeType;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {

	Optional<Task> findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(UUID taskId);

	Optional<Task> findByProject_IdAndTitleAndDeletedAtIsNull(UUID projectId, String title);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select task
			from Task task
			where task.id = :taskId
			  and task.deletedAt is null
			  and task.project.deletedAt is null
			""")
	Optional<Task> findActiveByIdForUpdate(@Param("taskId") UUID taskId);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Task task
			set task.updatedAt = :updatedAt,
			    task.version = task.version + 1
			where task.id in :taskIds
			  and task.deletedAt is null
			""")
	int touchActiveTasks(
			@Param("taskIds") java.util.Collection<UUID> taskIds,
			@Param("updatedAt") Instant updatedAt
	);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Task task
			set task.deletedAt = :deletedAt,
			    task.updatedAt = :deletedAt,
			    task.version = task.version + 1
			where task.project.id = :projectId
			  and task.deletedAt is null
			""")
	int softDeleteActiveByProjectId(
			@Param("projectId") UUID projectId,
			@Param("deletedAt") Instant deletedAt
	);
}
