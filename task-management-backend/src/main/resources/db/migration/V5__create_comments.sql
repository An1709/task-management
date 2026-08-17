CREATE TABLE comments (
    id UNIQUEIDENTIFIER NOT NULL,
    task_id UNIQUEIDENTIFIER NOT NULL,
    author_id UNIQUEIDENTIFIER NOT NULL,
    content VARCHAR(MAX) NOT NULL,
    created_at DATETIME2(7) NOT NULL,
    updated_at DATETIME2(7) NOT NULL,
    deleted_at DATETIME2(7) NULL,
    CONSTRAINT pk_comments PRIMARY KEY (id),
    CONSTRAINT fk_comments_task_id FOREIGN KEY (task_id) REFERENCES tasks (id),
    CONSTRAINT fk_comments_author_id FOREIGN KEY (author_id) REFERENCES users (id)
);

CREATE INDEX idx_comments_task_created_at
    ON comments (task_id, created_at);
