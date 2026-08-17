ALTER TABLE dbo.webhook_delivery_logs
    ADD claimed_at DATETIMEOFFSET(6) NULL;

ALTER TABLE dbo.webhook_delivery_logs
    ADD CONSTRAINT uq_webhook_delivery_logs_event_subscription
        UNIQUE (webhook_event_id, webhook_subscription_id);

CREATE INDEX idx_webhook_delivery_logs_pending_claimed_at
    ON dbo.webhook_delivery_logs (status, claimed_at, next_retry_at);
