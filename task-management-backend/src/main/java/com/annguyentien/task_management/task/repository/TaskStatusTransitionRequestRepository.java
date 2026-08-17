package com.annguyentien.task_management.task.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionDecision;
import com.annguyentien.task_management.task.entity.TaskStatusTransitionRequest;

import jakarta.persistence.LockModeType;

public interface TaskStatusTransitionRequestRepository extends JpaRepository<TaskStatusTransitionRequest, UUID> {

	List<TaskStatusTransitionRequest> findAllByTask_IdOrderByCreatedAtDescIdDesc(UUID taskId);

	boolean existsByTask_IdAndRequestedBy_IdAndRequestedStatusAndDecisionStatus(
			UUID taskId,
			UUID requestedBy,
			TaskStatus requestedStatus,
			TaskStatusTransitionDecision decisionStatus
	);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select request from TaskStatusTransitionRequest request where request.id = :requestId")
	Optional<TaskStatusTransitionRequest> findByIdForUpdate(@Param("requestId") UUID requestId);
}
