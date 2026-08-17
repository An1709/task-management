ALTER TABLE dbo.email_notifications
    ADD attempt_count INT NOT NULL
            CONSTRAINT df_email_notifications_attempt_count DEFAULT 0,
        next_retry_at DATETIMEOFFSET(6) NULL,
        claimed_at DATETIMEOFFSET(6) NULL;
GO

CREATE INDEX idx_email_notifications_delivery_work
    ON dbo.email_notifications (status, next_retry_at, claimed_at, created_at, id);
GO
