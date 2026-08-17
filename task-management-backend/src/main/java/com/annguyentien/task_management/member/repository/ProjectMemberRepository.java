package com.annguyentien.task_management.member.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

	@EntityGraph(attributePaths = {"project", "user", "invitedBy"})
	Page<ProjectMember> findAllByProject_IdOrderByCreatedAtAsc(UUID projectId, Pageable pageable);

	@EntityGraph(attributePaths = {"project"})
	Page<ProjectMember> findAllByUser_IdAndProject_DeletedAtIsNullOrderByProject_CreatedAtDesc(
			UUID userId,
			Pageable pageable
	);

	@Query(value = """
			select member.*
			from project_members member
			join projects project on project.id = member.project_id
			where member.user_id = :userId
			  and project.deleted_at is null
			  and (
					lower(project.name) like lower(concat('%', :keyword, '%'))
					or lower(project.description) like lower(concat('%', :keyword, '%'))
			  )
			order by project.created_at desc
			""", countQuery = """
			select count(*)
			from project_members member
			join projects project on project.id = member.project_id
			where member.user_id = :userId
			  and project.deleted_at is null
			  and (
					lower(project.name) like lower(concat('%', :keyword, '%'))
					or lower(project.description) like lower(concat('%', :keyword, '%'))
			  )
			""", nativeQuery = true)
	Page<ProjectMember> findAllByUserIdAndProjectKeyword(
			@Param("userId") UUID userId,
			@Param("keyword") String keyword,
			Pageable pageable
	);

	Optional<ProjectMember> findByProject_IdAndUser_Id(UUID projectId, UUID userId);

	Optional<ProjectMember> findByProject_IdAndUser_IdAndRole(UUID projectId, UUID userId, ProjectRole role);

	@EntityGraph(attributePaths = {"user"})
	Optional<ProjectMember> findByProject_IdAndRole(UUID projectId, ProjectRole role);

	@EntityGraph(attributePaths = {"project", "user"})
	List<ProjectMember> findAllByProject_IdInAndRole(Collection<UUID> projectIds, ProjectRole role);

	@EntityGraph(attributePaths = {"user"})
	List<ProjectMember> findAllByProject_IdAndUser_IdIn(UUID projectId, Collection<UUID> userIds);

	boolean existsByProject_IdAndUser_Id(UUID projectId, UUID userId);
}
