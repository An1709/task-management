CREATE TABLE dbo.task_status_transition_requests (
    id UNIQUEIDENTIFIER NOT NULL,
    task_id UNIQUEIDENTIFIER NOT NULL,
    requested_by UNIQUEIDENTIFIER NOT NULL,
    from_status VARCHAR(30) NOT NULL,
    requested_status VARCHAR(30) NOT NULL,
    decision_status VARCHAR(20) NOT NULL,
    task_version BIGINT NOT NULL,
    reviewed_by UNIQUEIDENTIFIER NULL,
    reviewed_at DATETIMEOFFSET(6) NULL,
    rejection_reason NVARCHAR(500) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_task_status_transition_requests_created_at DEFAULT (SYSUTCDATETIME()),
    updated_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_task_status_transition_requests_updated_at DEFAULT (SYSUTCDATETIME()),
    CONSTRAINT pk_task_status_transition_requests PRIMARY KEY (id),
    CONSTRAINT ck_task_status_transition_requests_from_status
        CHECK (from_status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT ck_task_status_transition_requests_requested_status
        CHECK (requested_status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT ck_task_status_transition_requests_decision_status
        CHECK (decision_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT fk_task_status_transition_requests_task_id
        FOREIGN KEY (task_id) REFERENCES dbo.tasks (id),
    CONSTRAINT fk_task_status_transition_requests_requested_by
        FOREIGN KEY (requested_by) REFERENCES dbo.users (id),
    CONSTRAINT fk_task_status_transition_requests_reviewed_by
        FOREIGN KEY (reviewed_by) REFERENCES dbo.users (id)
);

CREATE INDEX idx_task_status_transition_requests_task_decision_created_at
    ON dbo.task_status_transition_requests (task_id, decision_status, created_at);

CREATE INDEX idx_task_status_transition_requests_requested_by_created_at
    ON dbo.task_status_transition_requests (requested_by, created_at);

CREATE UNIQUE INDEX ux_task_status_transition_requests_pending_requester_target
    ON dbo.task_status_transition_requests (task_id, requested_by, requested_status)
    WHERE decision_status = 'PENDING';

ALTER TABLE dbo.notifications
    ADD related_comment_id UNIQUEIDENTIFIER NULL;

ALTER TABLE dbo.notifications
    ADD CONSTRAINT fk_notifications_related_comment_id
        FOREIGN KEY (related_comment_id) REFERENCES dbo.comments (id);

CREATE INDEX idx_notifications_related_comment_id
    ON dbo.notifications (related_comment_id);

ALTER TABLE dbo.notifications DROP CONSTRAINT ck_notifications_type;
ALTER TABLE dbo.email_notifications DROP CONSTRAINT ck_email_notifications_type;

ALTER TABLE dbo.notifications
    ADD CONSTRAINT ck_notifications_type
        CHECK (type IN (
            'TASK_ASSIGNED',
            'TASK_STATUS_CHANGED',
            'NEW_COMMENT',
            'WEBHOOK_DELIVERY_FAILED',
            'COMMENT_MENTION',
            'TASK_STATUS_TRANSITION_REQUESTED',
            'TASK_STATUS_TRANSITION_APPROVED',
            'TASK_STATUS_TRANSITION_REJECTED'
        ));

ALTER TABLE dbo.email_notifications
    ADD CONSTRAINT ck_email_notifications_type
        CHECK (type IN (
            'TASK_ASSIGNED',
            'TASK_STATUS_CHANGED',
            'NEW_COMMENT',
            'WEBHOOK_DELIVERY_FAILED',
            'COMMENT_MENTION',
            'TASK_STATUS_TRANSITION_REQUESTED',
            'TASK_STATUS_TRANSITION_APPROVED',
            'TASK_STATUS_TRANSITION_REJECTED'
        ));
