#!/usr/bin/env bash
# M3 HTTP 实测：注册（含邀请码）/ 三种登录 / 会话 / 验证码 / 限流
# 对照 docs/IMPLEMENTATION.md §4/§5/§7 与 docs/ACCEPTANCE.md A07-A09、A12-A16。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m3.sh   （BASE 缺省为 5757）
set -u
cd "$(dirname "$0")/.."   # 仓库根，便于读 .env.local
set -a && . ./.env.local && set +a

BASE=${BASE:-http://127.0.0.1:5757}
RUN=m3test
CODE_PREFIX=M3TEST
OUT=/tmp/m3-results.txt
: > "$OUT"
PASS=0
FAIL=0

redis_cmd() {
  if [ -n "${REDIS_PASSWORD:-}" ]; then redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" -a "$REDIS_PASSWORD" --no-auth-warning "$@";
  else redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" "$@"; fi
}

sql() {
  mysql -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" -p"$DB_PASSWORD" hundun_server -N -B -e "$1" 2>/dev/null
}

req() { # req <method> <path> [json] [token] -> 输出 http 码，响应体落 /tmp/m3-body
  local method=$1 path=$2 json=${3:-} token=${4:-}
  local args=(-s -o /tmp/m3-body -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat /tmp/m3-body; }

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

note() { printf -- '- %s\n' "$1" >>"$OUT"; }
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }

# ---------- 清理上一轮测试数据 ----------
sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username LIKE '${RUN}%'"
sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
sql "DELETE FROM users WHERE username LIKE '${RUN}%'"
sql "DELETE FROM invite_codes WHERE code LIKE '${CODE_PREFIX}%'"
redis_cmd --scan --pattern 'rl:login:*' | tr '\n' ' ' | { read -r keys; [ -n "$keys" ] && redis_cmd del $keys; } >/dev/null 2>&1 || true
note "已清理上一轮 ${RUN}% 测试数据与限流计数"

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

s=$(req POST /api/auth/register "{\"username\":\"$U1\",\"email\":\"other@example.com\",\"password\":\"secret6\"}")
check "重复用户名 → 409" 409 "$s" "$(body)" '用户名已被占用'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_other\",\"email\":\"$U1@example.com\",\"password\":\"secret6\"}")
check "重复邮箱 → 409" 409 "$s" "$(body)" '邮箱已被注册'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_short\",\"email\":\"short@example.com\",\"password\":\"abc\"}")
check "密码少于 6 位 → 400" 400 "$s" "$(body)" '密码'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_badmail\",\"email\":\"not-an-email\",\"password\":\"secret6\"}")
check "邮箱格式非法 → 400" 400 "$s" "$(body)" '邮箱'

# ---------- 3. 邀请码 ----------
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_badcode\",\"email\":\"badcode@example.com\",\"password\":\"secret6\",\"inviteCode\":\"NOPE\"}")
check "A09 不存在的邀请码 → 409" 409 "$s" "$(body)" '邀请码无效'

ADMIN_ID=$(sql "SELECT id FROM users WHERE username = '$U1'")
sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_FRIEND', 'FRIEND', 1, 0, NULL, ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_friend\",\"email\":\"friend@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_FRIEND\"}")
check "A08 有效 FRIEND 邀请码注册" 200 "$s" "$(body)" '"identities":["FRIEND"]'
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_friend2\",\"email\":\"friend2@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_FRIEND\"}")
check "A09 用尽的邀请码 → 409" 409 "$s" "$(body)" '邀请码已用尽'
USED=$(sql "SELECT used_count FROM invite_codes WHERE code = '${CODE_PREFIX}_FRIEND'")
check "邀请码 used_count 记为 1（实库）" 200 "200" "used_count=$USED" 'used_count=1'

sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_EXPIRED', 'GUEST', 5, 0, '2020-01-01 00:00:00', ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_expired\",\"email\":\"expired@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_EXPIRED\"}")
check "A09 过期的邀请码 → 409" 409 "$s" "$(body)" '邀请码已过期'

sql "INSERT INTO invite_codes (code, preset_identities, max_uses, used_count, expires_at, created_by) VALUES ('${CODE_PREFIX}_MIX', 'FRIEND,ENGINEER', 5, 0, NULL, ${ADMIN_ID:-0})"
s=$(req POST /api/auth/register "{\"username\":\"${RUN}_mix\",\"email\":\"mix@example.com\",\"password\":\"secret6\",\"inviteCode\":\"${CODE_PREFIX}_MIX\"}")
check "A01 预设多身份按并集写入" 200 "$s" "$(body)" '"identities":["FRIEND","ENGINEER"]'

# ---------- 4. 登录 ----------
note "以下登录会计入 IP 维度限流（10 次/60 秒），批间清零计数"
reset_login_rate() {
  redis_cmd --scan --pattern 'rl:login:*' | tr '\n' ' ' | { read -r keys; [ -n "$keys" ] && redis_cmd del $keys; } >/dev/null 2>&1 || true
}

reset_login_rate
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
reset_login_rate
s=$(req POST /api/auth/email-code/send "{\"email\":\"$U1@example.com\"}")
check "A16 SMTP 未配置时发码 → 503 暂未开启" 503 "$s" "$(body)" '暂未开启'

# SMTP 未开无法真实发信；用 redis 直接种码，验证校验/消费/过期三条不变量
redis_cmd set "email:code:$U1@example.com" 654321 EX 300 >/dev/null
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"111111\"}")
check "A15 验证码错误 → 401" 401 "$s" "$(body)" '验证码错误'
LEFT=$(redis_cmd ttl "email:code:$U1@example.com")
note "错误验证码未被消费（TTL=${LEFT}s）"
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"654321\"}")
check "A14 有效验证码登录成功" 200 "$s" "$(body)" '"token"'
s=$(req POST /api/auth/login/email-code "{\"email\":\"$U1@example.com\",\"code\":\"654321\"}")
check "A15 验证码一次性：再次使用 → 401" 401 "$s" "$(body)" '验证码已过期'
s=$(req POST /api/auth/login/email-code "{\"email\":\"${RUN}_nobody@example.com\",\"code\":\"654321\"}")
check "A15 未注册邮箱验证码登录 → 401" 401 "$s" "$(body)" '尚未注册'

# ---------- 6. 会话 ----------
reset_login_rate
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
TOKEN=$(json_field "$(body)" token)
s=$(req POST /api/auth/logout '' "$TOKEN"); check "登出成功" 200 "$s" "$(body)" '"code":0'
s=$(req GET /api/me '' "$TOKEN"); check "登出后原 token 立即失效 → 401" 401 "$s" "$(body)" '未登录'

s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
TOKEN=$(json_field "$(body)" token)
sql "UPDATE users SET status = 0 WHERE username = '$U1'"
s=$(req GET /api/me '' "$TOKEN"); check "A03 禁用账号后原会话 → 403" 403 "$s" "$(body)" '已被禁用'
sql "UPDATE users SET status = 1 WHERE username = '$U1'"
s=$(req GET /api/me '' "$TOKEN"); check "禁用即吊销会话：恢复启用后旧 token 仍 → 401" 401 "$s" "$(body)" '未登录'
check "Redis token:{id} 已删除（实库）" 200 "200" "ttl=$(redis_cmd ttl "token:$(sql "SELECT id FROM users WHERE username = '$U1'")")" 'ttl=-2'

# 会话 30 分钟滑动续期
reset_login_rate
s=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"secret6\"}")
check "重新登录签发新会话" 200 "$s" "$(body)" '"token"'
TTL=$(redis_cmd ttl "token:$(sql "SELECT id FROM users WHERE username = '$U1'")")
note "会话 token:{id} TTL=${TTL}s（30 分钟滑动窗口）"
if [ "$TTL" -ge 1790 ] && [ "$TTL" -le 1800 ]; then
  PASS=$((PASS + 1)); printf 'PASS  会话 TTL 落在 1800s 滑动窗口内（实测 %s）\n' "$TTL" >>"$OUT"
else
  FAIL=$((FAIL + 1)); printf 'FAIL  会话 TTL 落在 1800s 滑动窗口内\n      实测 %s\n' "$TTL" >>"$OUT"
fi

# ---------- 7. 限流 ----------
reset_login_rate
LAST=""
for i in $(seq 1 11); do
  LAST=$(req POST /api/auth/login/username "{\"username\":\"$U1\",\"password\":\"wrongpw\"}")
done
check "A12 登录限流：第 11 次 → 429" 429 "$LAST" "$(cat /tmp/m3-body)" '频繁'
reset_login_rate

# ---------- 汇总 ----------
{
  echo
  echo "结果：PASS=$PASS FAIL=$FAIL"
} >>"$OUT"
cat "$OUT"
