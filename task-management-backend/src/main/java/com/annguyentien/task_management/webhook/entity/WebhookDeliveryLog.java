package com.annguyentien.task_management.webhook.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Nationalized;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "webhook_delivery_logs",
        indexes = @Index(
                name = "idx_webhook_delivery_logs_status_next_retry_at",
                columnList = "status, next_retry_at"
        )
)
public class WebhookDeliveryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "webhook_event_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_webhook_delivery_logs_event_id"))
    private WebhookEvent webhookEvent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "webhook_subscription_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_webhook_delivery_logs_subscription_id"))
    private WebhookSubscription webhookSubscription;

    @Lob
    @Nationalized
    @Column(name = "request_payload", nullable = false)
    private String requestPayload;

    @Column(name = "response_status")
    private Integer responseStatus;

    @Lob
    @Nationalized
    @Column(name = "response_body")
    private String responseBody;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'PENDING'")
    @Column(name = "status", nullable = false, length = 20)
    private WebhookDeliveryStatus status = WebhookDeliveryStatus.PENDING;

    @Lob
    @Nationalized
    @Column(name = "error_message")
    private String errorMessage;

    @ColumnDefault("0")
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public WebhookDeliveryLog(
            WebhookEvent webhookEvent,
            WebhookSubscription webhookSubscription,
            String requestPayload
    ) {
        this.webhookEvent = webhookEvent;
        this.webhookSubscription = webhookSubscription;
        this.requestPayload = requestPayload;
    }

    @PrePersist
    void prePersist() {
        if (requestPayload == null) {
            requestPayload = "{}";
        }
        if (status == null) {
            status = WebhookDeliveryStatus.PENDING;
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
