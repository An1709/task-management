package com.annguyentien.task_management.common.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.attachment.entity.Attachment;
import com.annguyentien.task_management.attachment.entity.StorageProvider;
import com.annguyentien.task_management.attachment.repository.AttachmentRepository;
import com.annguyentien.task_management.comment.entity.Comment;
import com.annguyentien.task_management.comment.repository.CommentRepository;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.entity.Notification;
import com.annguyentien.task_management.notification.entity.NotificationType;
import com.annguyentien.task_management.notification.repository.NotificationRepository;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.repository.ProjectRepository;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.entity.WebhookEventType;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;

import lombok.RequiredArgsConstructor;

/**
 * Creates a small, idempotent dataset for local development and explicit test-profile runs.
 * This component is never active in the default or production profile.
 */
@Component
@Profile({"local", "test"})
@ConditionalOnProperty(prefix = "task-management.seed", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class DevelopmentSeedDataRunner implements ApplicationRunner {

	private static final String DEMO_PASSWORD = "TaskflowDemo123!";
	private static final String PROJECT_NAME = "TaskFlow Demo Project";
	private static final String TASK_TITLE = "Prepare the TaskFlow demo";
	private static final String ATTACHMENT_STORED_FILENAME = "seed/taskflow-demo-overview.pdf";

	private final UserRepository userRepository;
	private final ProjectRepository projectRepository;
	private final ProjectMemberRepository projectMemberRepository;
	private final TaskRepository taskRepository;
	private final CommentRepository commentRepository;
	private final AttachmentRepository attachmentRepository;
	private final NotificationRepository notificationRepository;
	private final WebhookSubscriptionRepository webhookSubscriptionRepository;
	private final PasswordEncoder passwordEncoder;

	@Override
	@Transactional
	public void run(ApplicationArguments arguments) {
		User owner = findOrCreateUser("seed.owner@taskflow.local", "TaskFlow Owner");
		User editor = findOrCreateUser("seed.editor@taskflow.local", "TaskFlow Editor");
		User viewer = findOrCreateUser("seed.viewer@taskflow.local", "TaskFlow Viewer");
		findOrCreateUser("seed.outsider@taskflow.local", "TaskFlow Outsider");

		Project project = projectRepository.findByNameAndDeletedAtIsNull(PROJECT_NAME)
				.orElseGet(() -> projectRepository.save(new Project(
						PROJECT_NAME,
						"Local-only data for exercising Project, Task, Comment, Attachment, Notification, and Webhook flows.",
						owner
				)));

		createMembershipIfAbsent(project, owner, ProjectRole.OWNER, owner);
		createMembershipIfAbsent(project, editor, ProjectRole.EDITOR, owner);
		createMembershipIfAbsent(project, viewer, ProjectRole.VIEWER, owner);
		// The outsider intentionally has no ProjectMember record for this Project.

		Task task = taskRepository.findByProject_IdAndTitleAndDeletedAtIsNull(project.getId(), TASK_TITLE)
				.orElseGet(() -> taskRepository.save(new Task(
						project,
						TASK_TITLE,
						"Use this Task to verify local collaboration flows.",
						TaskPriority.HIGH,
						owner
				)));

		if (!commentRepository.existsByTask_IdAndAuthor_IdAndContentAndDeletedAtIsNull(
				task.getId(), editor.getId(), "Seed comment from the Editor.")) {
			commentRepository.save(new Comment(task, editor, "Seed comment from the Editor."));
		}
		if (!attachmentRepository.existsByStoredFilename(ATTACHMENT_STORED_FILENAME)) {
			attachmentRepository.save(new Attachment(
					task,
					owner,
					"taskflow-demo-overview.pdf",
					ATTACHMENT_STORED_FILENAME,
					"seed/taskflow-demo-overview.pdf",
					1024L,
					"application/pdf",
					StorageProvider.MINIO
			));
		}
		if (!notificationRepository.existsByRecipient_IdAndTypeAndRelatedTask_Id(
				viewer.getId(), NotificationType.NEW_COMMENT, task.getId())) {
			notificationRepository.save(new Notification(
					viewer,
					NotificationType.NEW_COMMENT,
					"New comment on a demo task",
					"TaskFlow Editor commented on task \"" + task.getTitle() + "\".",
					project,
					task
			));
		}
		if (!webhookSubscriptionRepository.existsByProject_IdAndEventTypeAndDeletedAtIsNull(
				project.getId(), WebhookEventType.NEW_COMMENT)) {
			webhookSubscriptionRepository.save(new WebhookSubscription(
					project,
					"https://example.invalid/taskflow-demo-webhook",
					WebhookEventType.NEW_COMMENT,
					owner
			));
		}
	}

	private User findOrCreateUser(String email, String fullName) {
		return userRepository.findByEmail(email)
				.orElseGet(() -> userRepository.save(new User(email, passwordEncoder.encode(DEMO_PASSWORD), fullName)));
	}

	private void createMembershipIfAbsent(Project project, User user, ProjectRole role, User invitedBy) {
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(project.getId(), user.getId())) {
			projectMemberRepository.save(new ProjectMember(project, user, role, invitedBy));
		}
	}
}
