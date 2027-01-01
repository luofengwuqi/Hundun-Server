#!/usr/bin/env bash
# M3 HTTP 实测：注册（含邀请码）/ 三种登录 / 会话 / 验证码 / 限流
# 对照 docs/IMPLEMENTATION.md §4/§5/§7 与 docs/ACCEPTANCE.md A07-A09、A12-A16。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m3.sh   （BASE 缺省为 5757）
set -euo pipefail
cd "$(dirname "$0")/.."   # 仓库根，便于读 .env.local
set -a && . ./.env.local && set +a

BASE=${BASE:-http://127.0.0.1:5757}
SESSION_IDLE_MINUTES=${SESSION_IDLE_MINUTES:-10080}
if [[ ! $SESSION_IDLE_MINUTES =~ ^[0-9]+$ ]] || (( 10#$SESSION_IDLE_MINUTES < 1 )); then
  printf 'SESSION_IDLE_MINUTES 必须是正整数。\n' >&2
  exit 1
fi
EXPECTED_SESSION_TTL=$((10#$SESSION_IDLE_MINUTES * 60))
WORK_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hundun-m3.XXXXXXXX")
RUN="m3test${WORK_DIR##*.}"
RUN=${RUN,,}
CODE_PREFIX="M3TEST${WORK_DIR##*.}"
OUT="$WORK_DIR/results.txt"
BODY="$WORK_DIR/body.json"
MYSQL_DEFAULTS="$WORK_DIR/mysql.cnf"
umask 077
: > "$OUT"
PASS=0
FAIL=0

redis_cmd() {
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

sql() {
  mysql --defaults-extra-file="$MYSQL_DEFAULTS" -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" "${DB_NAME:-hundun_server}" -N -B -e "$1"
}

cleanup() {
  local status=$?
  local user_id
  set +e
  if [ -f "$MYSQL_DEFAULTS" ]; then
    while IFS= read -r user_id; do
      if [ -n "$user_id" ]; then redis_cmd del "sessions:$user_id" "token:$user_id" >/dev/null; fi
    done < <(sql "SELECT id FROM users WHERE username LIKE '${RUN}%'")
    sql "DELETE sg FROM service_grants sg JOIN users u ON u.id = sg.user_id WHERE u.username LIKE '${RUN}%'"
    sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username LIKE '${RUN}%'"
    sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
    sql "DELETE FROM users WHERE username LIKE '${RUN}%'"
    sql "DELETE FROM invite_codes WHERE code LIKE '${CODE_PREFIX}%'"
    redis_cmd del "email:code:${RUN}_guest@example.com" >/dev/null
  fi
  rm -rf -- "$WORK_DIR"
  return "$status"
}

trap cleanup EXIT
trap 'exit 129' HUP
trap 'exit 130' INT
trap 'exit 143' TERM
printf '[client]\npassword=%s\n' "$(mysql_option_value "$DB_PASSWORD")" > "$MYSQL_DEFAULTS"

req() { # req <method> <path> [json] [token]
  local method=$1 path=$2 json=${3:-} token=${4:-}
  if [ "$method" = "POST" ] && [ "$path" = "/api/auth/register" ]; then sleep 13; fi
  if [[ "$path" = /api/auth/login/* ]] && [ "${LOGIN_BURST:-0}" = "0" ]; then sleep 7; fi
  local args=(-sS -o "$BODY" -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat "$BODY"; }

check() { # check <描述> <期望状态> <实际状态> <响应体> [须含文本]
  local desc=$1 want=$2 got=$3 text=$4 needle=${5:-}
  if [ "$want" != "$got" ]; then
    FAIL=$((FAIL + 1)); printf 'FAIL  %s\n      期望 HTTP %s 实际 %s；body=%s\n' "$desc" "$want" "$got" "$text" >>"$OUT"; return
  fi
  if [ -n "$needle" ] && ! printf '%s' "$text" | grep -qF "$needle"; then
    FAIL=$((FAIL + 1)); printf 'FAIL  %s\n      响应缺少「%s」；body=%s\n' "$desc" "$needle" "$text" >>"$OUT"; return
  fi
  PASS=$((PASS + 1)); printf 'PASS  %s\n' "$desc" >>"$OUT"
}

check_session_ttl() {
  local description=$1 key=$2 ttl
  ttl=$(redis_cmd ttl "$key")
  if [[ $ttl =~ ^[0-9]+$ ]] && (( ttl >= EXPECTED_SESSION_TTL - 10 && ttl <= EXPECTED_SESSION_TTL )); then
    PASS=$((PASS + 1))
    printf 'PASS  %s（实测 %ss）\n' "$description" "$ttl" >>"$OUT"
  else
    FAIL=$((FAIL + 1))
    printf 'FAIL  %s（期望约 %ss，实测 %ss）\n' "$description" "$EXPECTED_SESSION_TTL" "$ttl" >>"$OUT"
  fi
}

note() { printf -- '- %s\n' "$1" >>"$OUT"; }
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }

note "本轮测试前缀 ${RUN}；结束后清理本轮数据"
note "注册请求间隔 13 秒，普通登录请求间隔 7 秒；请使用独立测试服务"

echo "=== M3 HTTP 实测 @ $BASE ===" >>"$OUT"

# ---------- 1. 公开路径与鉴权 ----------
s=$(req GET /api/health); check "GET /api/health 公开可用" 200 "$s" "$(body)" '"data":"ok"'

s=$(req GET /api/me); check "GET /api/me 无 token → 401" 401 "$s" "$(body)" '未登录'
s=$(req GET /api/me '' 'not-a-jwt'); check "GET /api/me 伪造 token → 401" 401 "$s" "$(body)" '未登录'
s=$(req GET /api/services); check "GET /api/services 无 token → 401" 401 "$s" "$(body)" '未登录'
s=$(req POST /api/auth/login/username '{}'); check "POST /api/auth/login/username 空参 → 400（仍公开可达）" 400 "$s" "$(body)" '不能为空'

# ---------- 2. 注册 ----------
U1="${RUN}_guest"
s=$(req POST /api/auth/register "{\"username\":\"$U1\",\"email\":\"$U1@example.com\",\"password\":\"secret6\"}")
check "A07 无邀请码注册成功" 200 "$s" "$(body)" 'GUEST'
TOKEN1=$(json_field "$(body)" token)
check "A07 注册返回 token" 200 "$s" "$(body)" '"token"'

s=$(req GET /api/me '' "$TOKEN1"); check "/api/me 返回 id/username/email/identities" 200 "$s" "$(body)" '"identities":["GUEST"]'

s=$(req POST /api/auth/register "{\"username\":\"$U1\",\"email\":\"${RUN}_other@example.com\",\"password\":\"secret6\"}")
check "重复用户名 → 409" 409 "$s" "$(body)" '用户名、邮箱或手机号已被占用'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_other\",\"email\":\"$U1@example.com\",\"password\":\"secret6\"}")
check "重复邮箱 → 409" 409 "$s" "$(body)" '用户名、邮箱或手机号已被占用'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_short\",\"email\":\"${RUN}_short@example.com\",\"password\":\"abc\"}")
check "密码少于 6 位 → 400" 400 "$s" "$(body)" '密码'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_badmail\",\"email\":\"not-an-email\",\"password\":\"secret6\"}")
check "邮箱格式非法 → 400" 400 "$s" "$(body)" '邮箱'

# ---------- 3. 邀请码 ----------
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_badcode\",\"email\":\"${RUN}_badcode@example.com\",\"password\":\"secret6\",\"inviteCode\":\"NOPE\"}")
check "A09 不存在的邀请码 → 409" 409 "$s" "$(body)" '邀请码无效'

ADMIN_ID=$(sql "SELECT id FROM users WHERE username = '$U1'")
sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_FRIEND', 'FRIEND', 1, 0, NULL, ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_friend\",\"email\":\"${RUN}_friend@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_FRIEND\"}")
check "A08 有效 FRIEND 邀请码注册" 200 "$s" "$(body)" '"identities":["FRIEND"]'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_friend2\",\"email\":\"${RUN}_friend2@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_FRIEND\"}")
check "A09 用尽的邀请码 → 409" 409 "$s" "$(body)" '邀请码已用尽'
USED=$(sql "SELECT used_count FROM invite_codes WHERE code = '${CODE_PREFIX}_FRIEND'")
check "邀请码 used_count 记为 1（实库）" 200 "200" "used_count=$USED" 'used_count=1'

sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_EXPIRED', 'GUEST', 5, 0, '2020-01-01 00:00:00', ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_expired\",\"email\":\"${RUN}_expired@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_EXPIRED\"}")
check "A09 过期的邀请码 → 409" 409 "$s" "$(body)" '邀请码已过期'

sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_MIX', 'FRIEND,ENGINEER', 5, 0, NULL, ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_mix\",\"email\":\"${RUN}_mix@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_MIX\"}")
check "A01 预设多身份按并集写入" 200 "$s" "$(body)" '"identities":["FRIEND","ENGINEER"]'

# ---------- 4. 登录 ----------
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"wrongpw\"}")
check "A12 密码错误 → 401" 401 "$s" "$(body)" '账号或密码不对'
s=$(req POST /api/auth/login/username "{\"username\":\"${RUN}_nobody\",\"password\":\"secret6\"}")
check "A12 用户不存在与密码错同文案 → 401" 401 "$s" "$(body)" '账号或密码不对'
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
check "A12 用户名 + 密码登录成功" 200 "$s" "$(body)" '"token"'
TOKEN1=$(json_field "$(body)" token)
s=$(req POST /api/auth/login/email "{\"email\":\"$U1@example.com\",\"password\":\"secret6\"}")
check "A13 邮箱 + 密码登录成功" 200 "$s" "$(body)" '"token"'
TOKEN2=$(json_field "$(body)" token)
s=$(req POST /api/auth/login/email "{\"email\":\"$U1@example.com\",\"password\":\"wrongpw\"}")
check "A13 邮箱登录密码错误 → 401" 401 "$s" "$(body)" '账号或密码不对'

# ---------- 5. 邮箱验证码 ----------
s=$(req POST /api/auth/email-code/send "{\"email\":\"$U1@example.com\"}")
check "A16 SMTP 未配置时发码 → 503 暂未开启" 503 "$s" "$(body)" '暂未开启'

# SMTP 未开无法真实发信；用 redis 直接种码，验证校验/消费/过期三条不变量
redis_cmd set "email:code:$U1@example.com" 654321 EX 300 >/dev/null
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"111111\"}")
check "A15 验证码错误 → 401 统一文案" 401 "$s" "$(body)" '邮箱或验证码无效'
LEFT=$(redis_cmd ttl "email:code:$U1@example.com")
note "错误验证码未被消费（TTL=${LEFT}s）"
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"654321\"}")
check "A14 有效验证码登录成功" 200 "$s" "$(body)" '"token"'
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"654321\"}")
check "A15 验证码一次性：再次使用 → 401 统一文案" 401 "$s" "$(body)" '邮箱或验证码无效'
s=$(req POST /api/auth/login/email-code "{\"email\":\"${RUN}_nobody@example.com\",\"code\":\"654321\"}")
check "A15 未注册邮箱验证码登录 → 401 统一文案" 401 "$s" "$(body)" '邮箱或验证码无效'

# ---------- 6. 会话 ----------
USER_ID=$(sql "SELECT id FROM users WHERE username = '$U1'")
SESSION_KEY="sessions:$USER_ID"
LEGACY_KEY="token:$USER_ID"
TOKEN1_HASH=$(printf '%s' "$TOKEN1" | sha256sum | cut -d ' ' -f1)
redis_cmd set "$LEGACY_KEY" "$TOKEN1" EX "$EXPECTED_SESSION_TTL" >/dev/null
redis_cmd hdel "$SESSION_KEY" "$TOKEN1_HASH" >/dev/null

s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
TOKEN=$(json_field "$(body)" token)
s=$(req GET /api/me '' "$TOKEN1"); check "部署前已有会话在新设备登录后仍可用" 200 "$s" "$(body)" "$U1"
s=$(req GET /api/me '' "$TOKEN"); check "另一设备的新会话也可用" 200 "$s" "$(body)" "$U1"
s=$(req POST /api/auth/logout '' "$TOKEN"); check "登出成功" 200 "$s" "$(body)" '"code":0'
s=$(req GET /api/me '' "$TOKEN"); check "登出后原 token 立即失效 → 401" 401 "$s" "$(body)" '未登录'
s=$(req GET /api/me '' "$TOKEN1"); check "只退出当前设备，不影响另一设备" 200 "$s" "$(body)" "$U1"

s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
TOKEN=$(json_field "$(body)" token)
sql "UPDATE users SET status = 0 WHERE username = '$U1'"
s=$(req GET /api/me '' "$TOKEN"); check "A03 禁用账号后原会话 → 403" 403 "$s" "$(body)" '已被禁用'
sql "UPDATE users SET status = 1 WHERE username = '$U1'"
s=$(req GET /api/me '' "$TOKEN"); check "禁用即吊销会话：恢复启用后旧 token 仍 → 401" 401 "$s" "$(body)" '未登录'
s=$(req GET /api/me '' "$TOKEN1"); check "恢复启用后另一设备的旧 token 也不复活" 401 "$s" "$(body)" '未登录'
check "Redis 新旧会话键均已删除（实库）" 200 "200" "keys=$(redis_cmd exists "$SESSION_KEY" "$LEGACY_KEY")" 'keys=0'

# 签发与续期应用同一空闲配置
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
check "重新登录签发新会话" 200 "$s" "$(body)" '"token"'
TOKEN=$(json_field "$(body)" token)
check_session_ttl "登录时设置会话空闲期限" "$SESSION_KEY"
redis_cmd expire "$SESSION_KEY" 30 >/dev/null
s=$(req GET /api/me '' "$TOKEN")
check "到期前仍可访问个人资料" 200 "$s" "$(body)" "$U1"
check_session_ttl "受保护请求续期至配置的空闲期限" "$SESSION_KEY"
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
OTHER_TOKEN=$(json_field "$(body)" token)
s=$(req GET /api/me '' "$TOKEN"); check "两个新版会话均可使用：设备一" 200 "$s" "$(body)" "$U1"
s=$(req GET /api/me '' "$OTHER_TOKEN"); check "两个新版会话均可使用：设备二" 200 "$s" "$(body)" "$U1"
TOKEN_HASH=$(printf '%s' "$TOKEN" | sha256sum | cut -d ' ' -f1)
redis_cmd hset "$SESSION_KEY" "$TOKEN_HASH" "1:$TOKEN" >/dev/null
s=$(req GET /api/me '' "$OTHER_TOKEN"); check "设备二请求不会续期设备一" 200 "$s" "$(body)" "$U1"
s=$(req GET /api/me '' "$TOKEN"); check "设备一空闲到期 → 401" 401 "$s" "$(body)" '未登录'

# ---------- 7. 限流 ----------
note "等待 60 秒，让之前登录的 IP 与账号限流窗口自然到期"
sleep 60
LAST=""
for attempt in {1..11}; do
  LAST=$(LOGIN_BURST=1 req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"wrongpw\"}")
  if [ "$attempt" -le 10 ]; then
    check "A12 登录限流：第 ${attempt} 次仍返回 401" 401 "$LAST" "$(body)" '账号或密码不对'
  fi
done
check "A12 登录限流：第 11 次 → 429" 429 "$LAST" "$(body)" '频繁'

# ---------- 汇总 ----------
{
  echo
  echo "结果：PASS=$PASS FAIL=$FAIL"
} >>"$OUT"
cat "$OUT"
[ "$FAIL" = "0" ]
