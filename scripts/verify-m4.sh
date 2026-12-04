#!/usr/bin/env bash
# M4 HTTP 实测：服务目录可见性（身份默认并集 / 个人开通 / 个人关闭 / A 类仅 ADMIN）
# 对照 docs/IMPLEMENTATION.md §6 与 docs/ACCEPTANCE.md A01、A10、A11。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m4.sh   （BASE 缺省为 5757）
set -u
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a

BASE=${BASE:-http://127.0.0.1:5757}
RUN=m4test
CODE_PREFIX=M4TEST
OUT=/tmp/m4-results.txt
: > "$OUT"
PASS=0
FAIL=0

sql() {
  mysql -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" -p"$DB_PASSWORD" hundun_server -N -B -e "$1" 2>/dev/null
}
redis_cli() {
  if [ -n "${REDIS_PASSWORD:-}" ]; then redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" -a "$REDIS_PASSWORD" --no-auth-warning "$@";
  else redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" "$@"; fi
}
req() {
  local method=$1 path=$2 json=${3:-} token=${4:-}
  local args=(-s -o /tmp/m4-body -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat /tmp/m4-body; }
codes() { grep -o '"code":"[A-Za-z0-9]*"' /tmp/m4-body | sed 's/.*:"//; s/"$//' | sort | paste -sd, -; }

check() {
  local desc=$1 want=$2 got=$3
  if [ "$want" = "$got" ]; then
    PASS=$((PASS + 1)); printf 'PASS  %s\n        可见=%s\n' "$desc" "$got" >>"$OUT"
  else
    FAIL=$((FAIL + 1)); printf 'FAIL  %s\n        期望=%s 实际=%s；body=%s\n' "$desc" "$want" "$got" "$(body)" >>"$OUT"
  fi
}
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }

# ---------- 清理 ----------
sql "DELETE g FROM service_grants g JOIN users u ON u.id = g.user_id WHERE u.username LIKE '${RUN}%'"
sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username LIKE '${RUN}%'"
sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
sql "DELETE FROM users WHERE username LIKE '${RUN}%'"
sql "DELETE FROM invite_codes WHERE code LIKE '${CODE_PREFIX}%'"
redis_cli --scan --pattern 'rl:login:*' | tr '\n' ' ' | { read -r keys; [ -n "$keys" ] && redis_cli del $keys; } >/dev/null 2>&1 || true
echo "=== M4 HTTP 实测 @ $BASE ===" >>"$OUT"

# ---------- 造数：邀请码 + 注册 ----------
OWNER=$(sql "SELECT COALESCE(MIN(id), 0) FROM users")
plant() { sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_$1', '$2', 9, 0, NULL, ${OWNER:-0})"; }
plant GUEST 'GUEST'; plant FRIEND 'FRIEND'; plant ENGINEER 'ENGINEER'; plant ADMIN 'ADMIN'; plant MIX 'FRIEND,ENGINEER'

register() { # register <name> <invite-suffix> -> 打印 token
  local name=$1 suffix=$2
  req POST /api/auth/register "{\"username\":\"${RUN}_${name}\",\"email\":\"${RUN}_${name}@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_${suffix}\"}" >/dev/null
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

svc() { req GET /api/services '' "$1" >/dev/null; codes; }
SID() { sql "SELECT id FROM services WHERE code = '$1'"; }
GRANT() { sql "INSERT INTO service_grants (user_id, service_id, allow) VALUES ((SELECT id FROM users WHERE username='${RUN}_$1'), $(SID "$2"), $3)"; }

# ---------- 基线：各身份默认可见集 ----------
check "A07 Guest 只看到 O 类"            "O1,O2"          "$(svc "$TOKEN_GUEST")"
check "A08 Friend 看到 F 类"             "F1,F2"          "$(svc "$TOKEN_FRIEND")"
check "Engineer 看到 S 类"               "S1"             "$(svc "$TOKEN_ENGINEER")"
check "A01 Friend+Engineer 取并集"       "F1,F2,S1"       "$(svc "$TOKEN_MIX")"
check "Admin 看到 A/S/O/F 全部"          "A1,A2,F1,F2,O1,O2,S1" "$(svc "$TOKEN_ADMIN")"

# ---------- 跳转字段与排序（在改动授权前验） ----------
svc "$TOKEN_ADMIN" >/dev/null
ORDER=$(grep -o '"sortOrder":[0-9]*' /tmp/m4-body | sed 's/.*://' | paste -sd, -)
check "服务列表按 sortOrder 升序"        "10,20,30,40,50,60,70" "$ORDER"
A2URL=$(printf '%s' "$(body)" | grep -o '"code":"A2"[^}]*' | sed -n 's/.*"url":"\([^"]*\)".*/\1/p')
check "A2 管理入口是站内路由 /admin"     "/admin"         "$A2URL"
s=$(req GET /api/services); check "未登录请求服务列表 → 401" "401" "$s"

# ---------- 个人覆盖 ----------
GRANT guest F1 1
check "A10 Guest 单独开通 F1 后可见 F1"  "F1,O1,O2"       "$(svc "$TOKEN_GUEST")"
GRANT friend F2 0
check "A11 Friend 单独关闭 F2 后不可见"  "F1"             "$(svc "$TOKEN_FRIEND")"
GRANT guest A1 1
check "非 Admin 个人开通 A 类也不可见"   "F1,O1,O2"       "$(svc "$TOKEN_GUEST")"
GRANT admin S1 0
check "Admin 单独关闭 S1 后不可见"       "A1,A2,F1,F2,O1,O2" "$(svc "$TOKEN_ADMIN")"

# ---------- entry 接口（D018 / A02 / A18） ----------
en() { req GET "/api/services/$1/entry" '' "$2"; }
code=$(en A2 "$TOKEN_ADMIN"); check "D018 Admin 取 A2 入口 → 200" "200" "$code"
URL=$(json_field "$(body)" url); check "D018 入口响应只含 code + url" "/admin" "$URL"
if grep -q '"name"\|"description"\|"status"\|"category"\|"sortOrder"' /tmp/m4-body; then
  FAIL=$((FAIL + 1)); printf 'FAIL  D018 入口响应泄露服务详情\n        body=%s\n' "$(body)" >>"$OUT"
else
  PASS=$((PASS + 1)); printf 'PASS  D018 入口响应不含服务详情\n' >>"$OUT"
fi
code=$(en A2 "$TOKEN_GUEST"); check "A02 Guest 取 A 类 A2 入口 → 403" "403" "$code"
if grep -q '"name"\|"description"\|/admin' /tmp/m4-body; then
  FAIL=$((FAIL + 1)); printf 'FAIL  A02 403 响应泄露服务详情\n        body=%s\n' "$(body)" >>"$OUT"
else
  PASS=$((PASS + 1)); printf 'PASS  A02 403 响应不泄露服务详情\n' >>"$OUT"
fi
code=$(en A1 "$TOKEN_GUEST"); check "非 Admin 取 A1（A 类）入口 → 403" "403" "$code"
check "Guest 取 F1（A10 已单独开通）入口 → 200" "200" "$(en F1 "$TOKEN_GUEST")"
code=$(en O1 "$TOKEN_FRIEND"); check "A02 Friend 取 O1（不可见）入口 → 403" "403" "$code"
code=$(en F1 "$TOKEN_FRIEND"); check "Friend 取 F1 入口 → 200" "200" "$code"
code=$(en F2 "$TOKEN_FRIEND"); check "A18 Friend 关闭 F2 后取入口 → 403" "403" "$code"
code=$(en Z9 "$TOKEN_ADMIN"); check "D018 不存在的服务 → 404" "404" "$code"
code=$(en A2 ''); check "未登录取 A2 入口 → 401" "401" "$code"

# ---------- 撤销身份即时生效（A03 相邻能力） ----------
sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username = '${RUN}_mix' AND i.type = 'ENGINEER'"
check "撤销 Engineer 身份后原会话可见集立即缩小" "F1,F2" "$(svc "$TOKEN_MIX")"

# ---------- 汇总 ----------
{ echo; echo "结果：PASS=$PASS FAIL=$FAIL"; } >>"$OUT"
cat "$OUT"
