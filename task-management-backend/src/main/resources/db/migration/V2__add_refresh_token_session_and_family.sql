IF COL_LENGTH(N'dbo.refresh_tokens', N'session_id') IS NULL
BEGIN
	ALTER TABLE dbo.refresh_tokens ADD session_id UNIQUEIDENTIFIER NULL;
END;

IF COL_LENGTH(N'dbo.refresh_tokens', N'family_id') IS NULL
BEGIN
	ALTER TABLE dbo.refresh_tokens ADD family_id UNIQUEIDENTIFIER NULL;
END;

IF COL_LENGTH(N'dbo.refresh_tokens', N'compromised_at') IS NULL
BEGIN
	ALTER TABLE dbo.refresh_tokens ADD compromised_at DATETIMEOFFSET NULL;
END;

GO

IF EXISTS (
	SELECT 1
	FROM dbo.refresh_tokens
	WHERE replaced_by_token_id IS NOT NULL
	GROUP BY replaced_by_token_id
	HAVING COUNT(*) > 1
)
BEGIN
	THROW 51000, 'Cannot migrate refresh token chains with multiple predecessors.', 1;
END;

DECLARE @token_chains TABLE (
	token_id UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
	root_token_id UNIQUEIDENTIFIER NOT NULL
);

;WITH token_chains AS (
	SELECT refresh_token.id AS token_id, refresh_token.id AS root_token_id
	FROM dbo.refresh_tokens AS refresh_token
	WHERE NOT EXISTS (
		SELECT 1
		FROM dbo.refresh_tokens AS predecessor
		WHERE predecessor.replaced_by_token_id = refresh_token.id
	)

	UNION ALL

	SELECT successor.id AS token_id, token_chains.root_token_id
	FROM token_chains
	JOIN dbo.refresh_tokens AS current_token ON current_token.id = token_chains.token_id
	JOIN dbo.refresh_tokens AS successor ON successor.id = current_token.replaced_by_token_id
)
INSERT INTO @token_chains (token_id, root_token_id)
SELECT token_id, root_token_id
FROM token_chains
OPTION (MAXRECURSION 32767);

IF (SELECT COUNT_BIG(*) FROM @token_chains) <> (SELECT COUNT_BIG(*) FROM dbo.refresh_tokens)
BEGIN
	THROW 51001, 'Cannot migrate cyclic refresh token chains.', 1;
END;

DECLARE @identity_seeds TABLE (
	root_token_id UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
	session_id UNIQUEIDENTIFIER NOT NULL,
	family_id UNIQUEIDENTIFIER NOT NULL
);

INSERT INTO @identity_seeds (root_token_id, session_id, family_id)
SELECT root_token_id, NEWID(), NEWID()
FROM @token_chains
GROUP BY root_token_id;

UPDATE refresh_token
SET
	refresh_token.session_id = identity_seed.session_id,
	refresh_token.family_id = identity_seed.family_id
FROM dbo.refresh_tokens AS refresh_token
JOIN @token_chains AS token_chain ON token_chain.token_id = refresh_token.id
JOIN @identity_seeds AS identity_seed ON identity_seed.root_token_id = token_chain.root_token_id;

ALTER TABLE dbo.refresh_tokens ALTER COLUMN session_id UNIQUEIDENTIFIER NOT NULL;
ALTER TABLE dbo.refresh_tokens ALTER COLUMN family_id UNIQUEIDENTIFIER NOT NULL;

IF NOT EXISTS (
	SELECT 1
	FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'dbo.refresh_tokens')
		AND name = N'idx_refresh_tokens_session_id'
)
BEGIN
	CREATE INDEX idx_refresh_tokens_session_id ON dbo.refresh_tokens (session_id);
END;

IF NOT EXISTS (
	SELECT 1
	FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'dbo.refresh_tokens')
		AND name = N'idx_refresh_tokens_family_id'
)
BEGIN
	CREATE INDEX idx_refresh_tokens_family_id ON dbo.refresh_tokens (family_id);
END;

IF NOT EXISTS (
	SELECT 1
	FROM sys.indexes
	WHERE object_id = OBJECT_ID(N'dbo.refresh_tokens')
		AND name = N'idx_refresh_tokens_user_session_family_revoked'
)
BEGIN
	CREATE INDEX idx_refresh_tokens_user_session_family_revoked
		ON dbo.refresh_tokens (user_id, session_id, family_id, revoked_at);
END;
