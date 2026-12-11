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
CONN=(-h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" -p"$DB_PASSWORD" --default-character-set=utf8mb4 "${DB_NAME:-hundun_server}")
DRY=0
[ "${1:-}" = "--dry-run" ] && DRY=1

sql() { $MYSQL_BIN "${CONN[@]}" -N -B -e "$1"; }
run_file() { $MYSQL_BIN "${CONN[@]}" < "$1"; }

$MYSQL_BIN "${CONN[@]}" -e "CREATE TABLE IF NOT EXISTS schema_migrations (
  version    VARCHAR(64) PRIMARY KEY,
  applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"

applied() { sql "SELECT COUNT(*) FROM schema_migrations WHERE version='$1'"; }
mark()    { sql "INSERT INTO schema_migrations(version) VALUES('$1')"; }
pending() { [ "$(applied "$1")" = "0" ]; }

step() { # version sql-file
  local v=$1 f=$2
  if pending "$v"; then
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
sql "SELECT version, applied_at FROM schema_migrations ORDER BY version;"
