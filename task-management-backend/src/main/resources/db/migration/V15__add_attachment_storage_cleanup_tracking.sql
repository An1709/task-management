SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

ALTER TABLE dbo.attachments
    ADD storage_deleted_at DATETIMEOFFSET(6) NULL,
        storage_cleanup_attempt_count INT NOT NULL
            CONSTRAINT df_attachments_storage_cleanup_attempt_count DEFAULT 0,
        storage_cleanup_next_attempt_at DATETIMEOFFSET(6) NULL,
        storage_cleanup_claimed_at DATETIMEOFFSET(6) NULL,
        storage_cleanup_error NVARCHAR(500) NULL;
GO

UPDATE dbo.attachments
SET storage_cleanup_next_attempt_at = deleted_at
WHERE deleted_at IS NOT NULL;

CREATE INDEX idx_attachments_storage_cleanup_due
    ON dbo.attachments (
        storage_deleted_at,
        storage_cleanup_next_attempt_at,
        storage_cleanup_claimed_at,
        id
    )
    WHERE deleted_at IS NOT NULL;
