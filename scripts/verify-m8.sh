#!/usr/bin/env bash
# M8 HTTP 实测：F06 内容与上传（A19–A24）
# 对照 docs/IMPLEMENTATION.md §7 内容/上传接口 与 docs/ACCEPTANCE.md A19–A24。
# 用法：BASE=http://127.0.0.1:5757 ./scripts/verify-m8.sh
set -euo pipefail
cd "$(dirname "$0")/.."
set -a && . ./.env.local && set +a
: "${DB_USER:?需要设置 DB_USER}" "${DB_PASSWORD?需要设置 DB_PASSWORD}"

BASE=${BASE:-http://127.0.0.1:5757}
umask 077
RUN_ID=$(od -An -N8 -tx1 /dev/urandom | tr -d ' \n')
WORK_DIR=$(mktemp -d "${TMPDIR:-/tmp}/hundun-m8.XXXXXXXX")
RUN="m8test${RUN_ID}"
INVITE="M8INVITE${RUN_ID}"
OUT="$WORK_DIR/results.txt"
BODY="$WORK_DIR/body.json"
MYSQL_DEFAULTS="$WORK_DIR/mysql.cnf"
USERS="'${RUN}_admin','${RUN}_guest'"
OWNED_INVITE=0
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
  local status=$? user_id user_ids owned_user_ids=0 cleanup_failed=0
  set +e
  if [ "$MYSQL_READY" -eq 1 ] && [ "$OWNED_INVITE" -eq 1 ]; then
    if user_ids=$(sql "SELECT u.id FROM users u JOIN invite_uses iu ON iu.user_id = u.id JOIN invite_codes ic ON ic.id = iu.invite_id WHERE u.username IN ($USERS) AND ic.code = '$INVITE'"); then
      while IFS= read -r user_id; do
        if [[ "$user_id" =~ ^[0-9]+$ ]]; then
          owned_user_ids+=",$user_id"
          redis_cli del "sessions:$user_id" "token:$user_id" >/dev/null || cleanup_failed=1
        fi
      done <<< "$user_ids"
      sql "START TRANSACTION;
        DELETE FROM post_images WHERE post_id IN (SELECT id FROM posts WHERE author_id IN ($owned_user_ids));
        DELETE FROM posts WHERE author_id IN ($owned_user_ids);
        DELETE FROM admin_logs WHERE actor_id IN ($owned_user_ids);
        DELETE FROM invite_uses WHERE user_id IN ($owned_user_ids);
        DELETE FROM identities WHERE user_id IN ($owned_user_ids);
        DELETE FROM service_grants WHERE user_id IN ($owned_user_ids);
        DELETE FROM users WHERE id IN ($owned_user_ids);
        DELETE FROM invite_codes WHERE code = '$INVITE';
        COMMIT;" >/dev/null || cleanup_failed=1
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

req() { # method path json token
  local method=$1 path=$2 json=${3:-} token=${4:-}
  if [ "$method" = "POST" ] && [ "$path" = "/api/auth/register" ]; then sleep 13; fi
  local args=(-sS -o "$BODY" -w '%{http_code}' -X "$method" "$BASE$path" -H 'Accept: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  if [ -n "$json" ]; then args+=(-H 'Content-Type: application/json' -d "$json"); fi
  curl "${args[@]}"
}
body() { cat "$BODY"; }
json_field() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p'; }
json_num() { printf '%s' "$1" | sed -n 's/.*"'"$2"'"[[:space:]]*:[[:space:]]*\([0-9]*\).*/\1/p'; }

check() {
  local desc=$1 want=$2 got=$3
  if [ "$want" = "$got" ]; then
    PASS=$((PASS+1)); printf 'PASS  %s  (期望=%s)\n' "$desc" "$want" >>"$OUT"
  else
    FAIL=$((FAIL+1)); printf 'FAIL  %s  期望=%s 实际=%s  body=%s\n' "$desc" "$want" "$got" "$(head -c 240 "$BODY")" >>"$OUT"
  fi
}
check_ok() { # desc 条件(1/0) extra
  local desc=$1 cond=$2 extra=${3:-}
  if [ "$cond" = "1" ]; then PASS=$((PASS+1)); printf 'PASS  %s\n' "$desc" >>"$OUT";
  else FAIL=$((FAIL+1)); printf 'FAIL  %s  %s\n' "$desc" "$extra" >>"$OUT"; fi
}

printf '本轮测试前缀 %s；注册请求间隔 13 秒，结束后清理本轮数据\n' "$RUN" >>"$OUT"
OWNER=$(sql "SELECT COALESCE(MIN(id), 0) FROM users")
sql "INSERT INTO invite_codes (code,preset_identities,max_uses,used_count,created_by) VALUES ('${INVITE}','ADMIN',20,0,${OWNER:-0})"
OWNED_INVITE=1

PWD_T='M8Pass#2026'

reg() { # username email
  req POST /api/auth/register "{\"username\":\"$1\",\"email\":\"$2\",\"password\":\"$PWD_T\",\"inviteCode\":\"${INVITE}\"}"
}
ADMIN_STATUS=$(reg "${RUN}_admin" "${RUN}_admin@test.local")
ADMIN_TOKEN=$(json_field "$(body)" token)
GUEST_STATUS=$(reg "${RUN}_guest" "${RUN}_guest@test.local")
GUEST_TOKEN=$(json_field "$(body)" token)
if [ "$ADMIN_STATUS" != 200 ] || [ "$GUEST_STATUS" != 200 ] || [ -z "$ADMIN_TOKEN" ] || [ -z "$GUEST_TOKEN" ]; then
  printf '注册失败，终止。ADMIN HTTP=%s，GUEST HTTP=%s\n' "$ADMIN_STATUS" "$GUEST_STATUS" >&2
  exit 1
fi
sql "DELETE i FROM identities i JOIN users u ON u.id=i.user_id JOIN invite_uses iu ON iu.user_id=u.id JOIN invite_codes ic ON ic.id=iu.invite_id WHERE u.username='${RUN}_guest' AND ic.code='$INVITE' AND i.type='ADMIN'"
check_ok "准备：拿到 ADMIN token" 1
check_ok "准备：拿到 GUEST token" 1

# ---------------- A19 置顶公告 ----------------
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 普通1\",\"content\":\"c\"}" "$ADMIN_TOKEN")
check "A19 建普通公告 → 200" "200" "$c"
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 置顶\",\"content\":\"c\",\"pinned\":1}" "$ADMIN_TOKEN")
check "A19 建置顶公告(pinned=1) → 200" "200" "$c"
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 布尔置顶\",\"content\":\"c\",\"pinned\":true}" "$ADMIN_TOKEN")
check "A19 pinned=true 布尔入参 → 200" "200" "$c"
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
PINNED_ORDER=$(printf '%s' "$(body)" | python3 -c "import sys,json;d=json.load(sys.stdin).get('data') or [];own=[x for x in d if x.get('title','').startswith('${RUN}')];normal=[i for i,x in enumerate(own) if not x.get('pinned')];pinned=[i for i,x in enumerate(own) if x.get('pinned')];print(1 if normal and pinned and max(pinned)<min(normal) else 0)" 2>/dev/null || true)
check_ok "A19 本轮置顶公告排在本轮普通公告之前" "${PINNED_ORDER:-0}" "实际列表=$(head -c 240 "$BODY")"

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
print(1 if hit and hit[0].get('title') in (None,'') else 0)" 2>/dev/null || true)
check "A20 碎碎念 title 为空（不出现占位）" "1" "${TITLE_NULL:-0}"

# ---------------- A21 日志 + 配图 ----------------
python3 - "$WORK_DIR" <<'PY'
import pathlib
import struct
import sys
import zlib

directory = pathlib.Path(sys.argv[1])
def chunk(kind, data):
    return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))

png = (b'\x89PNG\r\n\x1a\n'
       + chunk(b'IHDR', struct.pack('>IIBBBBB', 1, 1, 8, 6, 0, 0, 0))
       + chunk(b'IDAT', zlib.compress(b'\x00\x00\x00\x00\xff'))
       + chunk(b'IEND', b''))
(directory / 'm8.png').write_bytes(png)
(directory / 'm8_big.png').write_bytes(b'\x89PNG\r\n\x1a\n' + b'\0' * (6 * 1024 * 1024))
(directory / 'm8.gif').write_bytes(b'GIF89a' + b'\0' * 200)
PY
UP_CODE=$(curl -sS -o "$BODY" -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@$WORK_DIR/m8.png;type=image/png")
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
check_ok "A22 前台看不到草稿" "$(grep -c "${RUN} 草稿" "$BODY" | awk '{print ($1==0)?1:0}' || true)"
req GET "/api/admin/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
check_ok "A22 管理端看得到草稿" "$(grep -c "${RUN} 草稿" "$BODY" | awk '{print ($1>0)?1:0}' || true)"
c=$(req PATCH "/api/admin/posts/$DRAFT_ID" '{"status":"published"}' "$ADMIN_TOKEN")
check "A22 改回已发布 → 200" "200" "$c"
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
check_ok "A22 发布后前台可见" "$(grep -c "${RUN} 草稿" "$BODY" | awk '{print ($1>0)?1:0}' || true)"

# ---------------- A23 权限 ----------------
# 留一条草稿供公开详情 404 校验（A22 那条已改回 published）
c=$(req POST /api/admin/posts "{\"type\":\"ANNOUNCEMENT\",\"title\":\"${RUN} 详情草稿\",\"content\":\"${RUN} 详情草稿内容\",\"status\":\"draft\"}" "$ADMIN_TOKEN")
check "A23 建详情用草稿 → 200" "200" "$c"
DRAFT_DETAIL_ID=$(json_num "$(body)" id)
# 已发布条目：由前面的公告建立，取列表第一条的 id（置顶/普通均可）
req GET "/api/posts?type=ANNOUNCEMENT" "" "$ADMIN_TOKEN" >/dev/null
PUB_DETAIL_ID=$(printf '%s' "$(body)" | python3 -c "import sys,json;d=json.load(sys.stdin).get('data') or [];print(d[0]['id'] if d else '')" 2>/dev/null || true)

c=$(req GET /api/posts)
check "A23 未登录 GET /api/posts → 200" "200" "$c"
check_ok "A23 未登录 GET /api/posts 不含草稿" "$(grep -c "${RUN} 详情草稿" "$BODY" | awk '{print ($1==0)?1:0}' || true)"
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
BEFORE=''
if [ -d backend/data/uploads ]; then BEFORE=$(find backend/data/uploads -type f | wc -l); fi
c=$(curl -sS -o "$BODY" -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@$WORK_DIR/m8_big.png;type=image/png")
check "A24 6MB 文件 → 413" "413" "$c"
c=$(curl -sS -o "$BODY" -w '%{http_code}' -X POST "$BASE/api/admin/uploads" -H "Authorization: Bearer $ADMIN_TOKEN" -F "file=@$WORK_DIR/m8.gif;type=image/gif")
check "A24 gif → 415" "415" "$c"
if [ -n "$BEFORE" ]; then
  AFTER=$(find backend/data/uploads -type f | wc -l)
  check_ok "A24 被拒文件未落盘（文件数 $BEFORE → $AFTER）" "$( [ "$BEFORE" = "$AFTER" ] && echo 1 || echo 0 )"
else
  printf 'BLOCKED A24 被拒文件未落盘：本地默认上传目录不存在，无法检查\n' >>"$OUT"
fi

{ echo; echo "结果：PASS=$PASS FAIL=$FAIL"; } >>"$OUT"
cat "$OUT"
[ "$FAIL" -eq 0 ]
