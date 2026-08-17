SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

IF COL_LENGTH('dbo.tasks', 'version') IS NULL
BEGIN
    ALTER TABLE dbo.tasks
        ADD version BIGINT NOT NULL
            CONSTRAINT df_tasks_version DEFAULT 0 WITH VALUES;
END;

IF COL_LENGTH('dbo.users', 'system_role') IS NULL
BEGIN
    ALTER TABLE dbo.users
        ADD system_role VARCHAR(20) NOT NULL
            CONSTRAINT df_users_system_role DEFAULT 'USER' WITH VALUES;
END;

IF COL_LENGTH('dbo.users', 'is_root_admin') IS NULL
BEGIN
    ALTER TABLE dbo.users
        ADD is_root_admin BIT NOT NULL
            CONSTRAINT df_users_is_root_admin DEFAULT 0 WITH VALUES;
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'ux_project_members_one_owner'
      AND object_id = OBJECT_ID('dbo.project_members')
)
BEGIN
    CREATE UNIQUE INDEX ux_project_members_one_owner
        ON dbo.project_members (project_id)
        WHERE role = 'OWNER';
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'ux_users_one_root_admin'
      AND object_id = OBJECT_ID('dbo.users')
)
BEGIN
    CREATE UNIQUE INDEX ux_users_one_root_admin
        ON dbo.users (is_root_admin)
        WHERE is_root_admin = 1;
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'idx_tasks_project_assignee'
      AND object_id = OBJECT_ID('dbo.tasks')
)
BEGIN
    CREATE INDEX idx_tasks_project_assignee
        ON dbo.tasks (project_id, assignee_id);
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'ck_project_members_role'
)
BEGIN
    ALTER TABLE dbo.project_members WITH CHECK
        ADD CONSTRAINT ck_project_members_role
        CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER'));
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'ck_users_system_role'
)
BEGIN
    ALTER TABLE dbo.users WITH CHECK
        ADD CONSTRAINT ck_users_system_role
        CHECK (system_role IN ('USER', 'ADMIN'));
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'ck_users_root_admin'
)
BEGIN
    ALTER TABLE dbo.users WITH CHECK
        ADD CONSTRAINT ck_users_root_admin
        CHECK (is_root_admin = 0 OR (system_role = 'ADMIN' AND is_active = 1));
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'ck_tasks_status'
)
BEGIN
    ALTER TABLE dbo.tasks WITH CHECK
        ADD CONSTRAINT ck_tasks_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE'));
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'ck_tasks_priority'
)
BEGIN
    ALTER TABLE dbo.tasks WITH CHECK
        ADD CONSTRAINT ck_tasks_priority
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH'));
END;
