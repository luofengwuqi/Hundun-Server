#!/usr/bin/env bash
# 数据库迁移：幂等、可重复执行、带版本记录。
# 用法：./scripts/migrate.sh            （从仓库根 .env.local 读连接信息）
#       ./scripts/migrate.sh --dry-run  （只打印将执行什么）
#
# 约定：
#   - 基线 schema 始终用 backend/src/main/resources/db/schema.sql（全部 CREATE TABLE IF NOT EXISTS，可重复跑）
#   - 后续结构变更追加到 scripts/migrations/NNN_*.sql，按文件名顺序执行
#   - 每个文件执行成功后写入 schema_migrations(version)，失败即停并回显错误
set -euo pipefail

cd "$(dirname "$0")/.."
set -a
. ./.env.local
set +a

MYSQL_BIN=${MYSQL_BIN:-mysql}
DRY=0
[ "${1:-}" = "--dry-run" ] && DRY=1

MYSQL_DEFAULTS=$(mktemp "${TMPDIR:-/tmp}/hundun-migrate.XXXXXXXX")
trap 'rm -f -- "$MYSQL_DEFAULTS"' EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM
chmod 600 "$MYSQL_DEFAULTS"

mysql_option_value() {
  local value=$1
  value=${value//\\/\\\\}
  value=${value//\"/\\\"}
  value=${value//$'\b'/\\b}
  value=${value//$'\t'/\\t}
  value=${value//$'\n'/\\n}
  value=${value//$'\r'/\\r}
  printf '"%s"' "$value"
}

printf '[client]\npassword=%s\n' "$(mysql_option_value "$DB_PASSWORD")" > "$MYSQL_DEFAULTS"
CONN=(--defaults-extra-file="$MYSQL_DEFAULTS" -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" --default-character-set=utf8mb4 "${DB_NAME:-hundun_server}")

sql() { "$MYSQL_BIN" "${CONN[@]}" -N -B -e "$1"; }
run_file() { "$MYSQL_BIN" "${CONN[@]}" < "$1"; }

MIGRATIONS_PRESENT=1
if [ "$DRY" = "1" ]; then
  MIGRATIONS_PRESENT=$(sql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'schema_migrations';")
else
  sql "CREATE TABLE IF NOT EXISTS schema_migrations (
  version    VARCHAR(64) PRIMARY KEY,
  applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
fi

applied() {
  if [ "$MIGRATIONS_PRESENT" = "0" ]; then printf '0\n'; else
    sql "SELECT COUNT(*) FROM schema_migrations WHERE version='$1'"
  fi
}
mark()    { sql "INSERT INTO schema_migrations(version) VALUES('$1')"; }

step() { # version sql-file
  local v=$1 f=$2
  local count
  count=$(applied "$v")
  if [ "$count" = "0" ]; then
    if [ "$DRY" = "1" ]; then echo "WOULD APPLY  $v  ($f)"; else
      echo "APPLY        $v  ($f)"
      run_file "$f"
      mark "$v"
    fi
  else
    echo "skip         $v  (已应用)"
  fi
}

echo "== 1) 基线 schema =="
step 001_baseline backend/src/main/resources/db/schema.sql

echo
echo "== 2) 增量迁移（scripts/migrations）=="
shopt -s nullglob
for f in scripts/migrations/*.sql; do
  v=$(basename "$f" .sql)
  step "$v" "$f"
done

echo
echo "== 已应用版本 =="
if [ "$MIGRATIONS_PRESENT" = "1" ]; then
  sql "SELECT version, applied_at FROM schema_migrations ORDER BY version;"
else
  echo "迁移记录表尚未创建"
fi
