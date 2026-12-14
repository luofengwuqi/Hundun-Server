-- 2026-12-14：关于屏内容（荣誉 / 作品 / 外链）入库，幂等守卫
-- 建表：表不存在才 CREATE，重复执行不报错
SET @sql := IF(
  NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'about_honors'
  ),
  'CREATE TABLE about_honors (
     id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
     year        VARCHAR(16)  NOT NULL,
     text        VARCHAR(255) NOT NULL,
     sort_order  INT          NOT NULL DEFAULT 0,
     visible     TINYINT      NOT NULL DEFAULT 1,
     created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
     updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
     KEY idx_about_honors_list (visible, sort_order, id)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'about_works'
  ),
  'CREATE TABLE about_works (
     id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
     name        VARCHAR(64)  NOT NULL,
     tag         VARCHAR(64)  NULL,
     href        VARCHAR(512) NOT NULL,
     description VARCHAR(1024) NULL,
     sort_order  INT          NOT NULL DEFAULT 0,
     visible     TINYINT      NOT NULL DEFAULT 1,
     created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
     updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
     KEY idx_about_works_list (visible, sort_order, id)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'about_socials'
  ),
  'CREATE TABLE about_socials (
     id          BIGINT       PRIMARY KEY AUTO_INCREMENT,
     title       VARCHAR(64)  NOT NULL,
     alt         VARCHAR(64)  NOT NULL,
     icon_url    VARCHAR(512) NOT NULL,
     href        VARCHAR(512) NOT NULL,
     sort_order  INT          NOT NULL DEFAULT 0,
     visible     TINYINT      NOT NULL DEFAULT 1,
     created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
     updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
     KEY idx_about_socials_list (visible, sort_order, id)
   ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 种子：按业务唯一键守卫，重复执行不插入双份
SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_honors WHERE text = '「挑战杯」河南省大学生创业计划竞赛 · 金奖（团队）'),
  'INSERT INTO about_honors (year, text, sort_order, visible) VALUES
     (''2026'', ''「挑战杯」河南省大学生创业计划竞赛 · 金奖（团队）'', 10, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_honors WHERE text = 'WaytoAGI 1024 超能 Coding 周末 · 优秀作品奖｜作品《拾物馆》，两天从想法做到能跑'),
  'INSERT INTO about_honors (year, text, sort_order, visible) VALUES
     (''2026'', ''WaytoAGI 1024 超能 Coding 周末 · 优秀作品奖｜作品《拾物馆》，两天从想法做到能跑'', 20, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_works WHERE name = 'Hundun Bone'),
  'INSERT INTO about_works (name, tag, href, description, sort_order, visible) VALUES
     (''Hundun Bone'', ''手写'', ''https://github.com/luofengwuqi/Hundun-Bone'',
      ''后台管理系统骨架。Spring Boot + MyBatis + MySQL + Redis + JWT，文件走 OSS，邮件走 SMTP。设计上想兼顾两件事：让用户尽量自由，也别让程序太脆弱'', 10, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_works WHERE name = 'Hundun Desktop'),
  'INSERT INTO about_works (name, tag, href, description, sort_order, visible) VALUES
     (''Hundun Desktop'', ''Electron 28 + Vue 3'', ''https://github.com/luofengwuqi/Hundun-Desktop'',
      ''复古像素风桌面工具，母程序 + 卡带式子程序，功能做成卡带，插上就用'', 20, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_works WHERE name = 'Hundun Server'),
  'INSERT INTO about_works (name, tag, href, description, sort_order, visible) VALUES
     (''Hundun Server'', NULL, ''https://github.com/luofengwuqi/Hundun-Server'', NULL, 30, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_works WHERE name = '拾物馆'),
  'INSERT INTO about_works (name, tag, href, description, sort_order, visible) VALUES
     (''拾物馆'', ''团队 5 人 · 我负责后端'', ''https://github.com/kumu314/Museum-of-Old-Objects-and-Memories'',
      ''把旧物做成可以分享的线上纪念展。上传照片与讲述，生成 3D 模型和展签草稿，确认后发布成一条需登录的参观链接。Next.js 16 + TypeScript + PostgreSQL 18'', 40, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_socials WHERE title = 'GitHub'),
  'INSERT INTO about_socials (title, alt, icon_url, href, sort_order, visible) VALUES
     (''GitHub'', ''GitHub'', ''/logos/github.svg'', ''https://github.com/luofengwuqi'', 10, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_socials WHERE title = 'Gitee'),
  'INSERT INTO about_socials (title, alt, icon_url, href, sort_order, visible) VALUES
     (''Gitee'', ''Gitee'', ''/logos/gitee.svg'', ''https://gitee.com/luofengwuqi'', 20, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
  NOT EXISTS (SELECT 1 FROM about_socials WHERE title = 'bilibili'),
  'INSERT INTO about_socials (title, alt, icon_url, href, sort_order, visible) VALUES
     (''bilibili'', ''bilibili'', ''/logos/bilibili.svg'', ''https://space.bilibili.com/621178064'', 30, 1)',
  'DO 0'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
