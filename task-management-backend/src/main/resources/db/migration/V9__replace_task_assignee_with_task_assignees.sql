CREATE TABLE dbo.task_assignees (
    task_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    assigned_by UNIQUEIDENTIFIER NULL,
    assigned_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT pk_task_assignees PRIMARY KEY (task_id, user_id),
    CONSTRAINT fk_task_assignees_task_id
        FOREIGN KEY (task_id) REFERENCES dbo.tasks (id),
    CONSTRAINT fk_task_assignees_user_id
        FOREIGN KEY (user_id) REFERENCES dbo.users (id),
    CONSTRAINT fk_task_assignees_assigned_by
        FOREIGN KEY (assigned_by) REFERENCES dbo.users (id)
);

CREATE INDEX idx_task_assignees_user_task
    ON dbo.task_assignees (user_id, task_id);

INSERT INTO dbo.task_assignees (task_id, user_id, assigned_by, assigned_at)
SELECT id, assignee_id, NULL, updated_at
FROM dbo.tasks
WHERE assignee_id IS NOT NULL;

IF EXISTS (
    SELECT 1
    FROM sys.foreign_keys
    WHERE name = N'fk_tasks_assignee_id'
      AND parent_object_id = OBJECT_ID(N'dbo.tasks')
)
    ALTER TABLE dbo.tasks DROP CONSTRAINT fk_tasks_assignee_id;

IF EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'idx_tasks_project_assignee'
      AND object_id = OBJECT_ID(N'dbo.tasks')
)
    DROP INDEX idx_tasks_project_assignee ON dbo.tasks;

ALTER TABLE dbo.tasks DROP COLUMN assignee_id;
