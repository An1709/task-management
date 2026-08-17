package com.annguyentien.task_management.notification.entity;

import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Nationalized;

import com.annguyentien.task_management.comment.entity.Comment;
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "notifications",
		indexes = {
				@Index(
						name = "idx_notifications_recipient_read_created_at",
						columnList = "recipient_id, is_read, created_at"
				),
				@Index(name = "idx_notifications_related_comment_id", columnList = "related_comment_id")
        }
)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "recipient_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_notifications_recipient_id")
    )
    private User recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private NotificationType type;

    @Nationalized
    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Lob
    @Nationalized
    @Column(name = "message", nullable = false)
    private String message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "related_project_id",
            foreignKey = @ForeignKey(name = "fk_notifications_related_project_id")
    )
    private Project relatedProject;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "related_task_id",
            foreignKey = @ForeignKey(name = "fk_notifications_related_task_id")
    )
    private Task relatedTask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "related_comment_id",
            foreignKey = @ForeignKey(name = "fk_notifications_related_comment_id")
    )
    private Comment relatedComment;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    public Notification(
            User recipient,
            NotificationType type,
            String title,
            String message,
            Project relatedProject,
            Task relatedTask
    ) {
		this(recipient, type, title, message, relatedProject, relatedTask, null);
	}

	public Notification(
			User recipient,
			NotificationType type,
			String title,
			String message,
			Project relatedProject,
			Task relatedTask,
			Comment relatedComment
	) {
        this.recipient = recipient;
        this.type = type;
        this.title = title;
        this.message = message;
        this.relatedProject = relatedProject;
        this.relatedTask = relatedTask;
		this.relatedComment = relatedComment;
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
