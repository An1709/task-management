ALTER TABLE dbo.comments
    ADD parent_comment_id UNIQUEIDENTIFIER NULL;

ALTER TABLE dbo.comments
    ADD CONSTRAINT fk_comments_parent_comment_id
        FOREIGN KEY (parent_comment_id) REFERENCES dbo.comments (id);

CREATE INDEX idx_comments_parent_created_at
    ON dbo.comments (parent_comment_id, created_at);

CREATE TABLE dbo.comment_mentions (
    id UNIQUEIDENTIFIER NOT NULL,
    comment_id UNIQUEIDENTIFIER NOT NULL,
    mentioned_user_id UNIQUEIDENTIFIER NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT pk_comment_mentions PRIMARY KEY (id),
    CONSTRAINT uk_comment_mentions_comment_user UNIQUE (comment_id, mentioned_user_id),
    CONSTRAINT fk_comment_mentions_comment_id
        FOREIGN KEY (comment_id) REFERENCES dbo.comments (id),
    CONSTRAINT fk_comment_mentions_user_id
        FOREIGN KEY (mentioned_user_id) REFERENCES dbo.users (id)
);

CREATE INDEX idx_comment_mentions_mentioned_user_id
    ON dbo.comment_mentions (mentioned_user_id);
