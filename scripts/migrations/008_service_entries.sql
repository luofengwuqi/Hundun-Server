SELECT CONCAT_WS(', ',
  IF(COUNT(IF(column_name = 'entry_type', 1, NULL)) = 0, 'ADD COLUMN entry_type VARCHAR(16) NULL', NULL),
  IF(COUNT(IF(column_name = 'icon', 1, NULL)) = 0, 'ADD COLUMN icon VARCHAR(16) NOT NULL DEFAULT ''''', NULL),
  IF(COUNT(IF(column_name = 'visible_identities', 1, NULL)) = 0,
    'ADD COLUMN visible_identities VARCHAR(64) NOT NULL DEFAULT ''''', NULL)
) INTO @service_columns
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'services';

SET @service_sql := IF(@service_columns = '', 'DO 0', CONCAT('ALTER TABLE services ', @service_columns));
PREPARE service_stmt FROM @service_sql;
EXECUTE service_stmt;
DEALLOCATE PREPARE service_stmt;

UPDATE services
SET entry_type = CASE
      WHEN code IN ('A2', 'A3') OR (LEFT(TRIM(url), 1) = '/' AND LEFT(TRIM(url), 2) <> '//') THEN 'INTERNAL'
      ELSE 'EXTERNAL'
    END,
    url = CASE code WHEN 'A2' THEN '/admin' WHEN 'A3' THEN '/write' ELSE url END,
    icon = CASE code
      WHEN 'A1' THEN 'cpu' WHEN 'A2' THEN 'settings' WHEN 'A3' THEN 'edit' WHEN 'S1' THEN 'monitor'
      WHEN 'O1' THEN 'link' WHEN 'O2' THEN 'link' WHEN 'F1' THEN 'cpu' WHEN 'F2' THEN 'folder' ELSE icon
    END
WHERE entry_type IS NULL;

UPDATE services
SET status = 'preparing'
WHERE status = 'online' AND entry_type = 'EXTERNAL'
  AND LOWER(TRIM(url)) REGEXP '^https?://([^/:?#]+[.])?invalid[.]?([:/?#]|$)';
