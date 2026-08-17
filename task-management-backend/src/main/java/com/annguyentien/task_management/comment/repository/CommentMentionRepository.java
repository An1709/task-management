package com.annguyentien.task_management.comment.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.annguyentien.task_management.comment.entity.CommentMention;

public interface CommentMentionRepository extends JpaRepository<CommentMention, UUID> {

	@EntityGraph(attributePaths = {"mentionedUser"})
	List<CommentMention> findAllByComment_IdInOrderByCreatedAtAscIdAsc(Collection<UUID> commentIds);

	@EntityGraph(attributePaths = {"mentionedUser"})
	List<CommentMention> findAllByComment_IdOrderByCreatedAtAscIdAsc(UUID commentId);

	void deleteAllByComment_Id(UUID commentId);
}
