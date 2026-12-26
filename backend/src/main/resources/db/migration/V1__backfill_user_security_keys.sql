-- Flyway runs before Hibernate. On an empty database dbo.users does not exist yet: every step below is then
-- skipped and Hibernate creates the table with the security_key column already in place.
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF OBJECT_ID(N'dbo.users', N'U') IS NOT NULL AND COL_LENGTH(N'dbo.users', N'security_key') IS NULL
    ALTER TABLE dbo.users ADD security_key CHAR(36) NULL;
GO

IF OBJECT_ID(N'dbo.users', N'U') IS NOT NULL
    UPDATE dbo.users
       SET security_key = CONVERT(CHAR(36), NEWID())
     WHERE security_key IS NULL;
GO

-- Only when still nullable: SQL Server refuses to alter a column that an index already depends on.
IF COLUMNPROPERTY(OBJECT_ID(N'dbo.users', N'U'), N'security_key', 'AllowsNull') = 1
    ALTER TABLE dbo.users ALTER COLUMN security_key CHAR(36) NOT NULL;
GO

IF OBJECT_ID(N'dbo.users', N'U') IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.users') AND name = N'ux_users_security_key'
)
    CREATE UNIQUE INDEX ux_users_security_key ON dbo.users (security_key);
GO
