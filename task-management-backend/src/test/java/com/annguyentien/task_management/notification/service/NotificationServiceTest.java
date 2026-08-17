package com.annguyentien.task_management.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.entity.EmailNotification;
import com.annguyentien.task_management.notification.entity.Notification;
import com.annguyentien.task_management.notification.entity.NotificationType;
import com.annguyentien.task_management.notification.mapper.NotificationMapper;
import com.annguyentien.task_management.notification.repository.EmailNotificationRepository;
import com.annguyentien.task_management.notification.repository.NotificationRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.entity.TaskWatcher;
import com.annguyentien.task_management.task.repository.TaskWatcherRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private EmailNotificationRepository emailNotificationRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private TaskWatcherRepository taskWatcherRepository;
    @Mock private CurrentUserService currentUserService;

    private NotificationService service;
    private User author;
    private User watcher;
    private User mentionedUser;
    private Task task;
    private Comment comment;
    private List<Notification> savedNotifications;

    @BeforeEach
    void setUp() {
        service = new NotificationService(
                notificationRepository,
                emailNotificationRepository,
                userRepository,
                projectMemberRepository,
                taskWatcherRepository,
                new NotificationMapper(),
                currentUserService
        );
        author = user("author@example.com", "Author");
        watcher = user("watcher@example.com", "Watcher");
        mentionedUser = user("mentioned@example.com", "Mentioned");
        Project project = new Project("Project", null, author);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        task = new Task(project, "Important task", null, TaskPriority.MEDIUM, author);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        comment = new Comment(task, author, "Please review this.");
        ReflectionTestUtils.setField(comment, "id", UUID.randomUUID());
        savedNotifications = new ArrayList<>();

        when(userRepository.findAllById(any())).thenAnswer(invocation -> {
            List<UUID> ids = new ArrayList<>();
            invocation.<Iterable<UUID>>getArgument(0).forEach(ids::add);
            return List.of(author, watcher, mentionedUser).stream()
                    .filter(user -> ids.contains(user.getId()))
                    .toList();
        });
        when(notificationRepository.saveAll(any())).thenAnswer(invocation -> {
            List<Notification> notifications = new ArrayList<>();
            invocation.<Iterable<Notification>>getArgument(0).forEach(notifications::add);
            savedNotifications.addAll(notifications);
            return notifications;
        });
        when(emailNotificationRepository.saveAll(any())).thenAnswer(invocation -> {
            List<EmailNotification> notifications = new ArrayList<>();
            invocation.<Iterable<EmailNotification>>getArgument(0).forEach(notifications::add);
            return notifications;
        });
    }

    @Test
    void mentionedWatcherReceivesOnlyCommentMentionAndAuthorReceivesNothing() {
        when(taskWatcherRepository.findAllByTask_IdOrderByUser_Id(task.getId())).thenReturn(List.of(
                new TaskWatcher(task, author),
                new TaskWatcher(task, watcher),
                new TaskWatcher(task, mentionedUser)
        ));
        when(projectMemberRepository.findAllByProject_IdAndUser_IdIn(any(), any())).thenReturn(List.of(
                member(author), member(watcher), member(mentionedUser)
        ));

        service.notifyCommentCreated(comment, List.of(mentionedUser, mentionedUser));

        assertThat(savedNotifications).hasSize(2);
        assertThat(savedNotifications)
                .anySatisfy(notification -> {
                    assertThat(notification.getRecipient()).isSameAs(watcher);
                    assertThat(notification.getType()).isEqualTo(NotificationType.NEW_COMMENT);
                    assertThat(notification.getRelatedComment()).isNull();
                })
                .anySatisfy(notification -> {
                    assertThat(notification.getRecipient()).isSameAs(mentionedUser);
                    assertThat(notification.getType()).isEqualTo(NotificationType.COMMENT_MENTION);
                    assertThat(notification.getRelatedComment()).isSameAs(comment);
                    assertThat(notification.getMessage()).isEqualTo("Author mentioned you in a comment on task \"Important task\"");
                });
        assertThat(savedNotifications).noneMatch(notification -> notification.getRecipient().equals(author));
    }

    @Test
    void selfMentionDoesNotCreateANotification() {
        when(taskWatcherRepository.findAllByTask_IdOrderByUser_Id(task.getId())).thenReturn(List.of());

        service.notifyCommentCreated(comment, List.of(author));

        verify(notificationRepository, never()).saveAll(any());
        verify(emailNotificationRepository, never()).saveAll(any());
    }

    @Test
    void notificationMapperExposesRelatedCommentId() {
        Notification notification = new Notification(
                mentionedUser,
                NotificationType.COMMENT_MENTION,
                "You were mentioned in a comment",
                "Author mentioned you in a comment on task \"Important task\"",
                task.getProject(),
                task,
                comment
        );

        var response = new NotificationMapper().toResponse(notification);

        assertThat(response.relatedCommentId()).isEqualTo(comment.getId());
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
