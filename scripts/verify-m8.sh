#!/usr/bin/env bash
# M8 HTTP 实测：F06 内容与上传（A19–A24）
# 对照 docs/IMPLEMENTATION.md §7 内容/上传接口 与 docs/ACCEPTANCE.md A19–A24。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m8.sh
set -u
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a

BASE=${BASE:-http://127.0.0.1:5757}
RUN=m8test
INVITE=M8INVITE
OUT=/tmp/m8-results.txt
: > "$OUT"
PASS=0
FAIL=0

sql() {
  mysql -h "${DB_HOST:-127.0.0.1}" -P "${DB_PORT:-3306}" -u "$DB_USER" -p"$DB_PASSWORD" "${DB_NAME:-hundun_server}" -N -B -e "$1" 2>/dev/null
}
redis_cli() {
  if [ -n "${REDIS_PASSWORD:-}" ]; then redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" -a "$REDIS_PASSWORD" --no-auth-warning "$@";
  else redis-cli -h 127.0.0.1 -p "${REDIS_PORT:-6379}" "$@"; fi
}

req() { # method path json token
  local method=$1 path=$2 json=${3:-} token=${4:-}
  local args=(-s -o /tmp/m8-body -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat /tmp/m8-body; }
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }
json_num() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*\([0-9]*\).*/\1/p'; }

check() {
  local desc=$1 want=$2 got=$3
  if [ "$want" = "$got" ]; then
    PASS=$((PASS+1)); printf 'PASS  %s  (期望=%s)\n' "$desc" "$want" >>"$OUT"
  else
    FAIL=$((FAIL+1)); printf 'FAIL  %s  期望=%s 实际=%s  body=%s\n' "$desc" "$want" "$got" "$(body | head -c 240)" >>"$OUT"
  fi
}
check_ok() { # desc 条件(1/0) extra
  local desc=$1 cond=$2 extra=${3:-}
  if [ "$cond" = "1" ]; then PASS=$((PASS+1)); printf 'PASS  %s\n' "$desc" >>"$OUT";
  else FAIL=$((FAIL+1)); printf 'FAIL  %s  %s\n' "$desc" "$extra" >>"$OUT"; fi
}

# ---------------- 清理 ----------------
sql "DELETE FROM posts WHERE title LIKE '${RUN}%' OR content LIKE '${RUN}%'"
sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
sql "DELETE i FROM identities i JOIN users u ON u.id = i.user_id WHERE u.username LIKE '${RUN}%'"
sql "DELETE FROM service_grants WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
sql "DELETE FROM users WHERE username LIKE '${RUN}%'"
sql "DELETE FROM invite_codes WHERE code = '${INVITE}'"
sql "INSERT INTO invite_codes (code,preset_identities,max_uses,used_count,created_by) VALUES ('${INVITE}','ADMIN',20,0,1)"
redis_cli --scan --pattern 'rl:*' 2>/dev/null | tr '\n' ' ' | { read -r keys; [ -n "$keys" ] && redis_cli del $keys; } >/dev/null 2>&1 || true

PWD_T='M8Pass#2026'

reg() { # username email
  req POST /api/auth/register "{\"username\":\"$1\",\"email\":\"$2\",\"password\":\"$PWD_T\",\"inviteCode\":\"${INVITE}\"}"
}
reg "${RUN}_admin" "${RUN}_admin@test.local" >/dev/null
ADMIN_TOKEN=$(json_field "$(body)" token)
reg "${RUN}_guest" "${RUN}_guest@test.local" >/dev/null
GUEST_TOKEN=$(json_field "$(body)" token)
sql "DELETE i FROM identities i JOIN users u ON u.id=i.user_id WHERE u.username='${RUN}_guest' AND i.type='ADMIN'"
check_ok "准备：拿到 ADMIN token" "$([ -n "$ADMIN_TOKEN" ] && echo 1 || echo 0)"
check_ok "准备：拿到 GUEST token" "$([ -n "$GUEST_TOKEN" ] && echo 1 || echo 0)"

# ---------------- A19 置顶公告 ----------------
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 普通1\",\"content\":\"c\"}" "$ADMIN_TOKEN")
check "A19 建普通公告 → 200" "200" "$c"
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 置顶\",\"content\":\"c\",\"pinned\":1}" "$ADMIN_TOKEN")
check "A19 建置顶公告(pinned=1) → 200" "200" "$c"
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 布尔置顶\",\"content\":\"c\",\"pinned\":true}" "$ADMIN_TOKEN")
check "A19 pinned=true 布尔入参 → 200" "200" "$c"
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
FIRST=$(printf '%s' "$(body)" | python3 -c "import sys,json;d=json.load(sys.stdin).get('data') or [];print((d[0]['title'] if d else ''))" 2>/dev/null)
case "$FIRST" in
  "${RUN} 置顶"|"${RUN} 布尔置顶") check_ok "A19 前台首条是置顶项" 1 ;;
  *) check_ok "A19 前台首条是置顶项" 0 "实际首条=$FIRST" ;;
esac

# ---------------- 时区一致性 ----------------
req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 时区\",\"content\":\"c\"}" "$ADMIN_TOKEN" >/dev/null
NEWEST=$(body)
PUB=$(json_field "$NEWEST" publishedAt); UPD=$(json_field "$NEWEST" updatedAt)
DIFF=$(python3 -c "
from datetime import datetime as d
try:
    a=d.fromisoformat('$PUB'); b=d.fromisoformat('$UPD'); print(int(abs((a-b).total_seconds())))
except Exception: print(99999)" 2>/dev/null)
check_ok "时区一致：publishedAt 与 updatedAt 差 < 120s（实际 ${DIFF}s）" "$([ "${DIFF:-99999}" -lt 120 ] && echo 1 || echo 0)"

# ---------------- A20 碎碎念（无标题） ----------------
c=$(req POST /api/admin/posts "{\"type\":\"THOUGHT\",\"content\":\"${RUN} 碎碎念内容\"}" "$ADMIN_TOKEN")
check "A20 碎碎念无标题 → 200" "200" "$c"
req GET "/api/posts?type=THOUGHT" "" "$ADMIN_TOKEN" >/dev/null
TITLE_NULL=$(printf '%s' "$(body)" | python3 -c "
import sys,json
d=json.load(sys.stdin).get('data') or []
hit=[x for x in d if x.get('content','').startswith('${RUN}')]
print(1 if hit and hit[0].get('title') in (None,'') else 0)" 2>/dev/null)
check "A20 碎碎念 title 为空（不出现占位）" "1" "${TITLE_NULL:-0}"

# ---------------- A21 日志 + 配图 ----------------
python3 - <<'PY'
import base64
open('/tmp/m8.png','wb').write(base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="))
open('/tmp/m8_big.png','wb').write(b'\x89PNG\r\n\x1a\n'+b'\0'*(6*1024*1024))
open('/tmp/m8.gif','wb').write(b'GIF89a'+b'\0'*200)
PY
UP_CODE=$(curl -s -o /tmp/m8-body -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/m8.png")
check "A21 上传 png → 200" "200" "$UP_CODE"
URL=$(json_field "$(body)" url)
c=$(req POST /api/admin/posts "{\"type\":\"LOG\",\"title\":\"${RUN} 日志\",\"content\":\"带图\",\"coverUrl\":\"$URL\"}" "$ADMIN_TOKEN")
check "A21 建日志并挂配图 → 200" "200" "$c"
c=$(req GET "$URL" "" "$ADMIN_TOKEN")
check "A21 配图可从 /uploads/ 取到 → 200" "200" "$c"
check_ok "A21 上传返回前缀为 /uploads/" "$(case "$URL" in /uploads/*) echo 1;; *) echo 0;; esac)"

# ---------------- A22 草稿 ----------------
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 草稿\",\"content\":\"${RUN} 草稿内容\",\"status\":\"draft\"}" "$ADMIN_TOKEN")
check "A22 建草稿 → 200" "200" "$c"
DRAFT_ID=$(json_num "$(body)" id)
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
check_ok "A22 前台看不到草稿" "$(grep -c "${RUN} 草稿" /tmp/m8-body | awk '{print ($1==0)?1:0}')"
req GET "/api/admin/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
check_ok "A22 管理端看得到草稿" "$(grep -c "${RUN} 草稿" /tmp/m8-body | awk '{print ($1>0)?1:0}')"
c=$(req PATCH "/api/admin/posts/$DRAFT_ID" '{"status":"published"}' "$ADMIN_TOKEN")
check "A22 改回已发布 → 200" "200" "$c"
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
check_ok "A22 发布后前台可见" "$(grep -c "${RUN} 草稿" /tmp/m8-body | awk '{print ($1>0)?1:0}')"

# ---------------- A23 权限 ----------------
# 留一条草稿供公开详情 404 校验（A22 那条已改回 published）
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 详情草稿\",\"content\":\"${RUN} 详情草稿内容\",\"status\":\"draft\"}" "$ADMIN_TOKEN")
check "A23 建详情用草稿 → 200" "200" "$c"
DRAFT_DETAIL_ID=$(json_num "$(body)" id)
# 已发布条目：由前面的公告建立，取列表第一条的 id（置顶/普通均可）
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
PUB_DETAIL_ID=$(printf '%s' "$(body)" | python3 -c "import sys,json;d=json.load(sys.stdin).get('data') or [];print(d[0]['id'] if d else '')" 2>/dev/null)

c=$(req GET /api/posts)
check "A23 未登录 GET /api/posts → 200" "200" "$c"
check_ok "A23 未登录 GET /api/posts 不含草稿" "$(grep -c "${RUN} 详情草稿" /tmp/m8-body | awk '{print ($1==0)?1:0}')"
c=$(req GET "/api/posts/${PUB_DETAIL_ID}")
check "A23 未登录 GET /api/posts/{published_id} → 200" "200" "$c"
c=$(req GET "/api/posts/${DRAFT_DETAIL_ID}")
check "A23 未登录 GET /api/posts/{draft_id} → 404" "404" "$c"
c=$(req GET "/api/admin/posts" "" "$GUEST_TOKEN")
check "A23 非 Admin GET /api/admin/posts → 403" "403" "$c"
c=$(req POST /api/admin/posts "{\"type\":\"THOUGHT\",\"content\":\"x\"}" "$GUEST_TOKEN")
check "A23 非 Admin 建帖 → 403" "403" "$c"
c=$(req GET "/api/admin/posts")
check "A23 未登录 GET /api/admin/posts → 401" "401" "$c"

# ---------------- A24 上传限制 ----------------
BEFORE=$(find backend/data/uploads -type f 2>/dev/null | wc -l)
c=$(curl -s -o /tmp/m8-body -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/m8_big.png")
check "A24 6MB 文件 → 413" "413" "$c"
c=$(curl -s -o /tmp/m8-body -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@/tmp/m8.gif")
check "A24 gif → 415" "415" "$c"
AFTER=$(find backend/data/uploads -type f 2>/dev/null | wc -l)
check_ok "A24 被拒文件未落盘（文件数 $BEFORE → $AFTER）" "$( [ "$BEFORE" = "$AFTER" ] && echo 1 || echo 0 )"

# ---------------- 清理 ----------------
sql "DELETE FROM posts WHERE title LIKE '${RUN}%' OR content LIKE '${RUN}%'"
sql "DELETE FROM invite_uses WHERE user_id IN (SELECT id FROM users WHERE username LIKE '${RUN}%')"
sql "DELETE i FROM identities i JOIN users u ON u.id=i.user_id WHERE u.username LIKE '${RUN}%'"
sql "DELETE FROM users WHERE username LIKE '${RUN}%'"
sql "DELETE FROM invite_codes WHERE code='${INVITE}'"

{ echo; echo "结果：PASS=$PASS FAIL=$FAIL"; } >>"$OUT"
cat "$OUT"
[ "$FAIL" -eq 0 ]
