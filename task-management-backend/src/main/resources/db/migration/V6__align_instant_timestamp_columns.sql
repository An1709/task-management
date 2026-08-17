SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;

DECLARE @refresh_tokens_needs_alignment BIT = CASE WHEN EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.refresh_tokens')
      AND c.name IN (N'expires_at', N'revoked_at', N'compromised_at', N'created_at')
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
) THEN 1 ELSE 0 END;

IF @refresh_tokens_needs_alignment = 1
BEGIN
    DROP INDEX IF EXISTS idx_refresh_tokens_user_revoked_expires ON dbo.refresh_tokens;
    DROP INDEX IF EXISTS idx_refresh_tokens_expires_at ON dbo.refresh_tokens;
    DROP INDEX IF EXISTS idx_refresh_tokens_user_session_family_revoked ON dbo.refresh_tokens;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.refresh_tokens') AND c.name = N'expires_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.refresh_tokens ALTER COLUMN expires_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.refresh_tokens') AND c.name = N'revoked_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.refresh_tokens ALTER COLUMN revoked_at DATETIMEOFFSET(6) NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.refresh_tokens') AND c.name = N'compromised_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.refresh_tokens ALTER COLUMN compromised_at DATETIMEOFFSET(6) NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.refresh_tokens') AND c.name = N'created_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.refresh_tokens ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

    CREATE INDEX idx_refresh_tokens_user_revoked_expires
        ON dbo.refresh_tokens (user_id, revoked_at, expires_at);
    CREATE INDEX idx_refresh_tokens_expires_at
        ON dbo.refresh_tokens (expires_at);
    CREATE INDEX idx_refresh_tokens_user_session_family_revoked
        ON dbo.refresh_tokens (user_id, session_id, family_id, revoked_at);
END;

IF EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.users') AND c.name = N'created_at'
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
)
    ALTER TABLE dbo.users ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

IF EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.users') AND c.name = N'updated_at'
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
)
    ALTER TABLE dbo.users ALTER COLUMN updated_at DATETIMEOFFSET(6) NOT NULL;

DECLARE @projects_needs_alignment BIT = CASE WHEN EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.projects')
      AND c.name IN (N'created_at', N'updated_at', N'deleted_at')
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
) THEN 1 ELSE 0 END;

IF @projects_needs_alignment = 1
BEGIN
    DROP INDEX IF EXISTS idx_projects_deleted_at ON dbo.projects;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.projects') AND c.name = N'created_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.projects ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.projects') AND c.name = N'updated_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.projects ALTER COLUMN updated_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.projects') AND c.name = N'deleted_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.projects ALTER COLUMN deleted_at DATETIMEOFFSET(6) NULL;

    CREATE INDEX idx_projects_deleted_at ON dbo.projects (deleted_at);
END;

IF EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.project_members') AND c.name = N'created_at'
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
)
    ALTER TABLE dbo.project_members ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

IF EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.project_members') AND c.name = N'updated_at'
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
)
    ALTER TABLE dbo.project_members ALTER COLUMN updated_at DATETIMEOFFSET(6) NOT NULL;

DECLARE @tasks_needs_alignment BIT = CASE WHEN EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.tasks')
      AND c.name IN (N'created_at', N'updated_at', N'deleted_at')
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
) THEN 1 ELSE 0 END;

IF @tasks_needs_alignment = 1
BEGIN
    DROP INDEX IF EXISTS idx_tasks_project_status_priority_created_at ON dbo.tasks;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.tasks') AND c.name = N'created_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.tasks ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.tasks') AND c.name = N'updated_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.tasks ALTER COLUMN updated_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.tasks') AND c.name = N'deleted_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.tasks ALTER COLUMN deleted_at DATETIMEOFFSET(6) NULL;

    CREATE INDEX idx_tasks_project_status_priority_created_at
        ON dbo.tasks (project_id, status, priority, created_at);
END;

IF EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.task_watchers') AND c.name = N'created_at'
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
)
    ALTER TABLE dbo.task_watchers ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

DECLARE @comments_needs_alignment BIT = CASE WHEN EXISTS (
    SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.comments')
      AND c.name IN (N'created_at', N'updated_at', N'deleted_at')
      AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
) THEN 1 ELSE 0 END;

IF @comments_needs_alignment = 1
BEGIN
    DROP INDEX IF EXISTS idx_comments_task_created_at ON dbo.comments;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.comments') AND c.name = N'created_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.comments ALTER COLUMN created_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.comments') AND c.name = N'updated_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.comments ALTER COLUMN updated_at DATETIMEOFFSET(6) NOT NULL;

    IF EXISTS (
        SELECT 1 FROM sys.columns c JOIN sys.types t ON t.user_type_id = c.user_type_id
        WHERE c.object_id = OBJECT_ID(N'dbo.comments') AND c.name = N'deleted_at'
          AND (t.name <> N'datetimeoffset' OR c.scale <> 6)
    )
        ALTER TABLE dbo.comments ALTER COLUMN deleted_at DATETIMEOFFSET(6) NULL;

    CREATE INDEX idx_comments_task_created_at
        ON dbo.comments (task_id, created_at);
END;
