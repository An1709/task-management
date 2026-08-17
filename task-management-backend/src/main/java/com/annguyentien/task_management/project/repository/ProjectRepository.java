package com.annguyentien.task_management.project.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.project.entity.Project;

import jakarta.persistence.LockModeType;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

	Optional<Project> findByIdAndDeletedAtIsNull(UUID id);

	Optional<Project> findByNameAndDeletedAtIsNull(String name);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select project from Project project where project.id = :id and project.deletedAt is null")
	Optional<Project> findByIdAndDeletedAtIsNullForUpdate(@Param("id") UUID id);
}
