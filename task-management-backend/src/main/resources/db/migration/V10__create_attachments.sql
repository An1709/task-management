CREATE TABLE dbo.attachments (
    id UNIQUEIDENTIFIER NOT NULL,
    task_id UNIQUEIDENTIFIER NOT NULL,
    uploaded_by UNIQUEIDENTIFIER NOT NULL,
    original_filename NVARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,
    file_url VARCHAR(MAX) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    storage_provider VARCHAR(30) NOT NULL
        CONSTRAINT df_attachments_storage_provider DEFAULT ('MINIO'),
    created_at DATETIMEOFFSET(6) NOT NULL
        CONSTRAINT df_attachments_created_at DEFAULT (SYSUTCDATETIME()),
    deleted_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT pk_attachments PRIMARY KEY (id),
    CONSTRAINT uk_attachments_stored_filename UNIQUE (stored_filename),
    CONSTRAINT ck_attachments_storage_provider
        CHECK (storage_provider IN ('MINIO', 'S3')),
    CONSTRAINT fk_attachments_task_id
        FOREIGN KEY (task_id) REFERENCES dbo.tasks (id),
    CONSTRAINT fk_attachments_uploaded_by
        FOREIGN KEY (uploaded_by) REFERENCES dbo.users (id)
);

CREATE INDEX idx_attachments_task_id
    ON dbo.attachments (task_id);
