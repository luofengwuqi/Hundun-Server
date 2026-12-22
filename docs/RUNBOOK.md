# 运行说明

版本：v0.2
更新日期：2026-12-18
适用基准：AGENTS.md v0.1、提交手册 v0.1
状态：本地开发与历史验收命令已有运行记录；仓库当前未见 CI 和生产部署配置，生产环境未验
本文维护：**真实存在、跑得通**的命令与环境边界。
本文不维护：规划中的命令、目标描述、产品范围（见 `PROJECT_PLAN.md`）。
规划态声明：本文只记录已实际跑通的命令；未填写的入口不代表工具链已建立。

> 本文件只记录仓库中存在的命令。历史命令在配置、依赖或代码变化后需要重新验证；没有部署配置不代表可以按本地命令上线。

## 工具链与配置

| 项 | 版本 / 取值 | 依据 |
| --- | --- | --- |
| 运行时（后端） | OpenJDK 17.0.20 | 已跑通 |
| 构建工具（后端） | Maven 3.9.12 | 已跑通 |
| 运行时（前端） | Node.js 22 + npm | 已跑通；使用 `frontend/package-lock.json` 和 `npm ci` |
| 前端框架 | Vue 3.5 + Vite 7 + Vue Router 4 + Pinia 3 | 已跑通 |
| 数据库 | MySQL 8.4（本机 127.0.0.1:3306） | 已跑通 |
| 系统依赖 | Redis（开发机服务） | 历史环境已连通；部署版本及网络配置未验 |

配置样例见 `.env.example`。开发与测试环境使用隔离数据库；测试账号不得拥有开发或生产库的写权限。
真实配置、凭据、数据库与用户素材不进入 Git、日志或截图。

**本地配置**：将 `.env.example` 复制为根目录 `.env.local`，只在本机填入真实配置；确认 `.gitignore` 已忽略并限制文件权限（建议 600）。后端启动前加载：`set -a && . ./.env.local && set +a`。必填项为 `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` / `APP_ORIGIN` / `JWT_SECRET`（≥32 字节）及 Redis 主机与端口。

生产数据库连接默认要求 MySQL TLS 证书与主机名校验。无 TLS 的本地开发库需显式设置 `DB_SSL_MODE=DISABLED`；生产不得使用此值。根 `.env.example` 列出项目自定义环境变量，框架通用覆盖项及实际默认值以 `application.yml` 为准。

主站会话的空闲期限用 `SESSION_IDLE_MINUTES`（默认 10080 分钟），绝对期限用 `JWT_EXPIRATION_HOURS`（默认 720 小时）。独立管理应用网关的空闲期限用 `ADMIN_APP_SESSION_IDLE_MINUTES`（默认 30 分钟）。配置更改在后端重启时生效。仍有效的旧会话完成一次受保护请求后按新空闲窗口续期，重新登录后取得按新绝对期限签发的票据。

## 启动

```sh
# 前端（端口 5577；/api 代理到后端 5757）
# 路由：`/`、`/login`、`/register`、`/admin`、`/admin/host-monitor`、`/write`；其余路径重定向到 `/`
cd frontend && npm ci && npm run dev

# 后端（端口 5757；先加载 .env.local）
set -a && . ./.env.local && set +a
mvn -q -f backend/pom.xml spring-boot:run -DskipTests \
  -Dspring-boot.run.arguments="--server.port=5757 --server.address=127.0.0.1"
```

实际结果（2026-12-04，单机开发环境）：前后端均可启动，`/api/health` 与经 Vite 代理的链路均返回正常。

> [!IMPORTANT]
> 后端**必须**带 `--server.address=127.0.0.1`。不带时 Tomcat 默认双栈绑定在部分机器上会报
> `BindException: 地址已在使用`（而 `ss` / `lsof` 查不到占用者，实测该端口可绑）；
> 显式只绑 IPv4 后即正常。开发期后端默认只监听 127.0.0.1。

## 检查

| 命令 | 说明 | 实际结果 |
| --- | --- | --- |
| `curl -s http://localhost:5757/api/health` | 后端健康检查 | 已通过（`{"code":0,"message":"ok","data":"ok"}`） |
| `curl -s http://localhost:5577/api/health` | 经 Vite 代理的链路 | 已通过（同上） |
| `curl -s http://localhost:5757/api/me` | 未带会话请求受保护接口 | 已通过（HTTP 401「未登录或会话已失效」） |
| `curl -s http://localhost:5757/api/services` | 服务列表接口（未带会话） | 已通过（HTTP 401） |
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m3.sh` | M3 注册/登录/会话/验证码/限流实测 | 2026-12-22 在隔离后端、MySQL 和 Redis 上通过，PASS=48 FAIL=0 |
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m4.sh` | M4 服务可见性与 D018 entry 接口实测 | 已通过（2026-12-04，PASS=25 FAIL=0） |
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m7.sh` | 管理端 HTTP 实测 | 历史通过（2026-12-11，PASS=42 FAIL=0）；修订后待真实环境回归 |
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m8.sh` | 内容与上传 HTTP 实测 | 历史通过（2026-12-11，PASS=29 FAIL=0）；修订后待真实环境回归 |

这些历史 HTTP 结果发生日期不同，新版本仍需在隔离的 MySQL、Redis、后端和测试邮箱环境重跑。脚本会读取 `.env.local`，写入测试账号与数据，不应指向共享开发或生产资源。M4/M7/M8 使用随机工作目录和本轮随机前缀，退出前只清理本轮账号及关联数据；测试不得通过删除其他客户端的限流键来获得通过。断言对应 `docs/ACCEPTANCE.md`。

2026-12-16 已用临时假客户端对 M4/M7/M8 做隔离模拟，覆盖正常流程、断言失败、清理失败、Redis 删除失败、注册传输失败和并行运行。该模拟只验证脚本控制流与清理范围，不证明真实后端或数据库通过。M8 在本地默认上传目录不存在时会把“被拒文件未落盘”标为环境阻塞，不计为通过。

本轮在不加载真实配置的条件下执行的构建与检查：

```sh
mvn -B -f backend/pom.xml test package
cd frontend && npm run build && npm audit
```

2026-12-16 两端构建通过，前端 `npm audit` 为零命中；Maven 显示没有后端正式测试，构建通过不代表正式测试覆盖。安全检查、临时隔离工具及适用范围记在 `ACCEPTANCE.md`。Vite 提示管理页 JS 包超过 500 kB。

当前仓库未发现 `.github/workflows/`、根目录 `check.sh` 或自动化 CI 配置；不要将其描述为现有检查入口。命令存在但没跑过时写「未执行」，不写「通过」。

## 迁移 / 数据

- 迁移连续编号，已应用迁移不随意重写；清库不作为正常迁移方式。
- 破坏性变化先准备可验证的备份与恢复方式，并取得覆盖该操作的授权。
- 增量迁移通过仓库脚本执行：

```sh
./scripts/migrate.sh
```

只读查看迁移状态与待执行文件时可使用 `./scripts/migrate.sh --dry-run`。无需实际数据库即可执行 `bash scripts/verify-migrate.sh`，它在临时项目中使用模拟 MySQL 校验只读预览、凭据文件和失败清理；该模拟不能证明真实数据库迁移成功。

发布服务帮助功能前，已有库先用 `./scripts/migrate.sh` 应用 `009_service_help`，新库可由完整 `db/schema.sql` 初始化。前端静态服务须将 `/services/:code/help` 的直达请求回退到 `index.html`，`/api/` 继续转发后端。`deploy/nginx/admin-apps.conf.example` 已示例化 SPA 回退。反向代理若限制请求体，帮助上传路径须允许 2 MiB 文件和 multipart 请求开销。

发布主机监控前，已有库先执行 `./scripts/migrate.sh` 应用 `010_host_monitor`，确认 A6 的 `url` 为 `/admin/host-monitor`、`entry_type` 为 `INTERNAL`；新库导入完整 schema、seed 后会包含 A6。后端主机须在 `127.0.0.1:19999` 提供 Netdata，须把 `/admin/host-monitor` 的直达请求同样回退到 `index.html` 并转发 `/api/`。不需要新增域名、暴露 19999 或改变既有 `/admin/apps/netdata/v3/` 网关；前端调用的是本站 `/api/admin/host-monitor`，仅转发管理员有效会话。验收应覆盖匿名 401、普通用户 403、管理员 200 与页面内跳转；若指标接口返回 503，先核对本机 Netdata 与上述采集端口。

`scripts/migrate.sh` 会读根 `.env.local`，并为 MySQL 客户端创建权限受限的临时凭据文件；不得将数据库密码作为 `-pPASSWORD` 命令行参数传入。为加载初始服务种子，使用本机权限为 600 的 MySQL client option file（不放进仓库），再执行：

```sh
mysql --defaults-extra-file="$HOME/.my.cnf" "$DB_NAME" \
  < backend/src/main/resources/db/seed.sql
```

该 option file 由管理员在仓库外创建，内容示例：

```ini
[client]
host=127.0.0.1
port=3306
user=你的数据库用户
password=你的数据库密码
```

新库和增量迁移、初始种子的实际表结构分别见 `backend/src/main/resources/db/schema.sql`、`scripts/migrations/`、`backend/src/main/resources/db/seed.sql`。备份恢复及生产持久化步骤仍未完成。


## 邮箱验证码登录（本地怎么验）

本机默认没有 SMTP，`MAIL_ENABLED=false` 时后端返回 503「验证码登录暂未开启」，登录页也不会渲染「验证码」Tab
（前端启动时会问一次 `GET /api/capabilities`，以它为准，构建期 `VITE_SMTP_ENABLED` 只是兜底）。

要完整验证这条链路，用仓库里的调试 SMTP（只收不发，信写到 `/tmp/mail.log`）：

```bash
python3 scripts/dev-smtp.py &          # 监听 127.0.0.1:2525

MAIL_ENABLED=true MAIL_SMTP_HOST=127.0.0.1 MAIL_SMTP_PORT=2525 \
MAIL_SMTP_AUTH=false MAIL_SMTP_STARTTLS=false MAIL_USERNAME=dev@hundun.local \
mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.arguments="--server.port=5757 --server.address=127.0.0.1"

tail -f /tmp/mail.log                   # 里面就是验证码
```

真实投递时由受保护的环境配置提供 `MAIL_SMTP_HOST/PORT/USERNAME/AUTH_CODE`；邮箱地址和授权码不得写入本文件或仓库。部分服务商的 465 端口使用 **SSL**，与 587 STARTTLS 不同；应按服务商当前设置配置：

```
MAIL_SMTP_HOST=smtp.qq.com
MAIL_SMTP_PORT=465
MAIL_SMTP_SSL=true
MAIL_SMTP_STARTTLS=false
MAIL_USERNAME=从本机受保护配置读取
MAIL_AUTH_CODE=QQ邮箱设置→账户→POP3/SMTP服务 生成的「授权码」（不是登录密码）
MAIL_ENABLED=true
```
验证码存在 Redis `email:code:{email}`，TTL 5 分钟；成功验证后原子消费。

## 部署

- 生产构建、原生依赖、持久化目录、重启后数据可读 — [未执行]
- 部署验证以实际运行为准；构建通过不等于已上线。
- Dockerfile / Compose / Nginx 配置：未见于当前仓库，未执行
- 域名 / HTTPS / 代理可信 IP / 安全响应头：未部署、未验收
- 上传目录持久化、数据和素材备份恢复、恢复演练：未完成
- 依赖漏洞复查与全流程生产验收：未完成
- 生产约定：域名 + Nginx 反代（D004）；当前清单只是目标，不是可运行部署步骤。

### 服务入口部署

2026-12-17 的检查在本机和服务器进行。本机 Hundun 前端 `127.0.0.1:5577` 和后端 `127.0.0.1:5757` 的 `/api/health` 均返回 `200`，MySQL 与 Redis 均绑定回环。服务器 Hundun 前端监听 `0.0.0.0:5577`，测试站经 `cloudflared` 走 HTTPS，健康接口返回 `200`。后端 `5757`、MySQL `3306` 和 Redis `6379` 均绑定回环。`www.hundun.fashion` 当前转到 `127.0.0.1:8080` 的施工页，TLS 校验通过，`/api` 与 `/api/health` 均返回 `404`。可读取的 Tunnel 入口配置没有指向 Hermes 或 Kuma，Tailscale Serve/Funnel 当前无配置。

| 服务 | 已确认源站和协议 | 浏览器地址与认证 |
| --- | --- | --- |
| Uptime Kuma `S1` | 容器监听 `*:3001`，宿主仅将 `3001` 发布到 Tailscale IPv4。HTTP `/` 重定向到 `/dashboard`。`/socket.io/` 实测 WebSocket 升级 `101` | Tailnet 客户端可用 `http://<服务器的 Tailscale IPv4>:3001/dashboard`，浏览器代理需绕过该地址。按连接指南建立隧道后也可用 `http://127.0.0.1:13001/dashboard`。匿名 Socket.IO 返回 `loginRequired`，用户在 Kuma 页面登录 |
| Hermes `A1` | Hermes Agent `v0.23.6` 容器使用 host 网络。`http://127.0.0.1:8642/health` 返回 `200`，`/` 返回 `404`，未带 Bearer 请求 `/v1/models` 返回 `401` | Gateway API 需要 `Authorization: Bearer …`。检查时 `9119`、`9120` 均无监听，A1 保留筹备中 |

Kuma 可在客户端运行 `ssh -N -o ExitOnForwardFailure=yes hp`，使用附件中的 `LocalForward 13001`。这个回环地址适用于每台已建立相同隧道的设备。共享给其他用户时，将 `S1` 配为其浏览器能访问的 Tailnet 地址，或为 Kuma 配置独立 HTTPS 域名。独立域名的根路径转发到 `http://<服务器的 Tailscale IPv4>:3001`，服务卡片保存该域名的 `/dashboard`。Kuma 的前端资源和 Socket.IO 使用根路径。使用 Nginx 时，上游启用 HTTP/1.1，保留 `Host` 和 HTTPS 协议信息，转发 `/socket.io/` 的 `Upgrade`、`Connection`，验收时同时检查静态资源、WebSocket、登录页面和登录后的会话。

Hermes 运维 Webapp 需要单独启动。运维先核对安装版本的 `hermes webapp --status` 和认证选项，再使用仅管理员可达的 HTTPS 入口。按上游 Webapp 方案，同机的 Tailscale Serve 或受控代理转发到 Webapp 的回环端口，`webapp.public_url` 填实际 HTTPS 源并配置独立登录服务。当前 Hermes 具有宿主运维能力，访问范围按系统管理权限控制。Gateway 的 `8642` 及 Bearer 密钥用于 API 客户端。

部署顺序和回归步骤

1. 在目标库执行已验证的 `./scripts/migrate.sh`，确认应用 `008_service_entries`。空库按本文件的种子导入方式建目录。发布顺序为数据库、后端、前端。前端静态主机须将 `/admin`、`/write` 的直接访问回退到 SPA 的 `index.html` 并继续单独转发 `/api`。
2. 用管理员登录 `后台管理 → 服务管理`。编辑 `S1`，选择独立应用，保存已从目标用户网络验证的完整地址，状态选上线。`A1` 在 Webapp HTTPS 和认证通过后按同一方式配置。真实地址写入部署库，口令、授权头和值由目标应用保管。
3. 回第二屏，分别点击「后台管理」与「写点什么」，检查原标签到达 `/admin`、`/write` 且会话有效。点击上线的独立应用，检查新标签到达目标应用及其登录页。浏览器进行顶层页面跳转，认证 API 由目标应用自己的前端访问。
4. 在工作台分别新增站内和外部条目，设置图标、排序、状态及身份范围。用管理员、范围内和范围外的账号复测清单与点击。对条目停用后再次进入第二屏，确认卡片隐藏且 `/api/services/{code}/entry` 返回 `404`。
