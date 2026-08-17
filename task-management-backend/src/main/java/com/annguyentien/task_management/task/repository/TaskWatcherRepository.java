package com.annguyentien.task_management.task.repository;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.task.entity.TaskWatcher;

public interface TaskWatcherRepository extends JpaRepository<TaskWatcher, UUID> {

	Optional<TaskWatcher> findByTask_IdAndUser_Id(UUID taskId, UUID userId);

	boolean existsByTask_IdAndUser_Id(UUID taskId, UUID userId);

	@Query("""
			select watcher.task.id
			from TaskWatcher watcher
			where watcher.task.id in :taskIds
			  and watcher.user.id = :userId
			""")
	List<UUID> findTaskIdsByTaskIdsAndUserId(
			@Param("taskIds") Collection<UUID> taskIds,
			@Param("userId") UUID userId
	);

	@EntityGraph(attributePaths = {"user"})
	List<TaskWatcher> findAllByTask_IdOrderByUser_Id(UUID taskId);

	void deleteAllByTask_Id(UUID taskId);

	@Modifying(flushAutomatically = true)
	@Query("""
			delete from TaskWatcher watcher
			where watcher.task.project.id = :projectId
			""")
	int deleteAllByProjectId(@Param("projectId") UUID projectId);
}
