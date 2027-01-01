#!/usr/bin/env bash
# M7 HTTP 实测：管理端（用户 / 身份 / 服务授权 / 邀请码 / 第五屏内容 / 管理日志）
# 对照 docs/IMPLEMENTATION.md §4、§7 与 docs/ACCEPTANCE.md A2。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m7.sh
set -euo pipefail
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a
: "${DB_USER:?需要设置 DB_USER}" "${DB_PASSWORD?需要设置 DB_PASSWORD}"

BASE=${BASE:-http://127.0.0.1:5757}
umask 077
RUN_ID=$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')
WORK_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hundun-m7.XXXXXXXX")
RUN="m7test${RUN_ID}"
OUT="$WORK_DIR/results.txt"
BODY="$WORK_DIR/body.json"
MYSQL_DEFAULTS="$WORK_DIR/mysql.cnf"
ADMIN="${RUN}_admin"
TEST_USER="${RUN}_user"
INV_USER="${RUN}_invitee"
REJECTED_INV_USER="${RUN}_rejected"
INVITE=''
USERS="'$ADMIN','$TEST_USER','$INV_USER','$REJECTED_INV_USER'"
OWNED_USER_IDS=0
MYSQL_READY=0
PASS=0
FAIL=0

sql() {
  mysql --defaults-extra-file="$MYSQL_DEFAULTS" -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" "${DB_NAME:-hundun_server}" -N -B -e "$1"
}
redis_cli() {
  REDISCLI_AUTH=${REDIS_PASSWORD:-} redis-cli -h "${REDIS_HOST:-127.0.0.1}" -p "${REDIS_PORT:-6379}" -n "${SPRING_DATA_REDIS_DATABASE:-0}" "$@"
}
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
  local status=$? user_id cleanup_failed=0
  local -a user_ids
  set +e
  if [ "$MYSQL_READY" -eq 1 ]; then
    OWNED_USER_IDS=0
    if owned_ids=$(sql "SELECT GROUP_CONCAT(u.id ORDER BY u.id) FROM users u WHERE u.username IN ($USERS)"); then
      while IFS= read -r user_id; do
        if [[ "$user_id" =~ ^[0-9]+$ ]]; then
          OWNED_USER_IDS+=",$user_id"
        fi
      done <<< "${owned_ids//,/}"
    else
      cleanup_failed=1
    fi
  fi
  if [ "$MYSQL_READY" -eq 1 ] && [ "$OWNED_USER_IDS" != 0 ]; then
    IFS=, read -r -a user_ids <<< "$OWNED_USER_IDS"
    for user_id in "${user_ids[@]:1}"; do
      redis_cli del "sessions:$user_id" "token:$user_id" >/dev/null || cleanup_failed=1
    done
    sql "START TRANSACTION;
      DELETE FROM post_images WHERE post_id IN (SELECT id FROM posts WHERE author_id IN ($OWNED_USER_IDS));
      DELETE FROM posts WHERE author_id IN ($OWNED_USER_IDS);
      DELETE FROM admin_logs WHERE actor_id IN ($OWNED_USER_IDS);
      DELETE FROM invite_uses WHERE user_id IN ($OWNED_USER_IDS);
      DELETE FROM invite_codes WHERE created_by IN ($OWNED_USER_IDS);
      DELETE FROM identities WHERE user_id IN ($OWNED_USER_IDS);
      DELETE FROM service_grants WHERE user_id IN ($OWNED_USER_IDS);
      DELETE FROM users WHERE id IN ($OWNED_USER_IDS);
      COMMIT;" >/dev/null || cleanup_failed=1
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
: >"$OUT"

req() {
  local method=$1 path=$2 json=${3:-} token=${4:-}
  if [ "$method" = "POST" ] && [ "$path" = "/api/auth/register" ]; then sleep 13; fi
  if [[ "$path" = /api/auth/login/* ]]; then sleep 7; fi
  local args=(-sS -o "$BODY" -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat "$BODY"; }
has() { grep -q -- "$1" "$BODY"; }
has_status() { if has "$1"; then echo 0; else echo 1; fi; }

check() {
  local desc=$1 want=$2 got=$3
  if [ "$want" = "$got" ]; then
    PASS=$((PASS + 1)); printf 'PASS  %s（%s）\n' "$desc" "$got" >>"$OUT"
  else
    FAIL=$((FAIL + 1)); printf 'FAIL  %s\n        期望=%s 实际=%s；body=%s\n' "$desc" "$want" "$got" "$(body)" >>"$OUT"
  fi
}
check_true() {
  local desc=$1 condition=$2 detail=${3:-}
  if [ "$condition" = "0" ]; then
    PASS=$((PASS + 1)); printf 'PASS  %s %s\n' "$desc" "$detail" >>"$OUT"
  else
    FAIL=$((FAIL + 1)); printf 'FAIL  %s %s；body=%s\n' "$desc" "$detail" "$(body)" >>"$OUT"
  fi
}

# ---------- 准备：造本轮管理员与普通用户 ----------
printf '本轮测试前缀 %s；注册请求间隔 13 秒，普通登录间隔 7 秒\n' "$RUN" >>"$OUT"

register_user() {
  local username=$1 invite=${2:-} invite_json=''
  REGISTER_ID=''
  if [ -n "$invite" ]; then invite_json=",\"inviteCode\":\"$invite\""; fi
  if ! REGISTER_STATUS=$(req POST /api/auth/register "{\"username\":\"$username\",\"email\":\"$username@example.com\",\"password\":\"pass1234\"$invite_json}"); then
    printf '注册请求未完成，请检查是否留下账号 %s\n' "$username" >&2
    return 1
  fi
  if [ "$REGISTER_STATUS" = 200 ]; then
    if ! REGISTER_ID=$(sql "SELECT id FROM users WHERE username='$username' AND email='$username@example.com'") || ! [[ "$REGISTER_ID" =~ ^[0-9]+$ ]]; then
      printf '无法确认已注册账号的 ID，请检查账号 %s\n' "$username" >&2
      return 1
    fi
    OWNED_USER_IDS+=",$REGISTER_ID"
  fi
}

register_user "$ADMIN"
ADMIN_ID=$REGISTER_ID
if [ "$REGISTER_STATUS" != 200 ]; then printf '管理员注册失败，HTTP=%s\n' "$REGISTER_STATUS" >&2; exit 1; fi
register_user "$TEST_USER"
USER_ID=$REGISTER_ID
if [ "$REGISTER_STATUS" != 200 ]; then printf '普通用户注册失败，HTTP=%s\n' "$REGISTER_STATUS" >&2; exit 1; fi
sql "INSERT IGNORE INTO identities (user_id, type) VALUES ($ADMIN_ID, 'ADMIN')" >/dev/null

req POST /api/auth/login/username "{\"username\":\"$ADMIN\",\"password\":\"pass1234\"}" >/dev/null
ADMIN_TOKEN=$(grep -o '"token":"[^"]*"' "$BODY" | head -1 | cut -d'"' -f4 || true)
req POST /api/auth/login/username "{\"username\":\"$TEST_USER\",\"password\":\"pass1234\"}" >/dev/null
USER_TOKEN=$(grep -o '"token":"[^"]*"' "$BODY" | head -1 | cut -d'"' -f4 || true)

if [ -z "$ADMIN_TOKEN" ] || [ -z "$USER_TOKEN" ]; then printf '登录失败，未取得测试 token\n' >&2; exit 1; fi
check_true "准备：管理员与普通用户都拿到 token" 0

# ---------- 鉴权 ----------
check "未登录访问管理接口 -> 401" 401 "$(req GET /api/admin/users)"
check "普通用户访问管理接口 -> 403" 403 "$(req GET /api/admin/users '' "$USER_TOKEN")"
check "管理员访问用户列表 -> 200" 200 "$(req GET '/api/admin/users?page=1&size=5' '' "$ADMIN_TOKEN")"
check_true "用户列表带分页字段" "$(has_status '"total"')" ""
check_true "用户列表不含密码哈希" "$(grep -q 'passwordHash' "$BODY" && echo 1 || echo 0)" ""

# ---------- 身份 ----------
check "改身份 FRIEND -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["FRIEND"]}' "$ADMIN_TOKEN")"
GOT=$(sql "SELECT type FROM identities WHERE user_id=$USER_ID")
check_true "库里身份已变成 FRIEND" "$([ "$GOT" = "FRIEND" ] && echo 0 || echo 1)" "实际=$GOT"
check "移除自己的 ADMIN -> 409" 409 "$(req PATCH "/api/admin/users/$ADMIN_ID/identities" '{"identities":["GUEST"]}' "$ADMIN_TOKEN")"
check "空白身份列表 -> 400" 400 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":[]}' "$ADMIN_TOKEN")"
check "未知身份 -> 400" 400 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["KING"]}' "$ADMIN_TOKEN")"
# 改回 FRIEND 之外再加 ENGINEER，方便后面测服务可见
req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["FRIEND","ENGINEER"]}' "$ADMIN_TOKEN" >/dev/null

# ---------- 服务授权 ----------
SVC_ID=$(sql "SELECT id FROM services WHERE code='S1'")
check "给用户单独开通 S1 -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/services" "{\"serviceId\":$SVC_ID,\"allow\":true}" "$ADMIN_TOKEN")"
check_true "该用户 /api/services 能看到 S1" \
  "$(req GET /api/services '' "$USER_TOKEN" >/dev/null; grep -q '"S1"' "$BODY" && echo 0 || echo 1)" ""
check "关闭 S1 -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/services" "{\"serviceId\":$SVC_ID,\"allow\":false}" "$ADMIN_TOKEN")"
check_true "关闭后 S1 从列表消失" \
  "$(req GET /api/services '' "$USER_TOKEN" >/dev/null; grep -q '"S1"' "$BODY" && echo 1 || echo 0)" ""

# ---------- 邀请码 ----------
check "发邀请码（预设 FRIEND，2 次）-> 200" 200 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["FRIEND"],"maxUses":2}' "$ADMIN_TOKEN")"
INVITE=$(grep -o '"code":"[^"]*"' "$BODY" | head -1 | cut -d'"' -f4 || true)
check_true "邀请码为 8 位" "$([ "${#INVITE}" = "8" ] && echo 0 || echo 1)" "code=$INVITE"
if ! [[ "$INVITE" =~ ^[[:alnum:]]{8}$ ]]; then printf '邀请码格式无效，终止\n' >&2; cat "$OUT"; exit 1; fi
check "预设 ADMIN 的邀请码 -> 400" 400 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["ADMIN"],"maxUses":1}' "$ADMIN_TOKEN")"
check "次数越界 -> 400" 400 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["GUEST"],"maxUses":999}' "$ADMIN_TOKEN")"

register_user "$INV_USER" "$INVITE"
check "用该码注册 -> 200" 200 "$REGISTER_STATUS"
INV_ID=${REGISTER_ID:-0}
GOT=$(sql "SELECT type FROM identities WHERE user_id=$INV_ID")
check_true "注册者拿到 FRIEND 身份" "$([ "$GOT" = "FRIEND" ] && echo 0 || echo 1)" "实际=$GOT"
check_true "邀请码已用一次" "$([ "$(sql "SELECT used_count FROM invite_codes WHERE code='$INVITE'")" = "1" ] && echo 0 || echo 1)" ""

INVITE_ID=$(sql "SELECT id FROM invite_codes WHERE code='$INVITE'")
if ! [[ "$INVITE_ID" =~ ^[0-9]+$ ]]; then printf '无法确认邀请码 ID\n' >&2; exit 1; fi
INVITE_PATH="/api/admin/invite-codes/$INVITE_ID"
check "未登录删除邀请码 -> 401" 401 "$(req DELETE "$INVITE_PATH")"
check "普通用户删除邀请码 -> 403" 403 "$(req DELETE "$INVITE_PATH" '' "$USER_TOKEN")"
check "管理员删除已用邀请码 -> 200" 200 "$(req DELETE "$INVITE_PATH" '' "$ADMIN_TOKEN")"
check "重复删除邀请码 -> 404" 404 "$(req DELETE "$INVITE_PATH" '' "$ADMIN_TOKEN")"
check "删除后邀请码列表 -> 200" 200 "$(req GET /api/admin/invite-codes '' "$ADMIN_TOKEN")"
check_true "已删除邀请码不再出现在列表" "$(if has "\"code\":\"$INVITE\""; then echo 1; else echo 0; fi)"
check_true "邀请码使用记录仍保留" \
  "$([ "$(sql "SELECT COUNT(*) FROM invite_uses WHERE invite_id=$INVITE_ID AND user_id=$INV_ID")" = "1" ] && echo 0 || echo 1)"
check_true "原注册账号及身份仍保留" \
  "$([ "$(sql "SELECT COUNT(*) FROM users u JOIN identities i ON i.user_id=u.id WHERE u.id=$INV_ID AND i.type='FRIEND'")" = "1" ] && echo 0 || echo 1)"
register_user "$REJECTED_INV_USER" "$INVITE"
check "已删除邀请码不能再注册 -> 409" 409 "$REGISTER_STATUS"
check_true "拒绝理由为邀请码无效" "$(has_status '邀请码无效')"

# ---------- 第五屏内容 ----------
check "发公告（有标题）-> 200" 200 \
  "$(req POST /api/admin/posts '{"type":"ANNOUNCEMENT","title":"M7 验收公告","content":"测试正文","pinned":1}' "$ADMIN_TOKEN")"
POST_ID=$(grep -o '"id":[0-9]*' "$BODY" | head -1 | cut -d':' -f2 || true)
check "碎碎念带标题 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"THOUGHT","title":"不该有","content":"x"}' "$ADMIN_TOKEN")"
check "公告缺标题 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"ANNOUNCEMENT","content":"x"}' "$ADMIN_TOKEN")"
check "碎碎念置顶 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"THOUGHT","content":"x","pinned":1}' "$ADMIN_TOKEN")"
check "发草稿日志 -> 200" 200 \
  "$(req POST /api/admin/posts '{"type":"LOG","title":"草稿日志","content":"草稿正文","status":"draft"}' "$ADMIN_TOKEN")"
DRAFT_ID=$(grep -o '"id":[0-9]*' "$BODY" | head -1 | cut -d':' -f2 || true)

req GET /api/posts '' "$USER_TOKEN" >/dev/null
check_true "普通用户能看到三类 key" \
  "$(if has '"ANNOUNCEMENT"' && has '"THOUGHT"' && has '"LOG"'; then echo 0; else echo 1; fi)" ""
check_true "公开列表能读到刚发的公告" "$(has_status 'M7 验收公告')" ""
check_true "草稿不出现在公开列表" "$(grep -q '草稿日志' "$BODY" && echo 1 || echo 0)" ""
check "公开读草稿详情 -> 404" 404 "$(req GET "/api/posts/$DRAFT_ID" '' "$USER_TOKEN")"
check "管理端列表能看到草稿" 200 "$(req GET '/api/admin/posts?status=draft' '' "$ADMIN_TOKEN")"
check_true "管理端草稿列表含该条" "$(has_status '草稿日志')" ""
check "改公告标题 -> 200" 200 "$(req PATCH "/api/admin/posts/$POST_ID" '{"title":"M7 验收公告（改）"}' "$ADMIN_TOKEN")"
check "改类型 -> 400" 400 "$(req PATCH "/api/admin/posts/$POST_ID" '{"type":"THOUGHT"}' "$ADMIN_TOKEN")"

# ---------- 管理日志 ----------
check "日志列表 -> 200" 200 "$(req GET '/api/admin/logs?page=1&size=50' '' "$ADMIN_TOKEN")"
for action in USER_IDENTITIES SERVICE_GRANT INVITE_CREATE INVITE_DELETE POST_CREATE POST_UPDATE; do
  check_true "日志记录了 $action" "$(has_status "\"$action\"")" ""
done
check_true "日志带操作人" "$(has_status "$ADMIN")" ""

echo "----------------------------------------"
tail -n +1 "$OUT"
echo "----------------------------------------"
echo "PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
