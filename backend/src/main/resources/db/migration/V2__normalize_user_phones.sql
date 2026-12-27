-- Login looks phone numbers up in the form written by Identifiers.normalizePhone (no whitespace, dashes or
-- brackets). Rewrite numbers stored before that rule existed, otherwise their owners cannot sign in.
-- Rows that would end up with the same number are left unchanged: they need a manual decision, and changing
-- them would violate the unique index on phone.
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF OBJECT_ID(N'dbo.users', N'U') IS NOT NULL
    WITH canonical AS (
        SELECT phone, normalized, COUNT(*) OVER (PARTITION BY normalized) AS matches
          FROM (
              SELECT phone,
                     REPLACE(TRANSLATE(phone, '-()' + CHAR(9) + CHAR(10) + CHAR(11) + CHAR(12) + CHAR(13),
                                       '        '), ' ', '') AS normalized
                FROM dbo.users
               WHERE phone IS NOT NULL
          ) AS stored
    )
    UPDATE canonical
       SET phone = normalized
     WHERE matches = 1
       AND normalized <> ''
       AND DATALENGTH(phone) <> DATALENGTH(normalized);
GO
