#!/usr/bin/env bash
set -euo pipefail

if [ "${FAKE_MYSQL:-0}" = "1" ]; then
  defaults_file=${1#--defaults-extra-file=}
  [ "$defaults_file" != "$1" ]
  [ "$(stat -c '%a' "$defaults_file")" = "600" ]
  cmp "$defaults_file" "$FAKE_OPTIONS"
  printf '%s\n' "$defaults_file" >> "$FAKE_STATE/defaults-paths"
  printf '%s\n' "$@" >> "$FAKE_STATE/arguments"
  shift
  statement=
  while [ "$#" -gt 0 ]; do
    case "$1" in
      -p*|--password*) exit 90 ;;
      -e) statement=$2; shift ;;
    esac
    shift
  done
  if [ -z "$statement" ]; then
    statement=$(cat)
    printf 'FILE %s\n' "$statement" >> "$FAKE_STATE/queries"
    if [ "$FAKE_CASE" = "fail-file" ]; then exit 41; fi
    exit 0
  fi
  printf '%s\n' "$statement" >> "$FAKE_STATE/queries"
  if [ "$FAKE_CASE" = "fail-connection" ]; then exit 42; fi
  if [ "$FAKE_CASE" = "signal" ]; then kill -TERM "$MIGRATOR_PID"; exit 0; fi
  case "$statement" in
    'SELECT COUNT(*) FROM information_schema.tables'*)
      if [ "$FAKE_CASE" = "missing" ]; then printf '0\n'; else printf '1\n'; fi
      ;;
    'SELECT COUNT(*) FROM schema_migrations'*)
      if [ "$FAKE_CASE" = "fail-count" ]; then exit 43; fi
      if [ "$FAKE_CASE" = "applied" ]; then printf '1\n'; else printf '0\n'; fi
      ;;
    'SELECT version, applied_at'*) printf '001_baseline\t2026-01-01 00:00:00\n' ;;
    *)
      if [ "$FAKE_READ_ONLY" = "1" ]; then exit 91; fi
      ;;
  esac
  exit 0
fi

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
WORK_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hundun-migrate-test.XXXXXXXX")
trap 'rm -rf -- "$WORK_DIR"' EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM

mkdir -p "$WORK_DIR/project/scripts/migrations" "$WORK_DIR/project/backend/src/main/resources/db" "$WORK_DIR/tmp" "$WORK_DIR/mysql bin"
cp "$SCRIPT_DIR/migrate.sh" "$WORK_DIR/project/scripts/migrate.sh"
cp "$0" "$WORK_DIR/mysql bin/mysql"
chmod 700 "$WORK_DIR/mysql bin/mysql"
printf 'SELECT 1;\n' > "$WORK_DIR/project/backend/src/main/resources/db/schema.sql"
printf 'SELECT 2;\n' > "$WORK_DIR/project/scripts/migrations/002_fixture.sql"

PASSWORD=$' leading #;\'"\\ literal\\n\b\t\n\r trailing\n'
printf 'DB_USER=fixture_user\nDB_HOST=192.0.2.1\nDB_PORT=13306\nDB_NAME=fixture_db\nDB_PASSWORD=%q\nMIGRATOR_PID=$$\n' "$PASSWORD" > "$WORK_DIR/project/.env.local"
cat > "$WORK_DIR/expected.cnf" <<'OPTIONS'
[client]
password=" leading #;'\"\\ literal\\n\b\t\n\r trailing\n"
OPTIONS
if command -v my_print_defaults >/dev/null; then
  my_print_defaults --defaults-file="$WORK_DIR/expected.cnf" --no-login-paths --show client > "$WORK_DIR/parsed-options"
  printf -- '--password=%s\n' "$PASSWORD" > "$WORK_DIR/expected-options"
  cmp "$WORK_DIR/parsed-options" "$WORK_DIR/expected-options"
  printf 'PASS MySQL option parser password round-trip\n'
fi

run_case() {
  local name=$1 read_only=$2 expected_status=$3
  shift 3
  local state="$WORK_DIR/$name"
  local status=0
  mkdir "$state"
  env FAKE_MYSQL=1 FAKE_CASE="$name" FAKE_READ_ONLY="$read_only" FAKE_STATE="$state" FAKE_OPTIONS="$WORK_DIR/expected.cnf" MYSQL_BIN="$WORK_DIR/mysql bin/mysql" TMPDIR="$WORK_DIR/tmp" \
    bash "$WORK_DIR/project/scripts/migrate.sh" "$@" > "$state/output" 2>&1 || status=$?
  if [ "$status" != "$expected_status" ]; then
    cat "$state/output"
    printf 'FAIL %s exited %s, expected %s\n' "$name" "$status" "$expected_status" >&2
    exit 1
  fi
  while IFS= read -r defaults_file; do
    [ ! -e "$defaults_file" ]
  done < "$state/defaults-paths"
  [ -z "$(find "$WORK_DIR/tmp" -type f -print -quit)" ]
  rg -q -x '192.0.2.1' "$state/arguments"
  rg -q -x '13306' "$state/arguments"
  rg -q -x 'fixture_user' "$state/arguments"
  rg -q -x 'fixture_db' "$state/arguments"
  if rg -q -F -- ' leading #;' "$state/arguments"; then exit 1; fi
  printf 'PASS %s\n' "$name"
}

run_case missing 1 0 --dry-run
[ "$(wc -l < "$WORK_DIR/missing/queries")" -eq 1 ]
[ "$(rg -c '^WOULD APPLY' "$WORK_DIR/missing/output")" -eq 2 ]

run_case applied 1 0 --dry-run
[ "$(rg -c '^skip ' "$WORK_DIR/applied/output")" -eq 2 ]

run_case pending 1 0 --dry-run
[ "$(rg -c '^WOULD APPLY' "$WORK_DIR/pending/output")" -eq 2 ]

run_case apply 0 0
[ "$(rg -c '^FILE ' "$WORK_DIR/apply/queries")" -eq 2 ]
[ "$(rg -c '^INSERT INTO schema_migrations' "$WORK_DIR/apply/queries")" -eq 2 ]
rg -q '^CREATE TABLE IF NOT EXISTS schema_migrations' "$WORK_DIR/apply/queries"

run_case fail-file 0 41
if rg -q '^INSERT INTO schema_migrations' "$WORK_DIR/fail-file/queries"; then exit 1; fi

run_case fail-connection 1 42 --dry-run
run_case fail-count 1 43 --dry-run
if rg -q '^WOULD APPLY|^skip ' "$WORK_DIR/fail-count/output"; then exit 1; fi
run_case signal 1 143 --dry-run

printf 'PASS migration credential escaping, file permissions, read-only preview and failure cleanup\n'
