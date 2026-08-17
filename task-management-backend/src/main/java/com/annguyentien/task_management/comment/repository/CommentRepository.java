package com.annguyentien.task_management.comment.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.annguyentien.task_management.comment.entity.Comment;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

	@EntityGraph(attributePaths = {"task", "task.project", "author", "parent"})
	Optional<Comment> findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(UUID commentId);

	@EntityGraph(attributePaths = {"author"})
	Page<Comment> findAllByTask_IdAndParentIsNullAndDeletedAtIsNull(UUID taskId, Pageable pageable);

	@EntityGraph(attributePaths = {"author", "parent"})
	List<Comment> findAllByParent_IdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(Collection<UUID> parentIds);

	boolean existsByTask_IdAndAuthor_IdAndContentAndDeletedAtIsNull(UUID taskId, UUID authorId, String content);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Comment comment
			set comment.deletedAt = :deletedAt
			where comment.task.id = :taskId
			  and comment.deletedAt is null
			""")
	int softDeleteActiveByTaskId(
			@Param("taskId") UUID taskId,
			@Param("deletedAt") Instant deletedAt
	);

	@Modifying(flushAutomatically = true)
	@Query("""
			update Comment comment
			set comment.deletedAt = :deletedAt
			where comment.task.project.id = :projectId
			  and comment.deletedAt is null
			""")
	int softDeleteActiveByProjectId(
			@Param("projectId") UUID projectId,
			@Param("deletedAt") Instant deletedAt
	);
}
