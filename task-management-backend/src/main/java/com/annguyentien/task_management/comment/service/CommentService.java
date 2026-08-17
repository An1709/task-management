package com.annguyentien.task_management.comment.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.comment.dto.request.CreateCommentRequest;
import com.annguyentien.task_management.comment.dto.request.UpdateCommentRequest;
import com.annguyentien.task_management.comment.dto.response.CommentMentionResponse;
import com.annguyentien.task_management.comment.dto.response.CommentPageResponse;
import com.annguyentien.task_management.comment.dto.response.CommentResponse;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.comment.entity.CommentMention;
import com.annguyentien.task_management.comment.error.CommentErrorCode;
import com.annguyentien.task_management.comment.mapper.CommentMapper;
import com.annguyentien.task_management.comment.repository.CommentMentionRepository;
import com.annguyentien.task_management.comment.repository.CommentRepository;
import com.annguyentien.task_management.comment.validation.CommentValidationCode;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.service.WebhookService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommentService {

	private static final int DEFAULT_MAX_RESULTS = 20;
	private static final int MAX_MAX_RESULTS = 100;
	private static final int MAX_CONTENT_LENGTH = 5000;

	private final CommentRepository commentRepository;
	private final CommentMentionRepository commentMentionRepository;
	private final TaskRepository taskRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final CommentMapper commentMapper;
	private final NotificationService notificationService;
	private final CurrentUserService currentUserService;
	private WebhookService webhookService;

	@Autowired
	void setWebhookService(WebhookService webhookService) {
		this.webhookService = webhookService;
	}

	@Transactional
	public CommentResponse createComment(String taskIdValue, CreateCommentRequest request) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		ProjectMember membership = requireTaskMembership(task.getProject().getId());
		if (membership.getRole() == ProjectRole.VIEWER) {
			throw forbidden("CREATE");
		}
		String content = validateContent(request == null ? null : request.content());
		Comment parent = resolveParent(task, request == null ? null : request.parentCommentId());
		List<User> mentionedUsers = resolveMentionUsers(
				task.getProject().getId(),
				request == null ? null : request.mentionedUserIds()
		);
		User author = findCurrentUser();
		Comment comment = commentRepository.saveAndFlush(new Comment(task, author, parent, content));
		List<CommentMention> mentions = saveMentions(comment, mentionedUsers);
		notificationService.notifyCommentCreated(comment, mentionedUsers);
		if (webhookService != null) {
			webhookService.queueNewCommentEvent(comment);
		}
		return commentMapper.toResponse(
				comment,
				mapMentions(mentions),
				parent == null ? List.of() : null
		);
	}

	@Transactional(readOnly = true)
	public CommentPageResponse getComments(String taskIdValue, String startAtValue, String maxResultsValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		requireTaskMembership(task.getProject().getId());
		int startAt = parsePagination(startAtValue, 0);
		int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
		if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}
		OffsetPageRequest pageable = new OffsetPageRequest(
				startAt,
				maxResults,
				Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
		);
		Page<Comment> page = commentRepository.findAllByTask_IdAndParentIsNullAndDeletedAtIsNull(
				task.getId(),
				pageable
		);
		List<CommentResponse> items = buildThreadResponses(page.getContent());
		boolean last = (long) startAt + items.size() >= page.getTotalElements();
		return new CommentPageResponse(startAt, maxResults, page.getTotalElements(), last, items);
	}

	@Transactional
	public CommentResponse updateComment(String commentIdValue, UpdateCommentRequest request) {
		Comment comment = findActiveComment(parseId(commentIdValue, "comment_id"));
		UUID currentUserId = currentUserService.getCurrentUserId();
		requireCommentMembership(comment.getTask().getProject().getId(), currentUserId);
		if (!comment.getAuthor().getId().equals(currentUserId)) {
			throw forbidden("UPDATE");
		}
		if (request != null && request.parentCommentId() != null) {
			throw new TaskManagementException("parent_comment_id", CommentValidationCode.COMMENT_PARENT_IMMUTABLE);
		}
		List<User> newlyAddedMentionUsers = List.of();
		if (request != null && request.mentionedUserIds() != null) {
			Set<UUID> existingMentionedUserIds = commentMentionRepository
					.findAllByComment_IdOrderByCreatedAtAscIdAsc(comment.getId())
					.stream()
					.map(mention -> mention.getMentionedUser().getId())
					.collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
			List<User> mentionedUsers = resolveMentionUsers(
					comment.getTask().getProject().getId(),
					request.mentionedUserIds()
			);
			newlyAddedMentionUsers = mentionedUsers.stream()
					.filter(user -> !existingMentionedUserIds.contains(user.getId()))
					.toList();
			comment.setContent(validateContent(request.content()));
			commentRepository.saveAndFlush(comment);
			commentMentionRepository.deleteAllByComment_Id(comment.getId());
			commentMentionRepository.flush();
			saveMentions(comment, mentionedUsers);
		} else {
			comment.setContent(validateContent(request == null ? null : request.content()));
			commentRepository.saveAndFlush(comment);
		}
		if (!newlyAddedMentionUsers.isEmpty()) {
			notificationService.notifyCommentMentions(comment, newlyAddedMentionUsers);
		}
		return buildSingleResponse(comment);
	}

	@Transactional
	public void deleteComment(String commentIdValue) {
		Comment comment = findActiveComment(parseId(commentIdValue, "comment_id"));
		UUID currentUserId = currentUserService.getCurrentUserId();
		ProjectMember membership = requireCommentMembership(comment.getTask().getProject().getId(), currentUserId);
		boolean author = comment.getAuthor().getId().equals(currentUserId);
		if (!author && membership.getRole() != ProjectRole.OWNER) {
			throw forbidden("DELETE");
		}

		Instant deletedAt = Instant.now();
		if (comment.getParent() == null) {
			List<Comment> replies = commentRepository
					.findAllByParent_IdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(List.of(comment.getId()));
			replies.forEach(reply -> reply.setDeletedAt(deletedAt));
		}
		comment.setDeletedAt(deletedAt);
	}

	private List<CommentResponse> buildThreadResponses(List<Comment> roots) {
		if (roots.isEmpty()) {
			return List.of();
		}
		List<UUID> rootIds = roots.stream().map(Comment::getId).toList();
		List<Comment> replies = commentRepository
				.findAllByParent_IdInAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(rootIds);
		List<Comment> allComments = new ArrayList<>(roots);
		allComments.addAll(replies);
		Map<UUID, List<CommentMentionResponse>> mentionsByComment = loadMentions(allComments);
		Map<UUID, List<CommentResponse>> repliesByRoot = new HashMap<>();
		for (Comment reply : replies) {
			repliesByRoot.computeIfAbsent(reply.getParent().getId(), ignored -> new ArrayList<>())
					.add(commentMapper.toResponse(
							reply,
							mentionsByComment.getOrDefault(reply.getId(), List.of()),
							null
					));
		}
		return roots.stream()
				.map(root -> commentMapper.toResponse(
						root,
						mentionsByComment.getOrDefault(root.getId(), List.of()),
						List.copyOf(repliesByRoot.getOrDefault(root.getId(), List.of()))
				))
				.toList();
	}

	private CommentResponse buildSingleResponse(Comment comment) {
		if (comment.getParent() != null) {
			return commentMapper.toResponse(
					comment,
					loadMentions(List.of(comment)).getOrDefault(comment.getId(), List.of()),
					null
			);
		}
		return buildThreadResponses(List.of(comment)).get(0);
	}

	private Map<UUID, List<CommentMentionResponse>> loadMentions(Collection<Comment> comments) {
		if (comments.isEmpty()) {
			return Map.of();
		}
		List<UUID> commentIds = comments.stream().map(Comment::getId).toList();
		Map<UUID, List<CommentMentionResponse>> mentionsByComment = new HashMap<>();
		for (CommentMention mention : commentMentionRepository
				.findAllByComment_IdInOrderByCreatedAtAscIdAsc(commentIds)) {
			mentionsByComment.computeIfAbsent(mention.getComment().getId(), ignored -> new ArrayList<>())
					.add(commentMapper.toMentionResponse(mention));
		}
		return mentionsByComment;
	}

	private Comment resolveParent(Task task, String parentCommentIdValue) {
		if (parentCommentIdValue == null) {
			return null;
		}
		UUID parentId = parseId(parentCommentIdValue, "parent_comment_id");
		Comment parent = commentRepository
				.findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(parentId)
				.orElseThrow(() -> new TaskManagementException(CommentErrorCode.COMMENT_PARENT_NOT_FOUND));
		if (!parent.getTask().getId().equals(task.getId())) {
			throw new TaskManagementException(CommentErrorCode.COMMENT_PARENT_TASK_MISMATCH);
		}
		if (parent.getParent() == null) {
			return parent;
		}
		Comment root = parent.getParent();
		if (root.getDeletedAt() != null) {
			throw new TaskManagementException(CommentErrorCode.COMMENT_PARENT_NOT_FOUND);
		}
		if (!root.getTask().getId().equals(task.getId())) {
			throw new TaskManagementException(CommentErrorCode.COMMENT_PARENT_TASK_MISMATCH);
		}
		if (root.getParent() != null) {
			throw new TaskManagementException(CommentErrorCode.COMMENT_REPLY_DEPTH_EXCEEDED);
		}
		return root;
	}

	private List<User> resolveMentionUsers(UUID projectId, List<String> mentionedUserIdValues) {
		if (mentionedUserIdValues == null || mentionedUserIdValues.isEmpty()) {
			return List.of();
		}
		Set<UUID> mentionedUserIds = new LinkedHashSet<>();
		for (String value : mentionedUserIdValues) {
			mentionedUserIds.add(parseId(value, "mentioned_user_ids"));
		}
		List<ProjectMember> members = projectMemberRepository
				.findAllByProject_IdAndUser_IdIn(projectId, mentionedUserIds);
		Map<UUID, User> activeUsers = new HashMap<>();
		for (ProjectMember member : members) {
			if (member.getUser().isActive()) {
				activeUsers.put(member.getUser().getId(), member.getUser());
			}
		}
		if (!activeUsers.keySet().containsAll(mentionedUserIds)) {
			throw new TaskManagementException(CommentErrorCode.COMMENT_MENTION_NOT_PROJECT_MEMBER);
		}
		return mentionedUserIds.stream().map(activeUsers::get).toList();
	}

	private List<CommentMention> saveMentions(Comment comment, List<User> mentionedUsers) {
		if (mentionedUsers.isEmpty()) {
			return List.of();
		}
		List<CommentMention> mentions = mentionedUsers.stream()
				.map(user -> new CommentMention(comment, user))
				.toList();
		return commentMentionRepository.saveAllAndFlush(mentions);
	}

	private List<CommentMentionResponse> mapMentions(List<CommentMention> mentions) {
		return mentions.stream().map(commentMapper::toMentionResponse).toList();
	}

	private Task findActiveTask(UUID taskId) {
		return taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)
				.orElseThrow(this::taskNotFound);
	}

	private Comment findActiveComment(UUID commentId) {
		return commentRepository.findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(commentId)
				.orElseThrow(this::commentNotFound);
	}

	private ProjectMember requireTaskMembership(UUID projectId) {
		return projectMemberRepository.findByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())
				.orElseThrow(this::taskNotFound);
	}

	private ProjectMember requireCommentMembership(UUID projectId, UUID currentUserId) {
		return projectMemberRepository.findByProject_IdAndUser_Id(projectId, currentUserId)
				.orElseThrow(this::commentNotFound);
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private String validateContent(String content) {
		String normalized = content == null ? null : content.trim();
		if (normalized == null || normalized.isEmpty()) {
			throw new TaskManagementException("content", CommentValidationCode.COMMENT_CONTENT_REQUIRED);
		}
		if (normalized.length() > MAX_CONTENT_LENGTH) {
			throw new TaskManagementException("content", CommentValidationCode.COMMENT_CONTENT_TOO_LONG);
		}
		return normalized;
	}

	private UUID parseId(String value, String field) {
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException(field, CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private int parsePagination(String value, int defaultValue) {
		if (value == null || value.isBlank()) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(value);
		}
		catch (NumberFormatException exception) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}
	}

	private TaskManagementException forbidden(String action) {
		return new TaskManagementException(
				CommonErrorCode.FORBIDDEN,
				new AuthorizationErrorDetails("COMMENT", action)
		);
	}

	private TaskManagementException taskNotFound() {
		return new TaskManagementException(TaskErrorCode.TASK_NOT_FOUND, new ResourceErrorDetails("TASK"));
	}

	private TaskManagementException commentNotFound() {
		return new TaskManagementException(CommentErrorCode.COMMENT_NOT_FOUND, new ResourceErrorDetails("COMMENT"));
	}
}
