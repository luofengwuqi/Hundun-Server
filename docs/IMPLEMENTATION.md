# 实施规格（给编码助手）

版本：v0.3
更新日期：2026-12-24
适用基准：开发书 v0.2、决策台账 v0.2、AGENTS.md v0.1（原设计规范已于 2026-12-09 作废，见 D019）
状态：实现期；本文件区分产品约定、代码现状与未决差异。实际代码及迁移脚本为实现事实，产品行为冲突须回到 `DECISIONS.md` 裁决。
本文维护：技术栈、现行数据结构入口、API 契约、鉴权与会话行为、前端路由现状、实现进度。
本文不维护：产品范围与验收定义（`PROJECT_PLAN.md`）、决策推理（`DECISIONS.md`）、逐项验收证据（`ACCEPTANCE.md`）、真实命令（`RUNBOOK.md`）。
规划态声明：列出代码现状不等于产品已验收或部署；数据库结构以 `schema.sql` 和增量迁移为准。

> 交接对象：Claude / 其他编码助手。先读根 `AGENTS.md` 与 `docs/DECISIONS.md` 头部状态行，再按本文施工。
> 范围边界：壳子核心范围为 F01 注册登录、F02 服务可见性、F03 访问控制、F04 跳转接入与 A2 用户管理；当前仓库还包含 F06 相关实现。F1 具体业务、F2 实现、O1/O2 不在当前壳子范围；后续执行仍须符合根 `AGENTS.md` 的授权边界。

## 1. 技术栈与版本

| 层 | 选型 | 版本 | 说明 |
| --- | --- | --- | --- |
| 后端 | Java + Spring Boot | 17 / 3.5.16 | 使用 `spring-security-crypto` 的 BCrypt；API 会话鉴权为项目 Filter；安全补丁覆盖版本见 `pom.xml` |
| 持久层 | MyBatis-Plus | 3.5.12 | MySQL Connector/J 由 Spring Boot BOM 管理 |
| 数据库 | MySQL | 开发记录为 8.4 | 库名 `hundun_server`；生产兼容版本尚未验收 |
| 缓存 | Redis | 运行版本未记录 | 会话、验证码、限流计数 |
| 前端 | Vue + Vite | 3.5 / 7 | Composition API，JavaScript |
| 状态/路由 | Pinia / Vue Router | 3 / 4 | |
| 安卓壳 | Kotlin + Android WebView | Kotlin 2.2.20 / AGP 8.13.2 / Gradle 8.14.3 | 应用 ID `com.hundun.server.android`；`minSdk 29`、`compileSdk/targetSdk 36`；包内前端、文件站 SSO 桥接、GitHub/Gitee Release 更新与季度版本号；规格与验证见 `ANDROID_APP.md` |
| 包管理 | Maven / npm | — | 前端使用 `package-lock.json`，不是 pnpm |
| 端口 | 后端 5757 / 前端 5577 | — | 与设计一致 |

## 2. 目录结构（当前实现）

```text
HundunServer/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/hundun/server/
│       │   │   ├── common/     # 统一响应、异常、工具、配置
│       │   │   ├── auth/       # 注册、登录、验证码、会话 Filter
│       │   │   ├── user/       # 用户与身份
│       │   │   ├── service/    # 服务目录与可见性
│       │   │   ├── post/       # F06 公告 / 碎碎念 / 日志
│       │   │   ├── about/      # 关于页读取与管理接口、数据模型
│       │   │   ├── appupdate/  # 安卓端公开更新查询与 APK 下载
│       │   │   └── admin/      # 用户管理、邀请码、服务、内容、上传
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/         # schema.sql、seed.sql、旧迁移脚本
│       └── test/java/com/hundun/server/ # 后端测试（appupdate、auth）
├── android/                    # Kotlin + WebView 安卓壳工程与测试
├── frontend/
│   ├── package.json
│   └── src/                    # Vue 应用（门厅、登录注册、A2 管理端）
├── scripts/
│   ├── migrate.sh
│   └── migrations/             # 增量迁移
├── docs/
└── README.md
```

## 3. 数据库

**DDL 与迁移事实源**：新库基线为 `backend/src/main/resources/db/schema.sql`，初始服务数据在 `backend/src/main/resources/db/seed.sql`，已有库增量变更由 `scripts/migrate.sh` 按序应用 `scripts/migrations/*.sql`。`backend/src/main/resources/db/migrate-phone.sql` 是早期手工迁移说明，不是当前迁移入口。不要把本节的概括当成可执行 DDL。

| 数据域 | 当前表 | 说明 |
| --- | --- | --- |
| 用户与身份 | `users`、`identities` | `users` 有可选 `phone` 和 `last_login_at` 字段；多身份存于关联表 |
| 邀请 | `invite_codes`、`invite_uses` | 记录邀请码预设身份与使用 |
| 服务授权 | `services`、`service_grants` | `visible_identities` 定义注册时发放范围，`service_grants` 记录逐账号的 allow/deny |
| 服务帮助 | `service_help` | `service_id` 为主键，每项服务至多一份 HTML 和一个显示开关。`009_service_help.sql` 为已有库建表 |
| 内容 | `posts`、`post_images` | 公告 / 碎碎念 / 日志共表；碎碎念配图按顺序关联到 `post_images` |
| 管理审计 | `admin_logs` | 管理操作记录 |
| 关于页 | `about_honors`、`about_works`、`about_socials` | 由 `003_about_content.sql` 增量迁移创建；与“关于页静态内容”的既有决策存在差异，待产品裁决 |
| 迁移记录 | `schema_migrations` | 由迁移脚本维护已执行版本 |

目前 Schema 未声明表间外键；关系完整性主要由业务代码维护。新库基线与历史增量迁移的兼容关系应在实际目标数据库上验证。

验证码不建表，存 Redis：`email:code:{email}` → 6 位码，TTL 5 分钟。Java 侧以 `MessageDigest.isEqual` 比较，随后 Lua 原子比较当前存储值并删除，避免并发重复消费或删除新发验证码；兼容现有六位码值。

## 3.5 服务初始数据（seed）

| code | 分类 | 名称 | 入口类型 | `url` | 初始状态 |
| --- | --- | --- | --- | --- | --- |
| A1 | A | Hermes | EXTERNAL | 占位 | preparing |
| A2 | A | 后台管理 | INTERNAL | `/admin` | online |
| A3 | A | 写点什么 | INTERNAL | `/write` | online |
| A6 | A | 主机监控 | INTERNAL | `/admin/host-monitor` | online |
| S1 | S | Uptime Kuma | EXTERNAL | 占位 | preparing |
| O1 | O | HundunLab | EXTERNAL | 占位 | preparing |
| O2 | O | 博客 | EXTERNAL | 占位 | preparing |
| F1 | F | 大肥鱼 | EXTERNAL | 占位 | preparing |
| F2 | F | 文件存档 | EXTERNAL | 占位 | preparing |

- `INTERNAL` 由 Vue Router 在本站打开；当前允许 `/`、`/admin`、`/write`、`/admin/host-monitor`，管理员路由仅供 A 类服务使用。新增站内落点时同步更新前端路由标记和后端校验。
- `EXTERNAL` 使用浏览器可达的绝对 `http(s)` URL，在新标签打开。真实地址通过管理工作台保存到对应环境的数据库，仓库仅存占位。`.invalid` 入口须在填写真实地址后再上线。
- 新增时默认筹备中，管理员也可直接选上线。分类和服务编码在创建后固定。服务可在编辑中下线，A2 保留管理入口。
- `008_service_entries` 回填旧记录的入口类型和内置图标。原有有效外部地址和按用户授权保留，仍使用占位地址的在线条目转为筹备中。
- A2 与其他 A 类一样仅 Admin 可见；点击进入站内 `/admin` 页。
- A3 与其他 A 类一样仅 Admin 可见；点击进入站内 `/write` 发布 `THOUGHT`，正文写入 `posts`，最多 9 张配图关联到 `post_images`。
- A6 由 `010_host_monitor.sql` 幂等加入，保留原独立应用 `A5` 不变；仅 Admin 可见并进入站内 `/admin/host-monitor`。后端只读访问固定回环地址的 Netdata，数据接口为 `GET /api/admin/host-monitor`（需 ADMIN，统一响应、`Cache-Control: no-store`，采集失败返回 503）；不接收前端传入的目标地址或图表名。指标包括 CPU、I/O 等待、可用内存、Swap、根分区容量、磁盘读写、网络收发、系统负载和运行时长；根分区与 NAS 分开，缺失图表不补零。

## 4. API 契约

统一响应：`{ "code": 0, "message": "ok", "data": ... }`；错误用标准 HTTP 状态（401/403/404/409/429），不用「HTTP 200 + 业务码」双语义。

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/health` | 公开 | 健康检查 |
| GET | `/api/capabilities` | 公开 | 返回 `smtp` 能力状态 |
| GET | `/api/app/update` | 公开（仅 GET；旧版兼容） | 保留旧同域更新清单响应；`2026.4.1` 起新 APK 不再调用 |
| GET | `/api/app/download/{versionCode}` | 公开（仅 GET；旧版兼容） | 保留旧按整数版本下载 APK 行为；新 APK 改由 GitHub/Gitee Release 下载 |
| POST | `/api/auth/register` | 公开 | `{username,email,password,inviteCode?}` → `{token,user}` |
| POST | `/api/auth/login/username` | 公开 | `{username,password}` → `{token,user}` |
| POST | `/api/auth/login/phone` | 公开 | `{phone,password}` → `{token,user}`；手机号登录已实现，但不是已确认的一期登录产品规则 |
| POST | `/api/auth/login/email` | 公开 | `{email,password}` → `{token,user}` |
| POST | `/api/auth/email-code/send` | 公开 | `{email}`；SMTP 未开返回 503「暂未开启」 |
| POST | `/api/auth/login/email-code` | 公开 | `{email,code}` → `{token,user}` |
| POST | `/api/auth/logout` | 登录 | 仅吊销当前票据对应的会话 |
| GET | `/api/me` | 登录 | `{id,username,email,identities:[]}` |
| GET | `/api/services` | 登录 | 按可见性返回服务列表，`hasHelp` 表示是否提供帮助页 |
| GET | `/api/services/{code}/entry` | 登录 | 可用 → 200 `{code,url,entryType}`；无权 → 403；下线或不存在 → 404；筹备中或配置无效 → 409（D018、D027） |
| GET | `/api/services/{code}/help` | 登录 | 复核服务可见性，返回 `{name,html}`。服务不可见返回 403，服务下线、不存在或帮助关闭、未配置时返回 404 |
| GET | `/api/about` | 公开（当前实现） | 返回关于页可见内容；动态读取数据库，与 D022 “静态”描述不一致，待裁决 |
| GET | `/api/posts` | 公开（D024 历史依据） | `type` 可选 ANNOUNCEMENT、THOUGHT、LOG，`limit=20`；只返回 `published`；结果含 `imageUrls`；公告优先置顶，其余按发布时间倒序；未传 `type` 时三类分别返回 |
| GET | `/api/posts/{id}` | 公开（D024 历史依据） | 单条已发布内容，含 `imageUrls`；非 `published` 返回 404。公告、碎碎念、日志均开放匿名读取 |
| GET | `/api/admin/users` | ADMIN | `?page&size&keyword` |
| GET | `/api/admin/users/{id}` | ADMIN | 用户资料、状态、最后登录时间、个人服务授权与服务级限制 |
| PATCH | `/api/admin/users/{id}/profile` | ADMIN | `{username,email,phone,password?}` 保存登录资料。空手机号清除，省略密码保留原值。返回是否有变更，变更后吊销旧会话 |
| PATCH | `/api/admin/users/{id}/status` | ADMIN | `{enabled: false}` 封禁，`true` 解封。旧会话被吊销，不能封禁自身 |
| DELETE | `/api/admin/users/{id}` | ADMIN | 删除账号、身份与服务覆盖并吊销会话，保留历史内容、邀请码用量和操作日志。不能删除自身 |
| PATCH | `/api/admin/users/{id}/identities` | ADMIN | `{identities:["FRIEND"]}` 覆盖式设置 |
| PATCH | `/api/admin/users/{id}/services` | ADMIN | `{serviceId, allow}` 个人覆盖 |
| DELETE | `/api/admin/users/{id}/services/{serviceId}` | ADMIN | 清除单项个人授权，受保护服务继续遵循管理员权限 |
| GET | `/api/admin/services` | ADMIN | 服务目录管理列表 |
| POST | `/api/admin/services` | ADMIN | `{category,name,description?,entryType,url,icon?,visibleIdentities?,status?,sortOrder?}`。旧客户端省略 `entryType` 时按地址补全 |
| PATCH | `/api/admin/services/{id}` | ADMIN | 更新名称、描述、类型、地址、图标、可见范围、状态和排序。省略字段保持当前值，改类型且目标不兼容时同时提交新地址 |
| GET | `/api/admin/service-help` | ADMIN | 列出所有服务的 `serviceId`、`code`、名称、状态、帮助开关和文件名 |
| PUT | `/api/admin/service-help/{id}` | ADMIN | multipart `enabled`、可选 `file`。上传即替换该服务的文档，省略 `file` 时使用已保存的文档 |
| GET | `/api/admin/host-monitor` | ADMIN | 固定读取本机 Netdata 的 CPU、内存、根分区、磁盘 I/O、网络、负载、Swap 与运行时长；返回原始采样值及时间戳，单次采集 3 秒超时、缓存 5 秒，失败 503，不缓存响应 |
| POST | `/api/admin/invite-codes` | ADMIN | `{presetIdentities,maxUses,expiresAt}` |
| GET | `/api/admin/invite-codes` | ADMIN | 分页邀请码列表及使用情况 |
| DELETE | `/api/admin/invite-codes/{id}` | ADMIN | 删除邀请码并记录 `INVITE_DELETE`；码不存在时返回 404。删除后立即失效，保留已注册账号、身份和历史使用记录 |
| GET | `/api/admin/logs` | ADMIN | 分页管理审计记录 |
| GET | `/api/admin/posts` | ADMIN | `?type&status&page&size`；含草稿 |
| POST | `/api/admin/posts` | ADMIN | `{type,title?,content,coverUrl?,imageUrls?,pinned?,status?,publishedAt?}`；碎碎念可纯图片发布，最多 9 张 |
| PATCH | `/api/admin/posts/{id}` | ADMIN | 局部更新，字段同上；`type` 不可改 |
| DELETE | `/api/admin/posts/{id}` | ADMIN | 硬删帖子及其 `post_images` 关联；不删除磁盘上的上传文件（D023） |
| POST | `/api/admin/uploads` | ADMIN | multipart `file` → `{url}`；≤5MB；jpg/png/webp |
| GET | `/api/admin/about/{kind}` | ADMIN | 列出指定关于内容类型 |
| POST | `/api/admin/about/{kind}` | ADMIN | 新建指定关于内容类型 |
| PUT | `/api/admin/about/{kind}/{id}` | ADMIN | 更新指定记录；当前实现仅更新非空字段 |
| PATCH | `/api/admin/about/{kind}/{id}` | ADMIN | 当前 DTO 用于调整排序与显示状态 |
| DELETE | `/api/admin/about/{kind}/{id}` | ADMIN | 删除指定记录 |

旧安卓更新接口只对 `GET /api/app/update` 与 `GET /api/app/download/{1..2147483647}` 精确放行，其他方法、路径、带前导零或非法版本号不进入公开白名单（未登录时由 `AuthFilter` 返回 401；已登录后由控制器按 404 处理）。`ANDROID_UPDATE_DIR` 默认 `./data/android-releases`，目录内为 `latest.json` 与 `hundun-server-<versionCode>.apk`；`latest.json` 不写 `apkUrl`，由后端生成，文件缺失/大小或哈希不符/符号链接返回 503。该能力保留作旧安装兼容，新客户端改用 `https://github.com/luofengwuqi/Hundun-Server/releases` 与 `https://gitee.com/luofengwuqi/Hundun-Server/releases`；每个正式 Release 同时附 `hundun-server-<versionName>.apk` 与 `hundun-update.json`，版本规则为 `YYYY.季度.序号`，`versionCode = 年*1000000 + 季度*10000 + 序号`，客户端校验包内 schema、哈希、大小、包名、版本与签名，下载仅允许双端受信 HTTPS 域和有限重定向。

F06 字段校验：`type` 必须在枚举内；公告与日志缺 `title` → 400；碎碎念带 `title` → 400（不接受空标题的"隐形公告"），正文可为空但必须附图；碎碎念最多 9 张图；
`pinned=1` 只对公告生效，其余类型写入即 400，避免出现散落在别处的置顶。

公告、碎碎念和日志的正文可粘贴 Markdown 源码，沿用 `content` 字段保存。门厅第四屏渲染标题、列表、引用、链接、图片、代码块和表格。行内 `<small>注记</small>` 显示为辅助文字，其余 HTML 标签显示为原文。长文折叠时从解析后的文字生成摘要，展开后显示文档结构。

上传约定（D023）：单文件 ≤ `UPLOAD_MAX_MB`（默认 5）；仅 `image/jpeg`、`image/png`、`image/webp`；
落盘路径 `{UPLOAD_DIR}/{yyyy}/{MM}/{uuid}.{ext}`；对外地址 `{UPLOAD_PUBLIC_PREFIX}/{yyyy}/{MM}/{uuid}.{ext}`，
默认前缀 `/uploads`；不使用原文件名。校验实际解码格式与声明 MIME 一致后重编码，去除元数据及尾随载荷；JPEG 输出 JPEG，PNG / WebP 输出 PNG，动画 WebP 保存首帧静态图。宽、高各不超过 8192，总像素不超过 1600 万；原始流与重编码结果均受大小上限约束。临时文件写完后原子发布，失败时清理。格式伪装 / 损坏返回 400，大小 / 像素超限返回 413，不支持类型返回 415。

服务帮助（D028）支持不超过 2 MiB 的 UTF-8 `.html` 或 `.htm` 文件。启用时必须有已保存或随请求上传的文档。关闭时保留文件，同时隐藏第二屏问号并关闭直达读取。筹备中的服务继续使用与列表相同的可见规则。HTML 文档跟随帮助 API 的统一 JSON 响应按需读取，列表只传帮助状态。阅读页用沙盒框架隔离静态 HTML，可展示内联样式、嵌入图片和页内锚点。脚本、表单、外链及外部资源停用。配置写入与 `SERVICE_HELP_UPDATE` 审计记录在同一事务。

限流：密码 / 验证码登录 10 次/60 秒（IP + 账号），验证码发送 3 次/60 秒（IP + 邮箱），注册 5 次/IP/60 秒及 3 次/邮箱/小时。注册阈值为本轮安全修复选定的默认值。Redis Lua 原子递增并设置窗口 TTL，同时修复历史无 TTL 计数键。发码限流在账号查询之前执行，未注册邮箱返回相同成功响应且不发信；注册重复账号使用统一冲突提示。同步 SMTP 投递仍可能造成响应时长差异。

URL 字段统一允许单斜杠开头的站内路径和有效 `http(s)` 地址，拒绝协议相对地址、其他协议、凭据、反斜杠及控制字符。posts 标题上限 128、封面和图片 URL 上限 512，由 DTO 限长；服务层校验类型、标题语义、URL 与图片集合。正文在服务层按 UTF-8 编码限制为 65535 字节，与 MySQL `TEXT` 一致。

## 5. 鉴权与会话

1. 登录成功签发 JWT，载荷含 `id`、用户名 `sub` 与独立的随机 `jti`。绝对期限由 `JWT_EXPIRATION_HOURS` 配置，默认 720 小时（30 天）。已签发票据按自己的 `exp` 到期，重新登录后按新配置签发。`jti` 区分同一秒内的重复登录，验签兼容历史无 `jti` 票据。
2. Redis `sessions:<用户 ID>` 按 JWT 摘要分别保存每次登录的票据与空闲截止时间。空闲期限由 `SESSION_IDLE_MINUTES` 配置，默认 10080 分钟（7 天）。受保护请求以 Lua 原子比对并只续期本次请求的票据。手机、电脑等设备可同时登录，互不挤下线；JWT 或空闲期限任一先到期即结束对应会话。部署前已有的 `token:<用户 ID>` 旧票据仍按原规则验证，直至到期或撤销。
3. 请求进入 Filter：取 `Authorization: Bearer <token>` → 验签 → 比对 Redis → 查库确认用户存在且未禁用 → 身份实时查库写入 ThreadLocal。
4. 普通登出仅吊销当前会话；修改登录资料（含密码）、禁用、删号仍立即吊销该账号的所有会话，包括部署前的旧票据。
5. 当前 Filter 在 Redis / 会话校验异常时拒绝所有受保护 API 请求；健康检查、能力查询、认证接口、公开关于页以及公开帖子读取不要求会话。Redis 不可用行为仍须纳入上线验收。
6. `/admin` 复用主站会话。`/admin/apps` 的网关 Cookie 对应独立的 Redis 绑定，空闲期限由 `ADMIN_APP_SESSION_IDLE_MINUTES` 配置，默认 30 分钟。管理应用、FileBrowser 和 Magpie 网关分别核验发起授权的那份主站票据与实时权限；其他设备登录不影响已有网关会话。

## 6. 身份与可见性

注册预设对应初始服务分类：

| 身份 | 默认分类 |
| --- | --- |
| ADMIN | A, S, O, F |
| FRIEND | F |
| ENGINEER | S |
| GUEST | O |

注册时按 `visibleIdentities` 或分类默认规则写入初始授权。管理员可以为任意登录账号开通 A 类独立服务、A3「写点什么」和 A6「主机监控」，也可以撤销授予的权限。后台管理和 `/admin/apps` 原始管理面板由服务端继续检查管理员身份。A3 的发布和配图接口分别为 `POST /api/write/posts` 和 `POST /api/write/uploads`。下线条目从清单隐藏，重新上线后继续使用原授权。清单和入口复核使用同一规则。

注册自动登录或显式登录签发主站会话时更新 `last_login_at`。启用前的账号首次成功登录后才出现记录，刷新或验证会话不更新时间。后台用户列表和详情均显示数据库会话时区（Asia/Shanghai）的时间。

## 7. 注册与邀请码

1. 注册校验：用户名 1–32、邮箱格式、密码 6–20。
2. 未填邀请码 → 写入 `GUEST`。
3. 填邀请码 → 校验存在、未过期、`used_count < max_uses` → 按 `preset_identities` 写入身份 → `used_count+1`、写 `invite_uses`。
4. 邀请码无效/过期/用尽 → 409 并提示；用户可改为无码注册（GUEST）。
5. 当前邀请码创建 API 拒绝 `ADMIN` 预设身份；注册逻辑仍支持受控初始化时直接入库的 `ADMIN` 邀请码，历史验证脚本使用该路径。初始化凭据须在受控环境配置，禁止把可用邀请码写入公开仓库。

## 8. 前端页面与路由现状

本节记录源码现状，不补写未裁决的产品规则；视觉方向以 `DECISIONS.md` 当前有效决策为准，不得引用归档的 `DESIGN.md` / `PAGES.md` 作为现行规范。

| 路由 / 区域 | 当前实现 | 未决或验收边界 |
| --- | --- | --- |
| `/` | 门厅单页，首页、服务、关于作者、碎碎念四屏，账户信息通过导航面板显示 | 进入第二屏重新读清单。每次点击复核入口，防重复、15 秒超时，外部标签在核验失败时清理 |
| `/login` | 登录页；用户名、邮箱、手机号密码登录以及邮件验证码能力按前端代码提供 | 手机号登录尚未列入用户确认的一期登录方式；验证码入口按服务端 capability 判断 |
| `/register` | 注册页 | 当前注册请求允许选填手机号；邮箱注册没有验证邮箱所有权。产品规则与验收项需补充或裁决 |
| `/admin` | 独立管理路由（A2）。包含用户、服务、服务帮助、邀请码、文章、操作记录和关于页七个面板 | 前端路由守卫提供界面拦截，后端接口独立检查管理员身份 |
| `/admin/gateway` | 管理应用的中转页，展示核验及失败反馈。合法目标在临时会话签发后打开 | 无效目标可返回门厅，核验失败可重试。真实应用的反代与会话仍需部署验收 |
| `/admin/host-monitor` | A6 的中文主机概览；展示 Netdata 指标，可返回第二屏。管理员可在新标签打开 Netdata 原面板 | 路由守卫和指标接口分别复核 A6 当前授权。401 清理页面状态并回登录，403、404 和 409 清空指标并停止刷新 |
| `/services/:code/help` | 从门厅第二屏的「?」打开独立帮助页，可返回服务列表。管理员在 `/admin` 的「服务帮助」面板配置 | 直达请求按服务可见性与帮助开关复核 |
| `/write` | 独立 ADMIN 路由（A3）；发布无标题 `THOUGHT` 到 `posts` 表，可上传最多 9 张图片并关联到 `post_images`；桌面与手机分别挂载，手机优先 | 图片上传沿用 ADMIN 上传接口（JPEG/PNG/WebP、单张 ≤5MB）；匿名公开范围遵循 D024 |
| 未匹配路由 | 重定向到 `/` | 当前路由以 `frontend/src/router/index.js` 为准 |

当前屏幕与后端内容能力有以下差异，需产品负责人决定后同步开发书与验收清单：

- 关于页组件请求 `/api/about`，加载时隐藏远程组，成功的空数组隐藏对应组，失败时保留既有静态回退。数据库有关于页管理表和管理接口，该实现与 D022 “静态版式、不走接口”存在 X-02 冲突。
- `/api/posts` 的三类已发布列表及详情均公开只读，依据见 D024 与 A23；管理接口继续要求 ADMIN，草稿只在管理端可读。
- 门厅公开展示，服务屏须登录；动态关于内容与静态约定的冲突见 X-02。

服务清单与三类内容分别区分加载、失败 / 重试和成功空态，单类请求失败不遮蔽其他类别。背景音频使用 `preload="none"`，交互后按需加载。

## 9. 配置项

配置实际读取项与默认值见第 11 节。产品上的生产目标是通过环境变量提供配置、缺少必填项时启动失败；该目标不表示生产配置和部署已经建立或验证。

独立服务入口通过工作台写入 `services.url`。种子数据使用 `.invalid` 占位，部署取值和端口实测见 [运行说明](RUNBOOK.md#服务入口部署)。

## 10. 实现进度（2026-12-16 源码盘点）

此表表示源码存在情况，不替代 `ACCEPTANCE.md` 的验收状态。

| 步骤 | 内容 | 完成标准 |
| --- | --- | --- |
| M1 | 后端 / 前端工程骨架与依赖 | 已有；Docker Compose 生产/开发部署资产未见 |
| M2 | Schema、实体、Mapper 与迁移 | 已有基线、增量迁移及对应模型；迁移与新库兼容性仍须按部署目标验收 |
| M3 | 注册、邀请码、登录、会话 | 核心代码及原子限流、验证码消费修复已实现；隔离验证与剩余安全边界见 `ACCEPTANCE.md` |
| M4 | 服务目录、可见性、entry 接口 | 前后端入口复核已接通源码链路，真实浏览器跳转待回归 |
| M5 | 登录 / 注册页 | 页面代码已存在；完整浏览器注册验收需查验收清单 |
| M6 | 门厅 / 服务展示 | 页面代码已存在；服务点击、加载错误等需完成端到端复核 |
| M7 | 管理页 | 用户、身份、服务、邀请码、审计日志管理接口与界面代码已存在；完整管理操作验收尚待补充 |
| M8 | F06 后端 posts / about / 上传 | 接口与迁移代码已存在；HTTP 历史证据见 `ACCEPTANCE.md`，浏览器联调仍需验收 |
| M9 | F06 前端关于页、内容屏、管理端与 A3 `/write` | 页面代码已存在；真实数据浏览器显示及契约冲突仍需验收 / 裁决 |
| M10 | 生产部署 | 未完成；未见 Docker / Nginx 配置与生产验收证据 |
| M11 | 安卓壳、手机前端适配与更新服务 | `2026.4.1` 已发布到 GitHub 和 Gitee Releases，Android 16 模拟器完成同签名覆盖升级。`2026.4.2` 测试包已同步软件激活码管理及 A6 按账号授权，42 项安卓单测通过。正式签名、双端发版、一加十二真机与真实账号文件站登录待验收。详见 [安卓开发交接](ANDROID_APP.md) 第 9.5、9.6 节。 |

## 11. 当前配置入口

配置事实以 `backend/src/main/resources/application.yml`、`AppProperties.java` 与 `.env.example` 为准。根 `.env.example` 已列出数据库 TLS、可信代理、邮件开关、上传变量与安卓更新目录，Spring 通用覆盖项仍以框架配置规则为准。

| 变量 | 当前代码行为 | 备注 |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` | JDBC 连接 MySQL | 缺少配置时启动失败 |
| `DB_SSL_MODE` | 默认 `VERIFY_IDENTITY` | 校验证书与主机名，无 TLS 本机库显式设 `DISABLED`，生产证书链待部署验证 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 会话、验证码、限流 | 密码在配置中可空；生产网络隔离 / 认证需部署确认 |
| `TRUSTED_PROXY_IPS` | 逗号分隔的可信代理 IP 字面量 | 默认忽略 XFF，可信链从右向左解析，代理必须覆盖客户端提供的头，接受 IPv4 / IPv6 字面量 |
| `APP_ORIGIN` | 必填并由属性校验 | 外部站点源；目前主要用于必填检查 |
| `JWT_SECRET` | 必填，至少 32 字节 | JWT HS256 签名密钥 |
| `MAIL_ENABLED`、`MAIL_SMTP_*`、`MAIL_USERNAME`、`MAIL_AUTH_CODE` | SMTP 可选能力 | SSL / STARTTLS 选项见 `application.yml` |
| `UPLOAD_DIR` | 默认 `./data/uploads` | 生产必须配置为持久化目录 |
| `UPLOAD_PUBLIC_PREFIX` | 默认 `/uploads` | 当前通过 Spring 静态资源处理器公开 |
| `UPLOAD_MAX_MB` | 默认 5 | Servlet multipart 配置另有请求体限制 |
| `ANDROID_UPDATE_DIR` | 默认 `./data/android-releases` | 旧版同域更新接口的只读目录，保留兼容；新 APK 更新源为 GitHub/Gitee Releases，不再向此目录发版 |

前端另用 `frontend/.env.example` 中的 `VITE_API_BASE` 与 SMTP 能力回退开关。后端响应已添加 nosniff、禁止嵌入、Referrer-Policy、限制性 CSP，API 禁止缓存。500 响应使用通用提示及 `X-Error-Id`，日志只记对应标识与异常类型，该选择减少排障细节，需在受控环境复现诊断。SMTP 校验服务器身份，启用 STARTTLS 时要求升级成功。生产前端静态主机 CSP、HTTPS、代理信任、备份与恢复仍须按 `RUNBOOK.md` 部署验收。

## 12. 已知实现与规格差异（待处理）

- 外部入口需要目标服务自行认证，D018 复核负责本站的入口授权。真实浏览器中撤权后的点击、弹窗策略与手机操作仍待回归。
- 同步 SMTP 会造成已注册 / 未注册邮箱发码耗时差异，完整的时序枚举缓解需要异步发信及上线流量验证。邮箱注册仍未验证邮箱所有权，手机号登录仍缺产品验收定义。
- 关于页静态约定与动态实现保留 X-02 开放冲突，未据此次安全修复扩大产品范围。
- Bearer token 保存在 `localStorage`，前端静态主机的 CSP、HTTPS、Redis 网络隔离、MySQL 证书验证、上传持久化与备份恢复仍待生产验收。
- 依赖扫描与本轮隔离回归结果见 `ACCEPTANCE.md`。2026-12-22 新增了 `appupdate` 与 `AuthFilter` 的 16 项后端测试（`mvn -B -f backend/pom.xml test` 通过），其余模块仍缺完整正式测试集；已有临时 harness 覆盖的安全回归不能因此视为全部转为自动化测试。
- 当前运行时依赖扫描仍命中 Spring Framework 公告，具体编号、触发条件与处置记录见 `ASSESSMENT.md` 后端安全部分；上线前须复核扫描结果与实际部署条件。
- 管理分页的大页码偏移、内容更新/删除并发不变量和仅清空碎碎念图片时的最终内容校验已完成修复；隔离回归结果统一记录于 `ACCEPTANCE.md`。

## 13. 禁止事项

- 不引入 Spring Security 之外的额外鉴权框架；如用 Spring Security，必须满足第 5 节的会话与实时查库要求。
- 不复制底座 `15-hundun` 的代码、配置、SQL 历史数据（见 `RESEARCH.md` E002–E004）。
- 不提交 `.env`、真实数据库密码、真实服务地址。
- 不写「HTTP 200 + 业务码」的双语义错误处理。
- 不加 OSS、反馈、邮件回执等底座模块；邮件只用于验证码，且 SMTP 未配置必须优雅降级。
- 不自行扩大范围（F1 业务实现、F2、O1/O2、支付、第三方登录）。
- F06 前端不得内置假内容冒充已发布数据：接口未就绪时只显示空态，不预填示例条目。
- 上传文件不进 git（`uploads/` 已在 `.gitignore`）；前端不把图片转 base64 塞进 `content`。
- 不在前端做权限判断替代后端校验：`/admin` 的路由守卫只是体验，403 仍以接口为准。
