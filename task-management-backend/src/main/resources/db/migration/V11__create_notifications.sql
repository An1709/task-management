CREATE TABLE dbo.notifications (
    id UNIQUEIDENTIFIER NOT NULL,
    recipient_id UNIQUEIDENTIFIER NOT NULL,
    type VARCHAR(50) NOT NULL,
    title NVARCHAR(200) NOT NULL,
    message NVARCHAR(MAX) NOT NULL,
    related_project_id UNIQUEIDENTIFIER NULL,
    related_task_id UNIQUEIDENTIFIER NULL,
    is_read BIT NOT NULL
        CONSTRAINT df_notifications_is_read DEFAULT 0,
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_notifications_created_at DEFAULT (SYSUTCDATETIME()),
    read_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT ck_notifications_type
        CHECK (type IN ('TASK_ASSIGNED', 'TASK_STATUS_CHANGED', 'NEW_COMMENT', 'WEBHOOK_DELIVERY_FAILED')),
    CONSTRAINT fk_notifications_recipient_id
        FOREIGN KEY (recipient_id) REFERENCES dbo.users (id),
    CONSTRAINT fk_notifications_related_project_id
        FOREIGN KEY (related_project_id) REFERENCES dbo.projects (id),
    CONSTRAINT fk_notifications_related_task_id
        FOREIGN KEY (related_task_id) REFERENCES dbo.tasks (id)
);

CREATE INDEX idx_notifications_recipient_read_created_at
    ON dbo.notifications (recipient_id, is_read, created_at);

CREATE TABLE dbo.email_notifications (
    id UNIQUEIDENTIFIER NOT NULL,
    recipient_id UNIQUEIDENTIFIER NOT NULL,
    notification_id UNIQUEIDENTIFIER NULL,
    task_id UNIQUEIDENTIFIER NULL,
    type VARCHAR(50) NOT NULL,
    subject NVARCHAR(255) NOT NULL,
    content NVARCHAR(MAX) NOT NULL,
    status VARCHAR(20) NOT NULL
        CONSTRAINT df_email_notifications_status DEFAULT ('PENDING'),
    error_message NVARCHAR(MAX) NULL,
    sent_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_email_notifications_created_at DEFAULT (SYSUTCDATETIME()),
    updated_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_email_notifications_updated_at DEFAULT (SYSUTCDATETIME()),
    CONSTRAINT pk_email_notifications PRIMARY KEY (id),
    CONSTRAINT ck_email_notifications_type
        CHECK (type IN ('TASK_ASSIGNED', 'TASK_STATUS_CHANGED', 'NEW_COMMENT', 'WEBHOOK_DELIVERY_FAILED')),
    CONSTRAINT ck_email_notifications_status
        CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    CONSTRAINT fk_email_notifications_recipient_id
        FOREIGN KEY (recipient_id) REFERENCES dbo.users (id),
    CONSTRAINT fk_email_notifications_notification_id
        FOREIGN KEY (notification_id) REFERENCES dbo.notifications (id),
    CONSTRAINT fk_email_notifications_task_id
        FOREIGN KEY (task_id) REFERENCES dbo.tasks (id)
);

CREATE INDEX idx_email_notifications_status_created_at
    ON dbo.email_notifications (status, created_at);
