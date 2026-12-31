SET @has_lan_url = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'services' AND column_name = 'lan_url'
);
SET @lan_url_ddl = IF(@has_lan_url = 0,
    'ALTER TABLE services ADD COLUMN lan_url VARCHAR(512) NULL AFTER url', 'SELECT 1');
PREPARE lan_url_statement FROM @lan_url_ddl;
EXECUTE lan_url_statement;
DEALLOCATE PREPARE lan_url_statement;
