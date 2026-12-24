SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF COL_LENGTH(N'dbo.users', N'security_key') IS NULL
BEGIN
    ALTER TABLE dbo.users ADD security_key CHAR(36) NULL;
END
GO

UPDATE dbo.users
   SET security_key = CONVERT(CHAR(36), NEWID())
 WHERE security_key IS NULL;
GO

IF COL_LENGTH(N'dbo.users', N'security_key') IS NOT NULL
    ALTER TABLE dbo.users ALTER COLUMN security_key CHAR(36) NOT NULL;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.users') AND name = N'ux_users_security_key'
)
    CREATE UNIQUE INDEX ux_users_security_key ON dbo.users (security_key);
GO
