CREATE TABLE IF NOT EXISTS software_activation_codes (
  id          BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  code        CHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
  enabled     BOOLEAN NOT NULL DEFAULT TRUE,
  device      CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
  created_at  BIGINT NOT NULL,
  bound_at    BIGINT NULL,
  CHECK ((device IS NULL AND bound_at IS NULL) OR (device IS NOT NULL AND bound_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
