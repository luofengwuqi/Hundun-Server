-- Hundun Server 表结构（M2）。来源：docs/IMPLEMENTATION.md 第 3 节。
-- 用法示例：mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -p < schema.sql
CREATE DATABASE IF NOT EXISTS hundun_server DEFAULT CHARSET utf8mb4;
USE hundun_server;

CREATE TABLE IF NOT EXISTS users (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL UNIQUE,
  email         VARCHAR(128) NOT NULL UNIQUE,
  phone         VARCHAR(20)  NULL UNIQUE,          -- 选填；目前只用于「手机号 + 密码」登录
  password_hash VARCHAR(100) NOT NULL,
  status        TINYINT      NOT NULL DEFAULT 1,   -- 1 正常, 0 禁用
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS identities (
  id        BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id   BIGINT      NOT NULL,
  type      VARCHAR(16) NOT NULL,   -- ADMIN / FRIEND / ENGINEER / GUEST
  created_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_type (user_id, type)
);

CREATE TABLE IF NOT EXISTS invite_codes (
  id                 BIGINT PRIMARY KEY AUTO_INCREMENT,
  code               VARCHAR(32) NOT NULL UNIQUE,
  preset_identities  VARCHAR(64) NOT NULL,   -- 逗号分隔，如 FRIEND,ENGINEER
  max_uses           INT NOT NULL DEFAULT 1,
  used_count         INT NOT NULL DEFAULT 0,
  expires_at         DATETIME NULL,
  created_by         BIGINT NOT NULL,
  created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS invite_uses (
  id        BIGINT PRIMARY KEY AUTO_INCREMENT,
  invite_id BIGINT NOT NULL,
  user_id   BIGINT NOT NULL,
  used_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS services (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  code        VARCHAR(16) NOT NULL UNIQUE,   -- A1/S1/O1/O2/F1/F2
  category    CHAR(1) NOT NULL,              -- A/S/O/F
  name        VARCHAR(64) NOT NULL,
  description VARCHAR(255),
  url         VARCHAR(512) NOT NULL,         -- 跳转地址；仓库内用占位，真实值走配置
  lan_url     VARCHAR(512) NULL,             -- 可选：内网入口下优先使用的外部服务内网地址
  entry_type  VARCHAR(16) NULL,
  icon        VARCHAR(16) NOT NULL DEFAULT '',
  visible_identities VARCHAR(64) NOT NULL DEFAULT '',
  status      VARCHAR(16) NOT NULL DEFAULT 'online', -- online/offline/preparing
  sort_order  INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS service_help (
  service_id BIGINT PRIMARY KEY,
  enabled    BOOLEAN NOT NULL DEFAULT FALSE,
  file_name  VARCHAR(255) NOT NULL,
  html       MEDIUMTEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS service_grants (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id    BIGINT NOT NULL,
  service_id BIGINT NOT NULL,
  allow      TINYINT NOT NULL,   -- 1 单独开通, 0 单独关闭
  UNIQUE KEY uk_user_service (user_id, service_id)
);

CREATE TABLE IF NOT EXISTS admin_logs (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  actor_id   BIGINT       NOT NULL,           -- 操作人
  actor_name VARCHAR(64)  NOT NULL,           -- 操作人用户名（冗余，改名也能追溯）
  action     VARCHAR(32)  NOT NULL,           -- USER_IDENTITIES / SERVICE_GRANT / INVITE_CREATE
  target     VARCHAR(128) NOT NULL,           -- 目标描述，如用户名或邀请码
  detail     VARCHAR(512) NULL,               -- 变更前后
  ip         VARCHAR(64)  NULL,
  ok         TINYINT      NOT NULL DEFAULT 1, -- 1 成功, 0 失败
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_admin_logs_created (created_at),
  KEY idx_admin_logs_action (action)
);

CREATE TABLE IF NOT EXISTS posts (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  type         VARCHAR(16)  NOT NULL,                     -- ANNOUNCEMENT / THOUGHT / LOG
  title        VARCHAR(128) NULL,                         -- 公告与日志必填，碎碎念必须为空
  content      TEXT         NOT NULL,
  cover_url    VARCHAR(512) NULL,
  pinned       TINYINT      NOT NULL DEFAULT 0,           -- 只对公告生效
  status       VARCHAR(16)  NOT NULL DEFAULT 'published', -- published / draft
  published_at DATETIME     NULL,
  author_id    BIGINT       NOT NULL,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_posts_type_status (type, status, published_at)
);

CREATE TABLE IF NOT EXISTS post_images (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id    BIGINT       NOT NULL,
  image_url  VARCHAR(512) NOT NULL,
  sort_order INT          NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_post_images_post (post_id, sort_order, id)
);

CREATE TABLE IF NOT EXISTS software_activation_codes (
  id          BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  code        CHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
  enabled     BOOLEAN NOT NULL DEFAULT TRUE,
  device      CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
  created_at  BIGINT NOT NULL,
  bound_at    BIGINT NULL,
  CHECK ((device IS NULL AND bound_at IS NULL) OR (device IS NOT NULL AND bound_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
