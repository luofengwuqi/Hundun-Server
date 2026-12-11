-- 2026-12-11 给已有库补 phone 列（schema.sql 只对新库生效）
-- 用法：mysql ... hundun_server < backend/src/main/resources/db/migrate-phone.sql
ALTER TABLE users
  ADD COLUMN phone VARCHAR(20) NULL AFTER email,
  ADD UNIQUE KEY uk_users_phone (phone);
