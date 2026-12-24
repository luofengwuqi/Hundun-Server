SET @has_last_login_at = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'last_login_at'
);
SET @last_login_ddl = IF(@has_last_login_at = 0,
    'ALTER TABLE users ADD COLUMN last_login_at DATETIME NULL', 'SELECT 1');
PREPARE last_login_statement FROM @last_login_ddl;
EXECUTE last_login_statement;
DEALLOCATE PREPARE last_login_statement;
