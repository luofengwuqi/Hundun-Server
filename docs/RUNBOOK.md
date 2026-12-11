# 运行说明

版本：v0.2
更新日期：2026-12-04
适用基准：AGENTS.md v0.1、提交手册 v0.1
状态：开发环境命令已跑通（2026-12-04，单机验证）；CI / 部署仍为待确认
本文维护：**真实存在、跑得通**的命令与环境边界。
本文不维护：规划中的命令、目标描述、产品范围（见 `PROJECT_PLAN.md`）。
规划态声明：本文只记录已实际跑通的命令；未填写的入口不代表工具链已建立。

> [!WARNING]
> 工程初始化前不要在这里写命令。一条不存在的 `pnpm test` 会被编码助手反复尝试，
> 比没有命令更浪费时间。命令跑通后再补，并注明实际结果与环境。
> `AGENTS.md` 不维护第二份命令表，只写「以实际脚本为准」并指向本文件。

## 工具链与配置

| 项 | 版本 / 取值 | 依据 |
| --- | --- | --- |
| 运行时（后端） | OpenJDK 17.0.20 | 已跑通 |
| 构建工具（后端） | Maven 3.9.12 | 已跑通 |
| 运行时（前端） | Node.js 22 + npm | 已跑通；锁文件为 `package-lock.json`，pnpm 未确认，见下 |
| 前端框架 | Vue 3.5 + Vite 7 + Vue Router 4 + Pinia 3 | 已跑通 |
| 数据库 | MySQL 8.4（本机 127.0.0.1:3306） | 已跑通 |
| 系统依赖 | Redis（本机 127.0.0.1:6379） | 已连通；pom 已引入 spring-data-redis |

配置样例见 `.env.example`。开发与测试环境使用隔离数据库；测试账号不得拥有开发或生产库的写权限。
真实配置、凭据、数据库与用户素材不进入 Git、日志或截图。

**本地配置**：把 `.env.example` 复制为根目录 `.env.local` 并填入真实值（已被 `.gitignore` 忽略，
权限建议 600）。后端启动前须先加载：`set -a && . ./.env.local && set +a`。
必填项：`DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` / `APP_ORIGIN` / `JWT_SECRET`（≥32 字节）。

## 启动

```sh
# 前端（端口 5577；/api 代理到后端 5757）
# 注：前端只有两条路由——`/`（门厅，需登录）与 `/login`；其余路径重定向到 `/`
cd frontend && npm install && npm run dev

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
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m3.sh` | M3 注册/登录/会话/验证码/限流实测 | 已通过（2026-12-04，PASS=36 FAIL=0，见下） |
| `BASE=http://127.0.0.1:5757 ./scripts/verify-m4.sh` | M4 服务可见性与 D018 entry 接口实测 | 已通过（2026-12-04，PASS=25 FAIL=0） |

两个 `verify-*.sh` 都需要能读 `.env.local`（用它连 MySQL / Redis 建测试数据与验证码），
会在 `hundun_server` 库里写入并清理自己的 `m3test%` / `m4test%` 用户与邀请码，也会清 `rl:login:*` 限流计数；
跑之前确认连的是开发库。断言逐条对应 `docs/ACCEPTANCE.md`：M3 → A07–A09、A12–A16；M4 → A01、A10、A11 与 A03 的相邻能力。

以 CI 配置（`.github/workflows/`）为权威检查清单；项目根目录的 `check.sh` 与它保持一致，
不产生两套真相。命令存在但没跑过时写「未执行」，不写「通过」。

## 迁移 / 数据

- 迁移连续编号，已应用迁移不随意重写；清库不作为正常迁移方式。
- 破坏性变化先准备可验证的备份与恢复方式，并取得覆盖该操作的授权。
- 表结构与初始数据（已跑通）：

```sh
mysql -h127.0.0.1 -P3306 -u"$DB_USER" -p"$DB_PASSWORD" "$DB_NAME" \
  < backend/src/main/resources/db/schema.sql
mysql -h127.0.0.1 -P3306 -u"$DB_USER" -p"$DB_PASSWORD" "$DB_NAME" \
  < backend/src/main/resources/db/seed.sql
```

实际结果：6 张表（users / identities / invite_codes / invite_uses / services / service_grants）
与 7 条服务种子数据（A1、A2、S1、O1、O2、F1、F2）导入成功。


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

真实投递时把 `MAIL_SMTP_HOST/PORT/USERNAME/AUTH_CODE` 指向邮寄服务，`MAIL_SMTP_AUTH`、`MAIL_SMTP_STARTTLS` 保持默认 `true`。

**官方发件邮箱（2026-12-11 起）**：`HundunLab@qq.com`，站点所有外发邮件都从它出，代码里只有 `MailService` 一个出口。
QQ 邮箱的配置是 465 + **SSL**，不是 587 STARTTLS：

```
MAIL_SMTP_HOST=smtp.qq.com
MAIL_SMTP_PORT=465
MAIL_SMTP_SSL=true
MAIL_SMTP_STARTTLS=false
MAIL_USERNAME=HundunLab@qq.com
MAIL_AUTH_CODE=QQ邮箱设置→账户→POP3/SMTP服务 生成的「授权码」（不是登录密码）
MAIL_ENABLED=true
```
验证码存在 Redis `email:code:{email}`，TTL 5 分钟，校验通过即删除。

## 部署

- 生产构建、原生依赖、持久化目录、重启后数据可读 — [未执行]
- 部署验证以实际运行为准；构建通过不等于已上线。
- [待确认：部署入口与限制]
- 生产约定：域名 + Nginx 反代（D004）；配置经环境变量注入，缺失必填项启动失败。
