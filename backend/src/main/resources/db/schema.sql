-- Hundun Server 表结构（M2）。来源：docs/IMPLEMENTATION.md 第 3 节。
-- 用法示例：mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -p < schema.sql
CREATE DATABASE IF NOT EXISTS hundun_server DEFAULT CHARSET utf8mb4;
USE hundun_server;

CREATE TABLE IF NOT EXISTS users (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL UNIQUE,
  email         VARCHAR(128) NOT NULL UNIQUE,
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
  status      VARCHAR(16) NOT NULL DEFAULT 'online', -- online/offline/preparing
  sort_order  INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS service_grants (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id    BIGINT NOT NULL,
  service_id BIGINT NOT NULL,
  allow      TINYINT NOT NULL,   -- 1 单独开通, 0 单独关闭
  UNIQUE KEY uk_user_service (user_id, service_id)
);
