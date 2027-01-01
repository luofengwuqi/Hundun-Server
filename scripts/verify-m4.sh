#!/usr/bin/env bash
# M4 HTTP 实测：注册发放服务、个人授权与后台权限
# 对照 docs/IMPLEMENTATION.md §6 与 docs/ACCEPTANCE.md A01、A10、A11。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m4.sh   （BASE 缺省为 5757）
set -euo pipefail
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a
: "${DB_USER:?需要设置 DB_USER}" "${DB_PASSWORD?需要设置 DB_PASSWORD}"

BASE=${BASE:-http://127.0.0.1:5757}
umask 077
RUN_ID=$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')
WORK_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hundun-m4.XXXXXXXX")
RUN="m4test${RUN_ID}"
CODE_PREFIX="M4TEST${RUN_ID}"
OUT="$WORK_DIR/results.txt"
BODY="$WORK_DIR/body.json"
MYSQL_DEFAULTS="$WORK_DIR/mysql.cnf"
USERS="'${RUN}_guest','${RUN}_friend','${RUN}_engineer','${RUN}_admin','${RUN}_mix'"
OWNED_INVITES="''"
MYSQL_READY=0
PASS=0
FAIL=0

sql() {
  mysql --defaults-extra-file="$MYSQL_DEFAULTS" -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" "${DB_NAME:-hundun_server}" -N -B -e "$1"
}
redis_cli() (
  unset REDISCLI_AUTH
  if [ -n "${REDIS_PASSWORD:-}" ]; then export REDISCLI_AUTH="$REDIS_PASSWORD"; fi
  redis-cli -h "${REDIS_HOST:-127.0.0.1}" -p "${REDIS_PORT:-6379}" -n "${SPRING_DATA_REDIS_DATABASE:-0}" "$@"
)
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
cleanup() {
  local status=$? user_id user_ids owned_user_ids=0 cleanup_failed=0
  set +e
  if [ "$MYSQL_READY" -eq 1 ]; then
    if user_ids=$(sql "SELECT u.id FROM users u WHERE u.username IN ($USERS)"); then
      while IFS= read -r user_id; do
        if [[ "$user_id" =~ ^[0-9]+$ ]]; then
          owned_user_ids+=",$user_id"
          redis_cli del "sessions:$user_id" "token:$user_id" >/dev/null || cleanup_failed=1
        fi
      done <<< "$user_ids"
      sql "START TRANSACTION;
        DELETE FROM service_grants WHERE user_id IN ($owned_user_ids);
        DELETE FROM identities WHERE user_id IN ($owned_user_ids);
        DELETE FROM invite_uses WHERE user_id IN ($owned_user_ids);
        DELETE FROM users WHERE id IN ($owned_user_ids);
        COMMIT;" >/dev/null || cleanup_failed=1
      if [ "$OWNED_INVITES" != "''" ]; then
        sql "START TRANSACTION;
          DELETE FROM invite_uses WHERE invite_id IN (SELECT id FROM invite_codes WHERE code IN ($OWNED_INVITES));
          DELETE FROM invite_codes WHERE code IN ($OWNED_INVITES);
          COMMIT;" >/dev/null || cleanup_failed=1
      fi
    else
      cleanup_failed=1
    fi
  fi
  rm -rf -- "$WORK_DIR" || cleanup_failed=1
  if [ "$cleanup_failed" -ne 0 ]; then
    printf '清理未完全成功，请检查本轮前缀 %s\n' "$RUN" >&2
    if [ "$status" -eq 0 ]; then status=1; fi
  fi
  exit "$status"
}
trap cleanup EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM
printf '[client]\npassword=%s\n' "$(mysql_option_value "$DB_PASSWORD")" > "$MYSQL_DEFAULTS"
chmod 600 "$MYSQL_DEFAULTS"
MYSQL_READY=1
: > "$OUT"

req() {
  local method=$1 path=$2 json=${3:-} token=${4:-}
  if [ "$method" = "POST" ] && [ "$path" = "/api/auth/register" ]; then sleep 13; fi
  local args=(-sS -o "$BODY" -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat "$BODY"; }
codes() { { grep -o '"code":"[A-Za-z0-9]*"' "$BODY" || true; } | sed 's/.*:"//; s/"$//' | sort | paste -sd, -; }

check() {
  local desc=$1 want=$2 got=$3
  if [ "$want" = "$got" ]; then
    PASS=$((PASS + 1)); printf 'PASS  %s\n        可见=%s\n' "$desc" "$got" >>"$OUT"
  else
    FAIL=$((FAIL + 1)); printf 'FAIL  %s\n        期望=%s 实际=%s；body=%s\n' "$desc" "$want" "$got" "$(body)" >>"$OUT"
  fi
}
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }

echo "=== M4 HTTP 实测 @ $BASE ===" >>"$OUT"
printf '本轮测试前缀 %s；注册请求间隔 13 秒，结束后清理本轮数据\n' "$RUN" >>"$OUT"

# ---------- 造数：邀请码 + 注册 ----------
OWNER=$(sql "SELECT COALESCE(MIN(id), 0) FROM users")
plant() {
  sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_$1', '$2', 9, 0, NULL, ${OWNER:-0})"
  OWNED_INVITES+=",'${CODE_PREFIX}_$1'"
}
plant GUEST 'GUEST'; plant FRIEND 'FRIEND'; plant ENGINEER 'ENGINEER'; plant ADMIN 'ADMIN'; plant MIX 'FRIEND,ENGINEER'

register() { # register <name> <invite-suffix> -> 打印 token
  local name=$1 suffix=$2 status
  status=$(req POST /api/auth/register "{\"username\":\"${RUN}_${name}\",\"email\":\"${RUN}_${name}@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_${suffix}\"}") || return 1
  if [ "$status" != 200 ]; then printf '注册失败，账号=%s HTTP=%s\n' "${RUN}_${name}" "$status" >&2; return 1; fi
  json_field "$(body)" token
}
TOKEN_GUEST=$(register guest GUEST)
TOKEN_FRIEND=$(register friend FRIEND)
TOKEN_ENGINEER=$(register engineer ENGINEER)
TOKEN_ADMIN=$(register admin ADMIN)
TOKEN_MIX=$(register mix MIX)
for t in "$TOKEN_GUEST" "$TOKEN_FRIEND" "$TOKEN_ENGINEER" "$TOKEN_ADMIN" "$TOKEN_MIX"; do
  [ -n "$t" ] || { echo "注册失败，终止"; cat "$OUT"; exit 1; }
done

svc() { req GET /api/services '' "$1" >/dev/null || return 1; codes; }
SID() { sql "SELECT id FROM services WHERE code = '$1'"; }
GRANT() { sql "INSERT INTO service_grants (user_id, service_id, allow) VALUES ((SELECT id FROM users WHERE username='${RUN}_$1'), $(SID "$2"), $3) ON DUPLICATE KEY UPDATE allow=$3"; }

# ---------- 基线：各身份默认可见集 ----------
check "A07 Guest 只看到 O 类"            "O1,O2"          "$(svc "$TOKEN_GUEST")"
check "A08 Friend 看到 F 类"             "F1,F2"          "$(svc "$TOKEN_FRIEND")"
check "Engineer 看到 S 类"               "S1"             "$(svc "$TOKEN_ENGINEER")"
check "A01 Friend+Engineer 取并集"       "F1,F2,S1"       "$(svc "$TOKEN_MIX")"
check "Admin 看到 A/S/O/F 全部"          "A1,A2,A3,A6,F1,F2,O1,O2,S1" "$(svc "$TOKEN_ADMIN")"

# ---------- 跳转字段与排序（在改动授权前验） ----------
svc "$TOKEN_ADMIN" >/dev/null
ORDER=$({ grep -o '"sortOrder":[0-9]*' "$BODY" || true; } | sed 's/.*://' | paste -sd, -)
check "初始清单先列可用服务，各状态组内按 sortOrder 升序" "20,25,35,10,30,40,50,60,70" "$ORDER"
A2URL=$({ grep -o '"code":"A2"[^}]*' "$BODY" || true; } | sed -n 's/.*"url":"\([^"]*\)".*/\1/p')
check "A2 管理入口是站内路由 /admin"     "/admin"         "$A2URL"
s=$(req GET /api/services); check "未登录请求服务列表 → 401" "401" "$s"

# ---------- 个人覆盖 ----------
GRANT guest F1 1
check "A10 Guest 单独开通 F1 后可见 F1"  "F1,O1,O2"       "$(svc "$TOKEN_GUEST")"
GRANT friend F2 0
check "A11 Friend 单独关闭 F2 后不可见"  "F1"             "$(svc "$TOKEN_FRIEND")"
GUEST_ID=$(sql "SELECT id FROM users WHERE username='${RUN}_guest'")
set_guest_grant() {
  req PATCH "/api/admin/users/$GUEST_ID/services" "{\"serviceId\":$(SID "$1"),\"allow\":$2}" "$TOKEN_ADMIN"
}
check "管理员可为普通用户开通 A 类独立服务" "200" "$(set_guest_grant A1 true)"
check "普通用户看到已开通的 A 类独立服务" "A1,F1,O1,O2" "$(svc "$TOKEN_GUEST")"
check "后台管理入口不能授权给普通用户" "403" "$(set_guest_grant A2 true)"
GRANT admin S1 0
check "Admin 单独关闭 S1 后不可见"       "A1,A2,A3,A6,F1,F2,O1,O2" "$(svc "$TOKEN_ADMIN")"

# ---------- entry 接口（D018 / A02 / A18） ----------
en() { req GET "/api/services/$1/entry" '' "$2"; }
code=$(en A2 "$TOKEN_ADMIN"); check "D018 Admin 取 A2 入口 → 200" "200" "$code"
URL=$(json_field "$(body)" url); check "D018 A2 入口地址" "/admin" "$URL"
TYPE=$(json_field "$(body)" entryType); check "A2 入口类型" "INTERNAL" "$TYPE"
code=$(en A6 "$TOKEN_ADMIN"); check "A6 管理员取主机监控入口 → 200" "200" "$code"
URL=$(json_field "$(body)" url); check "A6 主机监控是站内路由" "/admin/host-monitor" "$URL"
code=$(en A6 "$TOKEN_GUEST"); check "A6 普通用户取主机监控入口 → 403" "403" "$code"
if grep -q '"name"\|"description"\|"status"\|"category"\|"sortOrder"' "$BODY"; then
  FAIL=$((FAIL + 1)); printf 'FAIL  D018 入口响应泄露服务详情\n        body=%s\n' "$(body)" >>"$OUT"
else
  PASS=$((PASS + 1)); printf 'PASS  D018 入口响应不含服务详情\n' >>"$OUT"
fi
code=$(en A2 "$TOKEN_GUEST"); check "A02 Guest 取 A 类 A2 入口 → 403" "403" "$code"
if grep -q '"name"\|"description"\|/admin' "$BODY"; then
  FAIL=$((FAIL + 1)); printf 'FAIL  A02 403 响应泄露服务详情\n        body=%s\n' "$(body)" >>"$OUT"
else
  PASS=$((PASS + 1)); printf 'PASS  A02 403 响应不泄露服务详情\n' >>"$OUT"
fi
code=$(en A1 "$TOKEN_GUEST"); check "普通用户取已开通的筹备中服务 → 409" "409" "$code"
check "已开通的 F1 筹备中，Guest 取入口 → 409" "409" "$(en F1 "$TOKEN_GUEST")"
code=$(en O1 "$TOKEN_FRIEND"); check "A02 Friend 取 O1（不可见）入口 → 403" "403" "$code"
code=$(en F1 "$TOKEN_FRIEND"); check "Friend 取筹备中的 F1 入口 → 409" "409" "$code"
code=$(en F2 "$TOKEN_FRIEND"); check "A18 Friend 关闭 F2 后取入口 → 403" "403" "$code"
code=$(en Z9 "$TOKEN_ADMIN"); check "D018 不存在的服务 → 404" "404" "$code"
code=$(en A2 ''); check "未登录取 A2 入口 → 401" "401" "$code"

# ---------- 注册后的身份变化不影响服务授权 ----------
sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username = '${RUN}_mix' AND i.type = 'ENGINEER'"
check "撤销 Engineer 预设后保留已发放服务" "F1,F2,S1" "$(svc "$TOKEN_MIX")"
check "未开通写点什么的普通用户取入口 → 403" "403" "$(en A3 "$TOKEN_GUEST")"
GRANT guest A3 1
check "普通用户独立开通写点什么后取入口 → 200" "200" "$(en A3 "$TOKEN_GUEST")"
check "写作表单在授权后通过校验层，空内容 → 400" "400" "$(req POST /api/write/posts '{}' "$TOKEN_GUEST")"
check "写作授权不开放后台 → 403" "403" "$(req GET /api/admin/users '' "$TOKEN_GUEST")"
GRANT guest A3 0
check "关闭写点什么后接口拒绝访问 → 403" "403" "$(req POST /api/write/posts '{"title":"回归验证","content":"回归验证"}' "$TOKEN_GUEST")"

# ---------- 主机监控的服务端授权检查 ----------
check "匿名直访主机指标 → 401" "401" "$(req GET /api/admin/host-monitor)"
check "普通用户未开通时直访主机指标 → 403" "403" "$(req GET /api/admin/host-monitor '' "$TOKEN_GUEST")"
check "管理员可为普通用户开通主机监控" "200" "$(set_guest_grant A6 true)"
check "同一普通用户会话马上能打开主机监控" "200" "$(en A6 "$TOKEN_GUEST")"
monitor_status=$(req GET /api/admin/host-monitor '' "$TOKEN_ADMIN")
case "$monitor_status" in
  200|503) check "获授权用户与管理员通过同一指标接口" "$monitor_status" "$(req GET /api/admin/host-monitor '' "$TOKEN_GUEST")" ;;
  *) check "管理员通过指标接口或采集端不可用" "200/503" "$monitor_status" ;;
esac
check "主机监控授权不开放 Netdata 管理网关" "403" "$(req POST /api/admin/apps/session '' "$TOKEN_GUEST")"
check "管理员可撤销普通用户的主机监控授权" "200" "$(set_guest_grant A6 false)"
check "撤销后同一会话查询主机指标 → 403" "403" "$(req GET /api/admin/host-monitor '' "$TOKEN_GUEST")"

# ---------- 最后登录时间 ----------
LAST_LOGIN() { sql "SELECT last_login_at FROM users WHERE username='${RUN}_guest'"; }
initial_login=$(LAST_LOGIN)
login_recorded=否
[[ -n "$initial_login" && "$initial_login" != NULL ]] && login_recorded=是
check "注册自动登录记录时间" "是" "$login_recorded"
sleep 2
check "访问主站会话接口 → 200" "200" "$(req GET /api/me '' "$TOKEN_GUEST")"
check "访问接口不刷新最后登录" "$initial_login" "$(LAST_LOGIN)"
check "错误密码登录 → 401" "401" "$(req POST /api/auth/login/username "{\"username\":\"${RUN}_guest\",\"password\":\"invalid-secret\"}")"
check "失败的登录不刷新时间" "$initial_login" "$(LAST_LOGIN)"
check "正确密码登录 → 200" "200" "$(req POST /api/auth/login/username "{\"username\":\"${RUN}_guest\",\"password\":\"secret6\"}")"
updated_login=$(LAST_LOGIN)
login_advanced=否
[[ "$updated_login" > "$initial_login" ]] && login_advanced=是
check "成功登录推进最后登录时间" "是" "$login_advanced"
check "后台详情可读取最后登录时间" "200" "$(req GET "/api/admin/users/$(sql "SELECT id FROM users WHERE username='${RUN}_guest'")" '' "$TOKEN_ADMIN")"
check "后台返回的最后登录和数据库一致" "${updated_login/ /T}" "$(json_field "$(body)" lastLoginAt)"

# ---------- 汇总 ----------
{ echo; echo "结果：PASS=$PASS FAIL=$FAIL"; } >>"$OUT"
cat "$OUT"
[ "$FAIL" -eq 0 ]
