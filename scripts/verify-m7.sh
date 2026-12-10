#!/usr/bin/env bash
# M7 HTTP 实测：管理端（用户 / 身份 / 服务授权 / 邀请码 / 第五屏内容 / 管理日志）
# 对照 docs/IMPLEMENTATION.md §4、§7 与 docs/ACCEPTANCE.md A2。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m7.sh
set -u
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a

BASE=${BASE:-http://127.0.0.1:5757}
OUT=/tmp/m7-results.txt
: >"$OUT"
PASS=0
FAIL=0

sql() {
  mysql -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" -p"$DB_PASSWORD" hundun_server -N -B -e "$1" 2>/dev/null
}
req() {
  local method=$1 path=$2 json=${3:-} token=${4:-}
  local args=(-s -o /tmp/m7-body -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat /tmp/m7-body; }
has() { grep -q -- "$1" /tmp/m7-body; }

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

# ---------- 准备：清掉上一轮，造管理员与普通用户 ----------
sql "DELETE FROM users WHERE username LIKE 'm7test%'" >/dev/null
STAMP=$(date +%s)
ADMIN="m7test_admin_$STAMP"
USER="m7test_user_$STAMP"

req POST /api/auth/register "{\"username\":\"$ADMIN\",\"email\":\"$ADMIN@example.com\",\"password\":\"pass1234\"}" >/dev/null
req POST /api/auth/register "{\"username\":\"$USER\",\"email\":\"$USER@example.com\",\"password\":\"pass1234\"}" >/dev/null
ADMIN_ID=$(sql "SELECT id FROM users WHERE username='$ADMIN'")
USER_ID=$(sql "SELECT id FROM users WHERE username='$USER'")
sql "INSERT IGNORE INTO identities (user_id, type) VALUES ($ADMIN_ID, 'ADMIN')" >/dev/null

req POST /api/auth/login/username "{\"username\":\"$ADMIN\",\"password\":\"pass1234\"}" >/dev/null
ADMIN_TOKEN=$(grep -o '"token":"[^"]*"' /tmp/m7-body | head -1 | cut -d'"' -f4)
req POST /api/auth/login/username "{\"username\":\"$USER\",\"password\":\"pass1234\"}" >/dev/null
USER_TOKEN=$(grep -o '"token":"[^"]*"' /tmp/m7-body | head -1 | cut -d'"' -f4)

check_true "准备：管理员与普通用户都拿到 token" "$([ -n "$ADMIN_TOKEN" ] && [ -n "$USER_TOKEN" ]; echo $?)"

# ---------- 鉴权 ----------
check "未登录访问管理接口 -> 401" 401 "$(req GET /api/admin/users)"
check "普通用户访问管理接口 -> 403" 403 "$(req GET /api/admin/users '' "$USER_TOKEN")"
check "管理员访问用户列表 -> 200" 200 "$(req GET /api/admin/users '?page=1&size=5' "$ADMIN_TOKEN")"
check_true "用户列表带分页字段" "$(has '"total"'; echo $?)" ""
check_true "用户列表不含密码哈希" "$(grep -q 'passwordHash' /tmp/m7-body && echo 1 || echo 0)" ""

# ---------- 身份 ----------
check "改身份 FRIEND -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["FRIEND"]}' "$ADMIN_TOKEN")"
GOT=$(sql "SELECT type FROM identities WHERE user_id=$USER_ID")
check_true "库里身份已变成 FRIEND" "$([ "$GOT" = "FRIEND" ]; echo $?)" "实际=$GOT"
check "移除自己的 ADMIN -> 409" 409 "$(req PATCH "/api/admin/users/$ADMIN_ID/identities" '{"identities":["GUEST"]}' "$ADMIN_TOKEN")"
check "空白身份列表 -> 400" 400 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":[]}' "$ADMIN_TOKEN")"
check "未知身份 -> 400" 400 "$(req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["KING"]}' "$ADMIN_TOKEN")"
# 改回 FRIEND 之外再加 ENGINEER，方便后面测服务可见
req PATCH "/api/admin/users/$USER_ID/identities" '{"identities":["FRIEND","ENGINEER"]}' "$ADMIN_TOKEN" >/dev/null

# ---------- 服务授权 ----------
SVC_ID=$(sql "SELECT id FROM services WHERE code='S1'")
check "给用户单独开通 S1 -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/services" "{\"serviceId\":$SVC_ID,\"allow\":true}" "$ADMIN_TOKEN")"
check_true "该用户 /api/services 能看到 S1" \
  "$(req GET /api/services '' "$USER_TOKEN" >/dev/null; grep -q '"S1"' /tmp/m7-body && echo 0 || echo 1)" ""
check "关闭 S1 -> 200" 200 "$(req PATCH "/api/admin/users/$USER_ID/services" "{\"serviceId\":$SVC_ID,\"allow\":false}" "$ADMIN_TOKEN")"
check_true "关闭后 S1 从列表消失" \
  "$(req GET /api/services '' "$USER_TOKEN" >/dev/null; grep -q '"S1"' /tmp/m7-body && echo 1 || echo 0)" ""

# ---------- 邀请码 ----------
check "发邀请码（预设 FRIEND，2 次）-> 200" 200 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["FRIEND"],"maxUses":2}' "$ADMIN_TOKEN")"
INVITE=$(grep -o '"code":"[^"]*"' /tmp/m7-body | head -1 | cut -d'"' -f4)
check_true "邀请码为 8 位" "$([ "${#INVITE}" = "8" ]; echo $?)" "code=$INVITE"
check "预设 ADMIN 的邀请码 -> 400" 400 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["ADMIN"],"maxUses":1}' "$ADMIN_TOKEN")"
check "次数越界 -> 400" 400 \
  "$(req POST /api/admin/invite-codes '{"presetIdentities":["GUEST"],"maxUses":999}' "$ADMIN_TOKEN")"

INV_USER="m7test_invitee_$STAMP"
check "用该码注册 -> 200" 200 \
  "$(req POST /api/auth/register "{\"username\":\"$INV_USER\",\"email\":\"$INV_USER@example.com\",\"password\":\"pass1234\",\"inviteCode\":\"$INVITE\"}")"
INV_ID=$(sql "SELECT id FROM users WHERE username='$INV_USER'")
GOT=$(sql "SELECT type FROM identities WHERE user_id=$INV_ID")
check_true "注册者拿到 FRIEND 身份" "$([ "$GOT" = "FRIEND" ]; echo $?)" "实际=$GOT"
check_true "邀请码已用一次" "$([ "$(sql "SELECT used_count FROM invite_codes WHERE code='$INVITE'")" = "1" ]; echo $?)" ""

# ---------- 第五屏内容 ----------
check "发公告（有标题）-> 200" 200 \
  "$(req POST /api/admin/posts '{"type":"ANNOUNCEMENT","title":"M7 验收公告","content":"测试正文","pinned":1}' "$ADMIN_TOKEN")"
POST_ID=$(grep -o '"id":[0-9]*' /tmp/m7-body | head -1 | cut -d':' -f2)
check "碎碎念带标题 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"THOUGHT","title":"不该有","content":"x"}' "$ADMIN_TOKEN")"
check "公告缺标题 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"ANNOUNCEMENT","content":"x"}' "$ADMIN_TOKEN")"
check "碎碎念置顶 -> 400" 400 \
  "$(req POST /api/admin/posts '{"type":"THOUGHT","content":"x","pinned":1}' "$ADMIN_TOKEN")"
check "发草稿日志 -> 200" 200 \
  "$(req POST /api/admin/posts '{"type":"LOG","title":"草稿日志","content":"草稿正文","status":"draft"}' "$ADMIN_TOKEN")"
DRAFT_ID=$(grep -o '"id":[0-9]*' /tmp/m7-body | head -1 | cut -d':' -f2)

req GET /api/posts '' "$USER_TOKEN" >/dev/null
check_true "普通用户能看到三类 key" \
  "$(grep -q '"ANNOUNCEMENT"' /tmp/m7-body && grep -q '"THOUGHT"' /tmp/m7-body && grep -q '"LOG"' /tmp/m7-body; echo $?)" ""
check_true "公开列表能读到刚发的公告" "$(grep -q 'M7 验收公告' /tmp/m7-body; echo $?)" ""
check_true "草稿不出现在公开列表" "$(grep -q '草稿日志' /tmp/m7-body && echo 1 || echo 0)" ""
check "公开读草稿详情 -> 404" 404 "$(req GET "/api/posts/$DRAFT_ID" '' "$USER_TOKEN")"
check "管理端列表能看到草稿" 200 "$(req GET '/api/admin/posts?status=draft' '' "$ADMIN_TOKEN")"
check_true "管理端草稿列表含该条" "$(grep -q '草稿日志' /tmp/m7-body; echo $?)" ""
check "改公告标题 -> 200" 200 "$(req PATCH "/api/admin/posts/$POST_ID" '{"title":"M7 验收公告（改）"}' "$ADMIN_TOKEN")"
check "改类型 -> 400" 400 "$(req PATCH "/api/admin/posts/$POST_ID" '{"type":"THOUGHT"}' "$ADMIN_TOKEN")"

# ---------- 管理日志 ----------
check "日志列表 -> 200" 200 "$(req GET '/api/admin/logs?page=1&size=50' '' "$ADMIN_TOKEN")"
for action in USER_IDENTITIES SERVICE_GRANT INVITE_CREATE POST_CREATE POST_UPDATE; do
  check_true "日志记录了 $action" "$(grep -q "\"$action\"" /tmp/m7-body; echo $?)" ""
done
check_true "日志带操作人" "$(grep -q "$ADMIN" /tmp/m7-body; echo $?)" ""

# ---------- 清理 ----------
sql "DELETE FROM identities WHERE user_id IN (SELECT id FROM users WHERE username LIKE 'm7test%')" >/dev/null
sql "DELETE FROM service_grants WHERE user_id IN (SELECT id FROM users WHERE username LIKE 'm7test%')" >/dev/null
sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE 'm7test%')" >/dev/null
sql "DELETE FROM users WHERE username LIKE 'm7test%'" >/dev/null
sql "DELETE FROM invite_codes WHERE code='$INVITE'" >/dev/null
[ -n "$POST_ID" ] && sql "DELETE FROM posts WHERE id IN ($POST_ID, $DRAFT_ID)" >/dev/null

echo "----------------------------------------"
tail -n +1 "$OUT"
echo "----------------------------------------"
echo "PASS=$PASS FAIL=$FAIL"
[ "$FAIL" -eq 0 ]
