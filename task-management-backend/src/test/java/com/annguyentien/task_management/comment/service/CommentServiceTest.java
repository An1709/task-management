package com.annguyentien.task_management.comment.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.comment.dto.request.CreateCommentRequest;
import com.annguyentien.task_management.comment.dto.request.UpdateCommentRequest;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.comment.entity.CommentMention;
import com.annguyentien.task_management.comment.error.CommentErrorCode;
import com.annguyentien.task_management.comment.mapper.CommentMapper;
import com.annguyentien.task_management.comment.repository.CommentMentionRepository;
import com.annguyentien.task_management.comment.repository.CommentRepository;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CommentServiceTest {

    @Mock private CommentRepository commentRepository;
    @Mock private CommentMentionRepository commentMentionRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private CurrentUserService currentUserService;

    private CommentService service;
    private User author;
    private User existingMention;
    private User newMention;
    private Task task;
    private Comment comment;

    @BeforeEach
    void setUp() {
        service = new CommentService(
                commentRepository,
                commentMentionRepository,
                taskRepository,
                projectMemberRepository,
                userRepository,
                new CommentMapper(),
                notificationService,
                currentUserService
        );
        author = user("author@example.com", "Author");
        existingMention = user("existing@example.com", "Existing");
        newMention = user("new@example.com", "New");
        Project project = new Project("Project", null, author);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        task = new Task(project, "Task", null, TaskPriority.MEDIUM, author);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        comment = new Comment(task, author, "Original content");
        ReflectionTestUtils.setField(comment, "id", UUID.randomUUID());

        when(currentUserService.getCurrentUserId()).thenReturn(author.getId());
        when(userRepository.findById(author.getId())).thenReturn(Optional.of(author));
        when(projectMemberRepository.findByProject_IdAndUser_Id(task.getProject().getId(), author.getId()))
                .thenReturn(Optional.of(member(author)));
        when(commentRepository.saveAndFlush(any(Comment.class))).thenAnswer(invocation -> {
            Comment saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            }
            return saved;
        });
        when(commentMentionRepository.saveAllAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createDeduplicatesActiveMentionsBeforeNotification() {
        when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any())).thenReturn(List.of(member(existingMention)));

        service.createComment(task.getId().toString(), new CreateCommentRequest(
                "Please review", null, List.of(existingMention.getId().toString(), existingMention.getId().toString())
        ));

        ArgumentCaptor<List<User>> recipients = ArgumentCaptor.forClass(List.class);
        verify(notificationService).notifyCommentCreated(any(Comment.class), recipients.capture());
        verify(commentMentionRepository).saveAllAndFlush(any());
        org.assertj.core.api.Assertions.assertThat(recipients.getValue()).containsExactly(existingMention);
    }

    @Test
    void outsiderMentionIsRejectedBeforeCommentOrNotificationPersistence() {
        User outsider = user("outsider@example.com", "Outsider");
        when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any())).thenReturn(List.of());

        assertThatThrownBy(() -> service.createComment(task.getId().toString(), new CreateCommentRequest(
                "Please review", null, List.of(outsider.getId().toString())
        )))
                .isInstanceOf(TaskManagementException.class)
                .extracting(exception -> ((TaskManagementException) exception).getErrorCode())
                .isEqualTo(CommentErrorCode.COMMENT_MENTION_NOT_PROJECT_MEMBER);

        verify(commentRepository, never()).saveAndFlush(any());
        verify(notificationService, never()).notifyCommentCreated(any(), any());
    }

    @Test
    void failedMentionPersistenceDoesNotNotifyForARolledBackComment() {
        when(taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any())).thenReturn(List.of(member(existingMention)));
        when(commentMentionRepository.saveAllAndFlush(any())).thenThrow(new IllegalStateException("Persistence failed"));

        assertThatThrownBy(() -> service.createComment(task.getId().toString(), new CreateCommentRequest(
                "Please review", null, List.of(existingMention.getId().toString())
        ))).isInstanceOf(IllegalStateException.class);

        verify(notificationService, never()).notifyCommentCreated(any(), any());
    }

    @Test
    void updateNotifiesOnlyNewMentions() {
        givenActiveComment();
        when(commentMentionRepository.findAllByComment_IdOrderByCreatedAtAscIdAsc(comment.getId()))
                .thenReturn(List.of(new CommentMention(comment, existingMention)));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any()))
                .thenReturn(List.of(member(existingMention), member(newMention)));

        service.updateComment(comment.getId().toString(), new UpdateCommentRequest(
                "Updated", null, List.of(existingMention.getId().toString(), newMention.getId().toString())
        ));

        ArgumentCaptor<List<User>> recipients = ArgumentCaptor.forClass(List.class);
        verify(notificationService).notifyCommentMentions(eq(comment), recipients.capture());
        org.assertj.core.api.Assertions.assertThat(recipients.getValue()).containsExactly(newMention);
    }

    @Test
    void unchangedOrRemovedMentionsDoNotNotifyAgain() {
        givenActiveComment();
        when(commentMentionRepository.findAllByComment_IdOrderByCreatedAtAscIdAsc(comment.getId()))
                .thenReturn(List.of(new CommentMention(comment, existingMention)));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any())).thenReturn(List.of(member(existingMention)));

        service.updateComment(comment.getId().toString(), new UpdateCommentRequest(
                "Updated", null, List.of(existingMention.getId().toString())
        ));
        service.updateComment(comment.getId().toString(), new UpdateCommentRequest("Updated again", null, List.of()));

        verify(notificationService, never()).notifyCommentMentions(any(), any());
    }

    private void givenActiveComment() {
        when(commentRepository.findByIdAndDeletedAtIsNullAndTask_DeletedAtIsNullAndTask_Project_DeletedAtIsNull(comment.getId()))
                .thenReturn(Optional.of(comment));
    }

    private ProjectMember member(User user) {
        return new ProjectMember(task.getProject(), user, ProjectRole.EDITOR, author);
    }

    private User user(String email, String fullName) {
        User user = new User(email, "hash", fullName);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
