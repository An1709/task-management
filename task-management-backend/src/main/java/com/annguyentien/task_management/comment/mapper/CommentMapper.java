package com.annguyentien.task_management.comment.mapper;

import org.springframework.stereotype.Component;

import java.util.List;

import com.annguyentien.task_management.comment.dto.response.CommentMentionResponse;
import com.annguyentien.task_management.comment.dto.response.CommentResponse;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.comment.entity.CommentMention;

@Component
public class CommentMapper {

	public CommentResponse toResponse(
			Comment comment,
			List<CommentMentionResponse> mentions,
			List<CommentResponse> replies
	) {
		return new CommentResponse(
				comment.getId(),
				comment.getTask().getId(),
				comment.getAuthor().getId(),
				comment.getParent() == null ? null : comment.getParent().getId(),
				comment.getContent(),
				comment.getCreatedAt(),
				comment.getUpdatedAt(),
				comment.getDeletedAt(),
				mentions,
				replies
		);
	}

	public CommentMentionResponse toMentionResponse(CommentMention mention) {
		return new CommentMentionResponse(
				mention.getMentionedUser().getId(),
				mention.getMentionedUser().getFullName(),
				mention.getMentionedUser().getAvatarUrl()
		);
	}
}
