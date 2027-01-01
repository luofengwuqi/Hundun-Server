# 运行说明

版本：v0.3
更新日期：2026-12-30
适用基准：AGENTS.md v0.1、提交手册 v0.1
状态：本地开发、历史验收、安卓隔离构建/模拟器验证与 2026-12-22 生产上线已有运行记录；仓库不含 CI 和生产部署配置，生产实际配置位于服务器仓库外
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
| Android 构建 | JDK 17、Android SDK 36、Build-Tools 36.0.0、Gradle Wrapper 8.14.3、AGP 8.13.2、Kotlin 2.2.20 | 2026-12-22 已跑通；Android SDK 路径按本机实际设置 |

配置样例见 `.env.example`。开发与测试环境使用隔离数据库；测试账号不得拥有开发或生产库的写权限。
真实配置、凭据、数据库与用户素材不进入 Git、日志或截图。

**本地配置**：将 `.env.example` 复制为根目录 `.env.local`，只在本机填入真实配置；确认 `.gitignore` 已忽略并限制文件权限（建议 600）。后端启动前加载：`set -a && . ./.env.local && set +a`。必填项为 `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` / `APP_ORIGIN` / `JWT_SECRET`（≥32 字节）及 Redis 主机与端口。

生产数据库连接默认要求 MySQL TLS 证书与主机名校验。无 TLS 的本地开发库需显式设置 `DB_SSL_MODE=DISABLED`；生产不得使用此值。根 `.env.example` 列出项目自定义环境变量，框架通用覆盖项及实际默认值以 `application.yml` 为准。

主站会话的空闲期限用 `SESSION_IDLE_MINUTES`（默认 10080 分钟），绝对期限用 `JWT_EXPIRATION_HOURS`（默认 720 小时）。独立管理应用网关的空闲期限用 `ADMIN_APP_SESSION_IDLE_MINUTES`（默认 30 分钟）。配置更改在后端重启时生效。仍有效的旧会话完成一次受保护请求后按新空闲窗口续期，重新登录后取得按新绝对期限签发的票据。

同一账号可以在不同设备同时登录。分别检查两台设备都能读取 `/api/me`，再退出其中一台，另一台应保留登录。新发行的票据保存在 `sessions:<用户 ID>`；无需迁移数据库或清空 Redis。若回滚到只识别 `token:<用户 ID>` 的旧版本，升级后新签发的会话需要重新登录；不应清空共享 Redis。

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
| `mvn -B -f backend/pom.xml test` | 后端单元/控制器测试 | 2026-12-22 通过：16 tests，0 failures，0 errors |
| `cd frontend && npm run build` | 前端生产构建 | 2026-12-22 通过：Vite 7.3.8，1819 modules transformed |

这些历史 HTTP 结果发生日期不同，新版本仍需在隔离的 MySQL、Redis、后端和测试邮箱环境重跑。脚本会读取 `.env.local`，写入测试账号与数据，不应指向共享开发或生产资源。M4/M7/M8 使用随机工作目录和本轮随机前缀，退出前只清理本轮账号及关联数据；测试不得通过删除其他客户端的限流键来获得通过。断言对应 `docs/ACCEPTANCE.md`。

2026-12-16 已用临时假客户端对 M4/M7/M8 做隔离模拟，覆盖正常流程、断言失败、清理失败、Redis 删除失败、注册传输失败和并行运行。该模拟只验证脚本控制流与清理范围，不证明真实后端或数据库通过。M8 在本地默认上传目录不存在时会把“被拒文件未落盘”标为环境阻塞，不计为通过。

本轮在不加载真实配置的条件下执行的构建与检查：

```sh
mvn -B -f backend/pom.xml test package
cd frontend && npm run build && npm audit
```

2026-12-16 两端构建通过，前端 `npm audit` 为零命中；Maven 显示没有后端正式测试，构建通过不代表正式测试覆盖。安全检查、临时隔离工具及适用范围记在 `ACCEPTANCE.md`。Vite 提示管理页 JS 包超过 500 kB。

当前仓库未发现 `.github/workflows/`、根目录 `check.sh` 或自动化 CI 配置；不要将其描述为现有检查入口。命令存在但没跑过时写「未执行」，不写「通过」。

## 安卓端构建与验证

当前双端已发布 `2027.1.2`（`versionCode=2027010002`）。请按机器配置填写 SDK 路径。每次修改 Vue 前端后先重建 `frontend/dist`，Gradle 再将产物复制到 APK 的 `assets/web`。版本号格式固定为 `YYYY.季度.序号`，Gradle 会校验 `version.properties` 中的版本名与构建号公式一致。

```sh
export ANDROID_HOME=/path/to/Android/Sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"

npm --prefix frontend ci --no-audit --no-fund
npm --prefix frontend run build
./android/gradlew -p android :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify \
  android/app/build/outputs/apk/debug/app-debug.apk
```

- 2026-12-24 在配置了 Android SDK 的本机环境中，41 项 JVM 单测通过，[lint 报告](../android/app/build/reports/lint-results-debug.html) 为 0 错误、31 警告。生成的 [Debug APK](../android/app/build/outputs/apk/debug/app-debug.apk) 通过签名校验，版本为 `2026.4.1`（构建 `2026040001`），`minSdk 29`、`targetSdk 36`。构建产物由 `.gitignore` 排除。
- 默认 Debug 入口是 `https://hundun.fashion/`。联调时先运行隔离站点，再用它的监听端口覆盖入口。本轮真实网页联调使用 `18090`。
- 主站默认使用包内前端，动态数据走同源服务器。抽屉「刷新主站页面」重新加载当前来源，「切换到在线版」重新从服务器加载整个站点。包内入口缺失时自动走在线版。更新包内前端时先用 `next-version` 提高版本号再重新构建 APK。
- `2027.1.1` 起，左侧抽屉「访问线路」可选公网或两个固定内网门厅。两种内网地址均使用 HTTP，只在可信局域网启用。若内网改网段或主机地址，同步更新安卓 `SitePolicy`、两个 `network_security_config.xml` 和服务端的来源白名单后再验收。包内版的验证见 [安卓开发交接](ANDROID_APP.md) 第 9.7 节。

```sh
./android/gradlew -p android :app:assembleDebug \
  -PHUNDUN_SITE_ORIGIN=http://10.0.2.2:18090/
```

  Android 模拟器通过 `10.0.2.2` 访问宿主机。Debug 仅允许 `localhost`、`127.0.0.1`、`10.0.2.2` 的 HTTP，Release 要求 HTTPS。重新执行无 `-PHUNDUN_SITE_ORIGIN` 的构建命令，即可恢复默认 Debug 入口。
- 发布签名从仓库外读取 `HUNDUN_RELEASE_STORE_FILE`、`HUNDUN_RELEASE_STORE_PASSWORD`、`HUNDUN_RELEASE_KEY_ALIAS`、`HUNDUN_RELEASE_KEY_PASSWORD`。本机私有配置为 `~/.config/hundun/android-release.env`，keystore 为 `~/keystores/hundun-server-release.jks`（别名 `hundun-server`，证书 SHA-256 `9ef4ef23d8929307f588917a8333cbeb474afb67cf7579ed06dca7e72f4bce66`）。2026-12-30 已通过 SSH 将 FMB 的原签名文件存入 WuQiServer 的对应私有目录，权限均为 `0600`。签名文件应备份，禁止入库。

```sh
set -a
. "$HOME/.config/hundun/android-release.env"
set +a
ANDROID_HOME="$HOME/Android/Sdk" ANDROID_SDK_ROOT="$HOME/Android/Sdk" \
  ./android/gradlew -p android :app:assembleRelease \
  -PHUNDUN_SITE_ORIGIN=https://hundun.fashion/
```

  2026-12-24 已用正式密钥完成构建与 `apksigner` 验签；正式图标已替换为网站 Logo。用以下命令复查签名缺失门禁，预期在 `:app:validateReleaseConfig` 以退出码 1 结束。

```sh
env -u HUNDUN_RELEASE_STORE_FILE -u HUNDUN_RELEASE_STORE_PASSWORD \
  -u HUNDUN_RELEASE_KEY_ALIAS -u HUNDUN_RELEASE_KEY_PASSWORD \
  ./android/gradlew -p android :app:assembleRelease \
  -PHUNDUN_SITE_ORIGIN=https://hundun.fashion/
```

- **发版与双端 Release 上传**（2026-12-24 起）。APK 更新读取 GitHub 和 Gitee Releases。`scripts/android-release.mjs` 按季度规则计算下一版本号、校验正式签名 APK、生成 `hundun-update.json`，并向两端 Release 上传同一 APK 与清单，回读公开清单核验。`publish` 需要干净工作树。GitHub 使用已登录的 `gh`，Gitee 读取 `GITEE_TOKEN` 或本机 `git credential`（`gitee.com`）。

```sh
# 1. 仅在开始新版本时执行。续发既定版本时从第 2 步开始
node scripts/android-release.mjs next-version --write

# 2. 重建前端、跑检查并构建正式 Release（需先加载私有签名 env）
npm --prefix frontend run build
set -a
. "$HOME/.config/hundun/android-release.env"
set +a
ANDROID_HOME="$HOME/Android/Sdk" ANDROID_SDK_ROOT="$HOME/Android/Sdk" \
  ./android/gradlew -p android :app:testDebugUnitTest :app:lintDebug
ANDROID_HOME="$HOME/Android/Sdk" ANDROID_SDK_ROOT="$HOME/Android/Sdk" \
  ./android/gradlew -p android :app:assembleRelease \
  -PHUNDUN_SITE_ORIGIN=https://hundun.fashion/

# 3. 校验 APK 签名/版本/包名并生成发布清单
printf '%s\n' '本次更新说明' > /tmp/hundun-release-notes.txt
node scripts/android-release.mjs prepare --notes-file /tmp/hundun-release-notes.txt

# 4. 预览并发布到 GitHub 与 Gitee Release（部分上传失败可加 --resume 补传）
node scripts/android-release.mjs publish --dry-run
node scripts/android-release.mjs publish
```

  `v2026.4.1` 已在双端发布，公开下载的 APK 与 `hundun-update.json` 均与本地产物一致。`android/app/build/releases/2026.4.1/` 保存 APK、清单和 `SHA256SUMS`。再次发版时按季度规则递增版本。旧 `1.1.2` Debug 包与正式签名包的签名不同，首次切换需卸载旧包再安装正式包。[GitHub Release](https://github.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.1) · [Gitee Release](https://gitee.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.1)
- `v2026.4.2` 已沿用原签名发布，产物在 `android/app/build/releases/2026.4.2/`。Android 16 模拟器已从 `2026.4.1` 经 Gitee 完成应用内覆盖升级。一加十二和真实账号回归待验。详见 [安卓开发交接](ANDROID_APP.md) 第 9.6 节。
- `v2027.1.1` 已沿用原签名发布，产物在 `android/app/build/releases/2027.1.1/`。两端公开 APK 和更新清单已核对；本版覆盖升级、内网文件站和 Magpie 的真机验收待做。详见 [安卓开发交接](ANDROID_APP.md) 第 9.7 节。
- `v2027.1.2` 更新优先走 Gitee，继续双端发布。产物在 `android/app/build/releases/2027.1.2/`；两端公开 APK 和清单已回读核对。详见 [安卓开发交接](ANDROID_APP.md) 第 9.8 节。
- 旧后端更新目录与接口（`ANDROID_UPDATE_DIR`、`/api/app/update`、`/api/app/download/{versionCode}`）保留作历史兼容，新客户端不再使用；不要再向该目录发布新版本。
- Android 16 模拟器已从 Gitee 下载并校验 `2026.4.1`，通过系统安装器完成同签名覆盖升级。Android 14/WebView 113 可访问门厅，外站功能需要更新 WebView。真实账号文件站 SSO 与一加十二真机验收仍待执行。验证记录见 [安卓开发交接](ANDROID_APP.md) 第 9 节。

## 迁移 / 数据

- 迁移连续编号，已应用迁移不随意重写；清库不作为正常迁移方式。
- 破坏性变化先准备可验证的备份与恢复方式，并取得覆盖该操作的授权。
- 增量迁移通过仓库脚本执行：

```sh
./scripts/migrate.sh
```

只读查看迁移状态与待执行文件时可使用 `./scripts/migrate.sh --dry-run`。无需实际数据库即可执行 `bash scripts/verify-migrate.sh`，它在临时项目中使用模拟 MySQL 校验只读预览、凭据文件和失败清理；该模拟不能证明真实数据库迁移成功。

发布服务帮助功能前，已有库先用 `./scripts/migrate.sh` 应用 `009_service_help`，新库可由完整 `db/schema.sql` 初始化。前端静态服务须将 `/services/:code/help` 的直达请求回退到 `index.html`，`/api/` 继续转发后端。`deploy/nginx/admin-apps.conf.example` 已示例化 SPA 回退。反向代理若限制请求体，帮助上传路径须允许 2 MiB 文件和 multipart 请求开销。

发布主机监控前，已有库先执行 `./scripts/migrate.sh` 应用 `010_host_monitor`，确认 A6 的 `url` 为 `/admin/host-monitor`、`entry_type` 为 `INTERNAL`。新库导入完整 schema、seed 后会包含 A6。后端主机在 `127.0.0.1:19999` 提供 Netdata，`/admin/host-monitor` 的直达请求回退到 `index.html`，`/api/` 继续转发后端。`/api/admin/host-monitor` 按 A6 授权提供只读指标，验收覆盖匿名 401、未授权与撤权后 403、已授权账号 200 和页面内跳转。Netdata 原面板继续经 `/admin/apps/netdata/v3/` 网关校验管理员身份。若指标接口返回 503，先核对本机 Netdata 与采集端口。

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

> 2026-12-22 晚间：`https://hundun.fashion` 已上线，实际版本、验证证据和回滚方式见文末「2026-12-22 生产上线与主域名切换」。下面 2026-12-17 的检查与清单保留为历史盘点，不代表当前状态。

- 生产构建、原生依赖、持久化目录、重启后数据可读 — [未执行]
- 部署验证以实际运行为准；构建通过不等于已上线。
- Dockerfile / Compose / Nginx 配置：未见于当前仓库，未执行
- 域名 / HTTPS / 代理可信 IP / 安全响应头：未部署、未验收
- 上传目录持久化、数据和素材备份恢复、恢复演练：未完成
- 依赖漏洞复查与全流程生产验收：未完成
- 生产约定：域名 + Nginx 反代（D004）；当前清单只是目标，不是可运行部署步骤。

### 服务入口部署

#### 注册授权和最后登录时间迁移

- 生产和测试站共用库时，先备份 `service_grants`、`identities`、`users`、`schema_migrations`，暂停两个站点的注册与授权写入。执行 `012_registration_service_grants` 和 `013_users_last_login` 后，两个后端一起切到新版本，再恢复写入。迁移 012 补录历史默认允许，保留已有的允许与拒绝，迁移 013 新增可空时间列。
- 对照升级前后的一名管理员和一名普通用户的可见服务，确认被关掉的服务仍不可见。检查旧账号显示「暂无记录」，成功登录后列表和详情显示时间，访问 `/api/me` 和登录失败后时间都保持原值。
- 回滚前暂停注册与授权写入，保留新增的时间列。旧后端会重新读取身份默认范围。若已经启用新授权方式，须先核对关闭项与删除项在旧规则下的行为，再恢复流量。

#### 错题本激活服务

已有库先经 `./scripts/migrate.sh` 应用 `014_software_activation_codes`。给后端配置 `HUNDUN_ACTIVATION_KEY_FILE`，指向进程可读的 RSA-2048 PKCS#8 PEM 私钥文件。容器部署时从仓库外以只读方式挂载文件，再配置容器内路径。私钥文件权限使用 `600`，单独备份。Android 包内嵌对应公钥。

已获部署授权后，用正式域名检查 `GET /api/v1/health` 返回 `ok: true`，再经「后台管理 → 软件激活码」及新 APK 验证首次激活。同设备重试会保留首次激活时间。停用和启用保留原设备绑定，已签证书可继续离线使用。健康接口只检查签发密钥是否加载，数据库和 Redis 用实际激活请求校验。

#### FileBrowser 单点登录

- 当前线上 FileBrowser `v2.63.23` 已停止安全更新。下述配置用于隔离验收。生产启用前须选定有安全更新的文件应用并复验其账号和目录隔离，或先将每个私有目录放在独立实例和文件系统访问边界内。
- 配置默认关闭。`FILE_BROWSER_SSO_ORIGIN` 填现有文件站独立 HTTPS 来源，`FILE_BROWSER_SSO_UPSTREAM` 填私有源站。仅对上线、已授权且地址匹配该来源的 `F2` 服务启用。旧 FileBrowser 实例和数据库保留到正式切换。
- 准备独立 FileBrowser 数据库和文件根，启用 `--auth.method=proxy --auth.header=X-Hundun-File-User --createUserDir --scope=. --lockPassword --disableExec --signup=false --perm.admin=false --perm.execute=false --perm.share=false --followExternalSymlinks=false`。源站仅允许 Hundun 后端和受信 Nginx 访问。代理账号使用固定的 `hundun-<主站用户ID>`，每个账号有独立目录。上线前逐一核实现有 Private 的归属，只挂载到其对应的目录。需要 Group 的账号单独配置挂载。保留相应读写权限和补充组，按账号验证上传与删除。禁用源站的其他代理路由和端口暴露。
- 将 [Nginx 示例](../deploy/nginx/file-browser-sso.conf.example) 中的示例域名和端口改为目标设置。现有 HTTPS 隧道转发到该 Nginx 回环监听，HTTP 在入口跳 HTTPS。主站 Nginx 对 `/api/file-browser-sso/redeem` 和 `/api/file-browser-sso/authorize` 返回 `404`，这两条仅从文件站网关进入后端。文件站域名禁止边缘缓存。若主站部署了 `form-action` CSP，允许向精确的文件站 HTTPS 来源提交表单。
- 主站会话签发 45 秒一次性码，浏览器在新标签用表单提交。文件站返回 30 分钟的 `Secure`、`HttpOnly`、host-only 会话 Cookie。Nginx 每次核验服务授权和发起兑换的主站会话，再覆盖 FileBrowser 的身份和令牌请求头。关联的主站会话退出、账号封禁、删除或关闭服务会使文件站会话失效；其他设备登录不会影响它。
- 若主站另有内网 HTTP 入口，可在 `APP_ADDITIONAL_ORIGINS` 中填写逗号分隔的精确来源（如 `http://192.168.0.119:5578`）。一次性码兑换按 `APP_ORIGIN` 与这些来源的白名单校验 `Origin`。额外来源在文件站落地后由浏览器刷新到首页，使跨站跳转在文件站域名下发送 `SameSite=Strict` Cookie。验收时从内网首页点击文件站卡片，确认新标签打开首页且目录接口返回 200。未列入的来源继续返回 403。
- 内网独立文件站网关：当 `FILE_BROWSER_SSO_LAN_ORIGINS` 配置了内网文件站来源（如 `http://192.168.0.119:5579,http://192.168.0.120:5579`）且服务配置了 `lan_url` 时，内网请求 `GET /api/services/F2/entry` 返回内网 `url`、`fileBrowserSso=true` 与 `lanMode=true`，`POST /api/services/F2/launch` 返回内网文件站 `/_hundun/sso` 地址。内网网关需传 `X-Hundun-Lan-Gateway: 1`（经文件站 Host），兑换后下发非 `Secure` 的 `HUNDUN_FILES_LAN` Cookie，后续访问只留在内网地址，不跳转 `files.hundun.fashion`。一次性码绑定 `lan`/`pub` 来源，不能跨网关混用。
- 外部服务 `lan_url`：外部服务可选配置内网地址（`scripts/migrations/015_service_lan_urls.sql`），仅在内网来源（`APP_ADDITIONAL_ORIGINS` 中的 HTTP 来源）请求时优先返回；管理端「服务管理」支持填写与清空。
- Magpie（A7）网关 SSO：公网 `url` 配为 `https://magpie.hundun.fashion/` 时，`entry` 返回 `magpieSso=true`，前端通过 `POST /api/services/A7/magpie-launch` 换取一次性码并提交到网关 `/_hundun/sso`（后端 `app.magpie-sso.origin` / `MAGPIE_SSO_ORIGIN`）。网关 Nginx 监听 `127.0.0.1:8093`，`auth_request` 调 `/api/magpie-sso/authorize` 校验 `HUNDUN_MAGPIE` Cookie 与 A7 权限，通过后向上游 `127.0.0.1:3426` 注入服务端鉴权 Cookie。内网模式下 Magpie 直接使用 `lan_url` 新标签打开。
- 候选验收包含匿名请求、未授权用户、两名获授权用户、一次性码重放、私人目录隔离、写入和删除、主站登出。文件站现有用户全部验证后再切 HTTPS 路由。回滚时恢复隧道原上游与 `F2` 原地址，移除两项 SSO 环境变量并恢复旧前后端发布；保留两边数据库和文件，单独核对切换期间的新文件。

#### 历史服务入口盘点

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

### 2026-12-22 生产上线与主域名切换

**生效入口**

- `https://hundun.fashion/` 由服务器 `127.0.0.1:5578` 的 Nginx 提供静态资源，并把 `/api`、`/uploads` 与 Netdata 管理入口转发到 `127.0.0.1:5758` 后端。
- `https://www.hundun.fashion/` 返回 `308` 到 `https://hundun.fashion/`，保留路径和查询参数。
- `https://dev.hundun.fashion/` 保留旧发布（`40638f5`，端口 5577/5757）作为回滚入口；Kuma、文件站和 `8080` 施工页均保留原服务。

**部署版本与数据**

- 生产目录在服务器 `~/.local/share/hundun-prod-site`，Compose 项目名 `hundun-prod-site`，发布标识 `20261222-40638f5-38254f72`。
- 该发布由本地 Git `40638f5c39564fbc5ce2251e699deb049cb9961b` 加未提交的手机适配与安卓更新接口改动构建（工作树快照）；源快照 SHA-256 为 `38254f720b372c37bbb0849b368fd4096e2615a5d02d55e41428a837553172a5`，`backend.jar` SHA-256 为 `ae3de6ea3b45f583ea26fd858809e6a95af3249a0c855b5353c105dbf6a648d1`。发布目录内 `SHA256SUMS` 校验通过。这些改动尚未提交进 Git。
- 生产实例沿用原 MySQL、Redis、JWT 密钥和邮件配置，服务器本地 `.env` 与 `app.env` 权限为 `600`；设置 `APP_ORIGIN=https://hundun.fashion`，未执行数据库迁移。Dev 与生产仍共用同一数据库和 Redis，账号与已有内容立即可见。
- 原 `uploads` 已复制到生产目录并核对内容（复制时 1 个文件）；上线后生产与 Dev 的上传目录彼此独立。若从生产回滚到 Dev 且期间有新上传，需先把生产 `uploads` 增量同步回 Dev，再对外回退。
- 生产 `android-releases` 挂载到后端 `/app/android-releases:ro`，目前为空；`GET /api/app/update` 返回 `{"code":0,"message":"ok","data":null}`。正式发布 APK 尚未写入，后续按 `docs/ANDROID_APP.md` 的发布门禁与 `docs/RUNBOOK.md`「安卓端构建与验证」完成清单/APK 原子发布。
- Nginx 规则从 Dev 迁移，保留 SPA 深链回退、`/api`、`/uploads`、Netdata 管理登录门禁、HSTS 与 `nosniff`；`www` 主机由单独 server 块归正到主域名。

**实测结果（2026-12-22）**

- 构建与测试：前端 Vite 7.3.8 构建 1819 modules；后端 `mvn verify` 16 项测试全部通过（4 项鉴权公开路径、7 项更新服务、5 项更新控制器）。
- 切流前隔离验证：主域名 Host 下 `/`、SPA 深链、JS/视频资源、健康检查、公开更新接口、`/api/about`、`/api/posts`、原上传文件均 `200`；`/api/me`、`/api/admin/host-monitor` 匿名 `401`；缺失版本下载 `404`；非法版本、非 GET 更新接口与 `POST` 被拒；Netdata 匿名请求 `302` 到 `/login?redirect=/admin/apps/netdata/v3/`；未知 Host `421`；`www` 与 HTTP 均 `308` 归正到主域名。
- 公网验证：`https://hundun.fashion/`、`/login`、`/write`、`/admin/host-monitor`、新 JS/视频资源、`/api/health`、`/api/app/update`、`/api/about`、`/api/posts`、原上传文件均 `200`；`/api/me` 匿名 `401`；下载缺失版本 `404`；前导零版本与 `POST` 更新接口 `401`；Netdata 门禁 `302`；`www` 返回 `308` 到 `https://hundun.fashion/`。
- 回归：`https://dev.hundun.fashion/api/health` 与首页 `200`，旧站更新接口仍为 `401`；`https://kuma.hundun.fashion/` 返回 `302`，`https://files.hundun.fashion/` 返回 `200`；TLS 正常。
- 运行状态：`hundun-prod-site-backend-1`、`hundun-prod-site-frontend-1` 运行中，后端日志无错误；`cloudflared.service` 与 `hundun-testsite.service` 为 active；Dev 两个容器仍在运行。
- 未验证项：本次未使用真实用户账号完成登录后的业务回归，也未进行一加十二真机与正式签名 APK 分发。隔离与公网探测不等同于这两项验收。

**Tunnel 修改与回滚**

- 本次只把 `/etc/cloudflared/config.yml` 中 `hundun.fashion` 和 `www.hundun.fashion` 的 service 从 `http://127.0.0.1:8080` 改为 `http://127.0.0.1:5578`；Dev、Kuma、文件站及默认 404 规则未改。候选文件保存在 `~/.local/share/hundun-prod-site/cloudflared-config.candidate.yml`，使用 `cloudflared tunnel ingress validate` 验证通过。
- 修改前备份在 `/etc/cloudflared/config.yml.before-hundun-cutover-20261222`（root `600`）。重启 `cloudflared.service` 后确认新主进程为 `3353123`、服务 active 且公网复验通过。
- 回滚必须由具备服务器运维授权的人执行（以下命令通过既有 Docker 权限完成宿主配置恢复，能力等价 root，不应在未授权环境执行）：

```sh
docker run --rm --entrypoint sh -v /etc/cloudflared:/etc/cloudflared \
  eclipse-temurin:17-jdk-jammy -c \
  'install -o root -g root -m 644 /etc/cloudflared/config.yml.before-hundun-cutover-20261222 /etc/cloudflared/config.yml'
docker run --rm --privileged --pid=host --entrypoint /usr/bin/nsenter \
  eclipse-temurin:17-jdk-jammy -t 1 -m -u -i -n -p -- \
  /usr/bin/systemctl restart cloudflared.service
```

- 若回滚前生产有新上传，在切换前执行 `rsync -a ~/.local/share/hundun-prod-site/uploads/ ~/.local/share/hundun-dev-site/uploads/`，保留数据库共享带来的账号与内容变化。回滚后主域名与 `www` 回到 `8080` 施工页，旧门厅仍在 `dev.hundun.fashion`，主域名更新 API 暂时不可用。确认回滚完成后，可在生产目录执行 `docker compose down` 停掉生产容器（保留发布目录、上传与配置）；这不是删除数据操作，但仍应确认没有流量后再执行。
