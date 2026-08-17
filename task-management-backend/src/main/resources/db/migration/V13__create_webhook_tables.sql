CREATE TABLE dbo.webhook_subscriptions (
    id UNIQUEIDENTIFIER NOT NULL,
    project_id UNIQUEIDENTIFIER NOT NULL,
    provider VARCHAR(30) NOT NULL
        CONSTRAINT df_webhook_subscriptions_provider DEFAULT ('SLACK'),
    webhook_url NVARCHAR(MAX) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    is_active BIT NOT NULL
        CONSTRAINT df_webhook_subscriptions_is_active DEFAULT 1,
    created_by UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_webhook_subscriptions_created_at DEFAULT (SYSUTCDATETIME()),
    updated_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_webhook_subscriptions_updated_at DEFAULT (SYSUTCDATETIME()),
    deleted_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT pk_webhook_subscriptions PRIMARY KEY (id),
    CONSTRAINT ck_webhook_subscriptions_provider CHECK (provider IN ('SLACK')),
    CONSTRAINT ck_webhook_subscriptions_event_type CHECK (event_type IN ('TASK_DONE', 'NEW_COMMENT')),
    CONSTRAINT fk_webhook_subscriptions_project_id FOREIGN KEY (project_id) REFERENCES dbo.projects (id),
    CONSTRAINT fk_webhook_subscriptions_created_by FOREIGN KEY (created_by) REFERENCES dbo.users (id)
);

CREATE INDEX idx_webhook_subscriptions_project_active
    ON dbo.webhook_subscriptions (project_id, is_active);

CREATE TABLE dbo.webhook_events (
    id UNIQUEIDENTIFIER NOT NULL,
    project_id UNIQUEIDENTIFIER NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    payload NVARCHAR(MAX) NOT NULL
        CONSTRAINT df_webhook_events_payload DEFAULT (N'{}'),
    status VARCHAR(20) NOT NULL
        CONSTRAINT df_webhook_events_status DEFAULT ('PENDING'),
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_webhook_events_created_at DEFAULT (SYSUTCDATETIME()),
    processed_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT pk_webhook_events PRIMARY KEY (id),
    CONSTRAINT ck_webhook_events_event_type CHECK (event_type IN ('TASK_DONE', 'NEW_COMMENT')),
    CONSTRAINT ck_webhook_events_status CHECK (status IN ('PENDING', 'PROCESSED', 'FAILED')),
    CONSTRAINT fk_webhook_events_project_id FOREIGN KEY (project_id) REFERENCES dbo.projects (id)
);

CREATE INDEX idx_webhook_events_status_created_at
    ON dbo.webhook_events (status, created_at);

CREATE TABLE dbo.webhook_delivery_logs (
    id UNIQUEIDENTIFIER NOT NULL,
    webhook_event_id UNIQUEIDENTIFIER NOT NULL,
    webhook_subscription_id UNIQUEIDENTIFIER NOT NULL,
    request_payload NVARCHAR(MAX) NOT NULL
        CONSTRAINT df_webhook_delivery_logs_request_payload DEFAULT (N'{}'),
    response_status INT NULL,
    response_body NVARCHAR(MAX) NULL,
    status VARCHAR(20) NOT NULL
        CONSTRAINT df_webhook_delivery_logs_status DEFAULT ('PENDING'),
    error_message NVARCHAR(MAX) NULL,
    attempt_count INT NOT NULL
        CONSTRAINT df_webhook_delivery_logs_attempt_count DEFAULT 0,
    next_retry_at DATETIMEOFFSET(6) NULL,
    delivered_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_webhook_delivery_logs_created_at DEFAULT (SYSUTCDATETIME()),
    CONSTRAINT pk_webhook_delivery_logs PRIMARY KEY (id),
    CONSTRAINT ck_webhook_delivery_logs_status CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    CONSTRAINT fk_webhook_delivery_logs_event_id FOREIGN KEY (webhook_event_id) REFERENCES dbo.webhook_events (id),
    CONSTRAINT fk_webhook_delivery_logs_subscription_id FOREIGN KEY (webhook_subscription_id) REFERENCES dbo.webhook_subscriptions (id)
);

CREATE INDEX idx_webhook_delivery_logs_status_next_retry_at
    ON dbo.webhook_delivery_logs (status, next_retry_at);
