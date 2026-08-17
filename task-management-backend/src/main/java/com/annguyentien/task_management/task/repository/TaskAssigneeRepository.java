package com.annguyentien.task_management.task.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.task.entity.TaskAssignee;
import com.annguyentien.task_management.task.entity.TaskAssigneeId;

public interface TaskAssigneeRepository extends JpaRepository<TaskAssignee, TaskAssigneeId> {

	@EntityGraph(attributePaths = "user")
	List<TaskAssignee> findAllByTask_IdOrderByUser_Id(UUID taskId);

	@EntityGraph(attributePaths = "user")
	List<TaskAssignee> findAllByTask_IdInOrderByTask_IdAscUser_IdAsc(Collection<UUID> taskIds);

	@Modifying(flushAutomatically = true)
	@Query("""
			delete from TaskAssignee assignment
			where assignment.task.id = :taskId
			  and assignment.user.id in :userIds
			""")
	int deleteByTaskIdAndUserIds(
			@Param("taskId") UUID taskId,
			@Param("userIds") Collection<UUID> userIds
	);

	@Query("""
			select distinct assignment.task.id
			from TaskAssignee assignment
			where assignment.task.project.id = :projectId
			  and assignment.user.id = :userId
			  and assignment.task.deletedAt is null
			  and assignment.task.project.deletedAt is null
			""")
	List<UUID> findActiveTaskIdsByProjectIdAndUserId(
			@Param("projectId") UUID projectId,
			@Param("userId") UUID userId
	);

	@Modifying(flushAutomatically = true)
	@Query("""
			delete from TaskAssignee assignment
			where assignment.task.project.id = :projectId
			  and assignment.user.id = :userId
			  and assignment.task.deletedAt is null
			  and assignment.task.project.deletedAt is null
			""")
	int deleteActiveByProjectIdAndUserId(
			@Param("projectId") UUID projectId,
			@Param("userId") UUID userId
	);

	@Query("""
			select distinct assignment.task.id
			from TaskAssignee assignment
			where assignment.user.id = :userId
			  and assignment.task.deletedAt is null
			  and assignment.task.project.deletedAt is null
			""")
	List<UUID> findActiveTaskIdsByUserId(@Param("userId") UUID userId);

	@Modifying(flushAutomatically = true)
	@Query("""
			delete from TaskAssignee assignment
			where assignment.user.id = :userId
			  and assignment.task.deletedAt is null
			  and assignment.task.project.deletedAt is null
			""")
	int deleteActiveByUserId(@Param("userId") UUID userId);
}
