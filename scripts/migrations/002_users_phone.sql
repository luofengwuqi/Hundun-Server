-- 2026-12-11：users.phone（手机号登录用），幂等守卫
SET @has := (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'users' AND column_name = 'phone'
);
SET @sql := IF(@has = 0,
  'ALTER TABLE users ADD COLUMN phone VARCHAR(20) NULL UNIQUE AFTER email',
  'DO 0');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
