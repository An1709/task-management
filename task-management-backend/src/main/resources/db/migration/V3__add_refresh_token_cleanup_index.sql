IF NOT EXISTS (
	SELECT 1
	FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'dbo.refresh_tokens')
		AND name = N'idx_refresh_tokens_expires_at'
)
BEGIN
	CREATE INDEX idx_refresh_tokens_expires_at ON dbo.refresh_tokens (expires_at);
END;
