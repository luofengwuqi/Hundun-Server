-- 2026-12-22：关于屏“在别处找到我”新增邮箱入口，幂等守卫
SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_socials WHERE href = 'mailto:luofengwuqi@gmail.com'),
  'INSERT INTO about_socials (title, alt, icon_url, href, sort_order, visible) VALUES
     (''邮箱'', ''邮箱'', ''/logos/email.svg'', ''mailto:luofengwuqi@gmail.com'', 40, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
