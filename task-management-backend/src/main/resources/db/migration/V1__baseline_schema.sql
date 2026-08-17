CREATE TABLE users (
    id UNIQUEIDENTIFIER NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    avatar_url VARCHAR(255) NULL,
    is_active BIT NOT NULL CONSTRAINT df_users_is_active DEFAULT 1,
    system_role VARCHAR(20) NOT NULL CONSTRAINT df_users_system_role DEFAULT 'USER',
    is_root_admin BIT NOT NULL CONSTRAINT df_users_is_root_admin DEFAULT 0,
    created_at DATETIME2(7) NOT NULL,
    updated_at DATETIME2(7) NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_system_role CHECK (system_role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_root_admin CHECK (
        is_root_admin = 0 OR (system_role = 'ADMIN' AND is_active = 1)
    )
);

CREATE INDEX idx_users_email ON users (email);
CREATE UNIQUE INDEX ux_users_one_root_admin ON users (is_root_admin) WHERE is_root_admin = 1;

CREATE TABLE refresh_tokens (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    session_id UNIQUEIDENTIFIER NOT NULL,
    family_id UNIQUEIDENTIFIER NOT NULL,
    expires_at DATETIME2(7) NOT NULL,
    revoked_at DATETIME2(7) NULL,
    compromised_at DATETIME2(7) NULL,
    replaced_by_token_id UNIQUEIDENTIFIER NULL,
    created_at DATETIME2(7) NOT NULL,
    created_by_ip VARCHAR(45) NULL,
    user_agent VARCHAR(255) NULL,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_refresh_tokens_replaced_by_token_id
        FOREIGN KEY (replaced_by_token_id) REFERENCES refresh_tokens (id)
);

CREATE INDEX idx_refresh_tokens_token_hash ON refresh_tokens (token_hash);
CREATE INDEX idx_refresh_tokens_user_revoked_expires ON refresh_tokens (user_id, revoked_at, expires_at);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);
CREATE INDEX idx_refresh_tokens_session_id ON refresh_tokens (session_id);
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_user_session_family_revoked
    ON refresh_tokens (user_id, session_id, family_id, revoked_at);

CREATE TABLE projects (
    id UNIQUEIDENTIFIER NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(MAX) NULL,
    created_by UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIME2(7) NOT NULL,
    updated_at DATETIME2(7) NOT NULL,
    deleted_at DATETIME2(7) NULL,
    CONSTRAINT pk_projects PRIMARY KEY (id),
    CONSTRAINT fk_projects_created_by FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE INDEX idx_projects_deleted_at ON projects (deleted_at);

CREATE TABLE project_members (
    id UNIQUEIDENTIFIER NOT NULL,
    project_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    role VARCHAR(20) NOT NULL,
    invited_by UNIQUEIDENTIFIER NULL,
    created_at DATETIME2(7) NOT NULL,
    updated_at DATETIME2(7) NOT NULL,
    CONSTRAINT pk_project_members PRIMARY KEY (id),
    CONSTRAINT uk_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT ck_project_members_role CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER')),
    CONSTRAINT fk_project_members_project_id FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_project_members_user_id FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_project_members_invited_by FOREIGN KEY (invited_by) REFERENCES users (id)
);

CREATE INDEX idx_project_members_user_id ON project_members (user_id);
CREATE INDEX idx_project_members_project_role ON project_members (project_id, role);
CREATE UNIQUE INDEX ux_project_members_one_owner
    ON project_members (project_id)
    WHERE role = 'OWNER';

CREATE TABLE tasks (
    id UNIQUEIDENTIFIER NOT NULL,
    project_id UNIQUEIDENTIFIER NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(MAX) NULL,
    status VARCHAR(30) NOT NULL CONSTRAINT df_tasks_status DEFAULT 'TODO',
    priority VARCHAR(20) NOT NULL CONSTRAINT df_tasks_priority DEFAULT 'MEDIUM',
    assignee_id UNIQUEIDENTIFIER NULL,
    created_by UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIME2(7) NOT NULL,
    updated_at DATETIME2(7) NOT NULL,
    deleted_at DATETIME2(7) NULL,
    version BIGINT NOT NULL CONSTRAINT df_tasks_version DEFAULT 0,
    CONSTRAINT pk_tasks PRIMARY KEY (id),
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT fk_tasks_project_id FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_tasks_assignee_id FOREIGN KEY (assignee_id) REFERENCES users (id),
    CONSTRAINT fk_tasks_created_by FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE INDEX idx_tasks_project_status_priority_created_at
    ON tasks (project_id, status, priority, created_at);
CREATE INDEX idx_tasks_project_assignee ON tasks (project_id, assignee_id);

CREATE TABLE task_watchers (
    id UNIQUEIDENTIFIER NOT NULL,
    task_id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIME2(7) NOT NULL,
    CONSTRAINT pk_task_watchers PRIMARY KEY (id),
    CONSTRAINT uk_task_watchers_task_user UNIQUE (task_id, user_id),
    CONSTRAINT fk_task_watchers_task_id FOREIGN KEY (task_id) REFERENCES tasks (id),
    CONSTRAINT fk_task_watchers_user_id FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE INDEX idx_task_watchers_user_id ON task_watchers (user_id);
