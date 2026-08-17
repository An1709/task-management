package com.annguyentien.task_management.common.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.annguyentien.task_management.attachment.entity.Attachment;
import com.annguyentien.task_management.attachment.repository.AttachmentRepository;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.comment.repository.CommentRepository;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.entity.Notification;
import com.annguyentien.task_management.notification.repository.NotificationRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.repository.ProjectRepository;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;

class DevelopmentSeedDataRunnerTest {

	@Test
	void createsTheSharedDevelopmentFixturesWhenTheyAreAbsent() throws Exception {
		Fixture fixture = new Fixture();
		when(fixture.passwordEncoder.encode(anyString())).thenReturn("encoded-demo-password");
		when(fixture.users.findByEmail(anyString())).thenReturn(Optional.empty());
		when(fixture.users.save(any(User.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));
		when(fixture.projects.findByNameAndDeletedAtIsNull(anyString())).thenReturn(Optional.empty());
		when(fixture.projects.save(any(Project.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));
		when(fixture.tasks.findByProject_IdAndTitleAndDeletedAtIsNull(any(), anyString())).thenReturn(Optional.empty());
		when(fixture.tasks.save(any(Task.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

		fixture.runner().run(new DefaultApplicationArguments());

		verify(fixture.users, times(4)).save(any(User.class));
		verify(fixture.members, times(3)).save(any(ProjectMember.class));
		verify(fixture.tasks).save(any(Task.class));
		verify(fixture.comments).save(any(Comment.class));
		verify(fixture.attachments).save(any(Attachment.class));
		verify(fixture.notifications).save(any(Notification.class));
		verify(fixture.webhooks).save(any(WebhookSubscription.class));
	}

	@Test
	void doesNotDuplicateExistingSharedDevelopmentFixtures() throws Exception {
		Fixture fixture = new Fixture();
		User owner = withId(new User("seed.owner@taskflow.local", "hash", "TaskFlow Owner"));
		User editor = withId(new User("seed.editor@taskflow.local", "hash", "TaskFlow Editor"));
		User viewer = withId(new User("seed.viewer@taskflow.local", "hash", "TaskFlow Viewer"));
		User outsider = withId(new User("seed.outsider@taskflow.local", "hash", "TaskFlow Outsider"));
		Project project = withId(new Project("TaskFlow Demo Project", "seed", owner));
		Task task = withId(new Task(project, "Prepare the TaskFlow demo", "seed", null, owner));

		Map<String, User> usersByEmail = Map.of(owner.getEmail(), owner, editor.getEmail(), editor,
				viewer.getEmail(), viewer, outsider.getEmail(), outsider);
		when(fixture.users.findByEmail(anyString()))
				.thenAnswer(invocation -> Optional.of(usersByEmail.get(invocation.getArgument(0))));
		when(fixture.projects.findByNameAndDeletedAtIsNull("TaskFlow Demo Project")).thenReturn(Optional.of(project));
		when(fixture.tasks.findByProject_IdAndTitleAndDeletedAtIsNull(project.getId(), "Prepare the TaskFlow demo"))
				.thenReturn(Optional.of(task));
		when(fixture.members.existsByProject_IdAndUser_Id(any(), any())).thenReturn(true);
		when(fixture.comments.existsByTask_IdAndAuthor_IdAndContentAndDeletedAtIsNull(any(), any(), anyString())).thenReturn(true);
		when(fixture.attachments.existsByStoredFilename(anyString())).thenReturn(true);
		when(fixture.notifications.existsByRecipient_IdAndTypeAndRelatedTask_Id(any(), any(), any())).thenReturn(true);
		when(fixture.webhooks.existsByProject_IdAndEventTypeAndDeletedAtIsNull(any(), any())).thenReturn(true);

		fixture.runner().run(new DefaultApplicationArguments());

		verify(fixture.users, never()).save(any(User.class));
		verify(fixture.projects, never()).save(any(Project.class));
		verify(fixture.members, never()).save(any(ProjectMember.class));
		verify(fixture.tasks, never()).save(any(Task.class));
		verify(fixture.comments, never()).save(any(Comment.class));
		verify(fixture.attachments, never()).save(any(Attachment.class));
		verify(fixture.notifications, never()).save(any(Notification.class));
		verify(fixture.webhooks, never()).save(any(WebhookSubscription.class));
		verifyNoMoreInteractions(fixture.passwordEncoder);
	}

	private static <T> T withId(T entity) {
		ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
		return entity;
	}

	private static final class Fixture {
		private final UserRepository users = mock(UserRepository.class);
		private final ProjectRepository projects = mock(ProjectRepository.class);
		private final ProjectMemberRepository members = mock(ProjectMemberRepository.class);
		private final TaskRepository tasks = mock(TaskRepository.class);
		private final CommentRepository comments = mock(CommentRepository.class);
		private final AttachmentRepository attachments = mock(AttachmentRepository.class);
		private final NotificationRepository notifications = mock(NotificationRepository.class);
		private final WebhookSubscriptionRepository webhooks = mock(WebhookSubscriptionRepository.class);
		private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

		private DevelopmentSeedDataRunner runner() {
			return new DevelopmentSeedDataRunner(users, projects, members, tasks, comments, attachments, notifications,
					webhooks, passwordEncoder);
		}
	}
}
