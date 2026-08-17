IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.users')
      AND c.name = N'full_name'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.users ALTER COLUMN full_name NVARCHAR(150) NOT NULL;

IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.projects')
      AND c.name = N'name'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.projects ALTER COLUMN name NVARCHAR(150) NOT NULL;

IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.projects')
      AND c.name = N'description'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.projects ALTER COLUMN description NVARCHAR(MAX) NULL;

IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.tasks')
      AND c.name = N'title'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.tasks ALTER COLUMN title NVARCHAR(200) NOT NULL;

IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.tasks')
      AND c.name = N'description'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.tasks ALTER COLUMN description NVARCHAR(MAX) NULL;

IF EXISTS (
    SELECT 1
    FROM sys.columns c
    JOIN sys.types t ON t.user_type_id = c.user_type_id
    WHERE c.object_id = OBJECT_ID(N'dbo.comments')
      AND c.name = N'content'
      AND t.name <> N'nvarchar'
)
    ALTER TABLE dbo.comments ALTER COLUMN content NVARCHAR(MAX) NOT NULL;
