# 实施规格（给编码助手）

版本：v0.2
更新日期：2026-12-10
适用基准：开发书 v0.2、决策台账 v0.1（设计规范 v0.1 已于 2026-12-09 作废，见 D019）
状态：施工规格；F01–F04 已实现，F06 前端已实现、后端未实现
本文维护：技术栈版本、目录结构、数据库表、API 契约、鉴权与邀请码流程、分步任务。
本文不维护：产品范围与验收定义（`PROJECT_PLAN.md`）、视觉与页面设计（原 `DESIGN.md`/`PAGES.md` 已归档作废，新规格待 Q008）、决策推理（`DECISIONS.md`）、真实命令（`RUNBOOK.md`）。
规划态声明：本文是实现**目标**，不代表任何代码已存在；表、接口、目录均待创建，以实际实现为准。

> 交接对象：Claude / 其他编码助手。先读根 `AGENTS.md` 与 `docs/DECISIONS.md` 头部状态行，再按本文施工。
> 范围边界：只做「壳子」（F01 注册登录、F02 服务可见性、F03 访问控制、F04 跳转接入）；F1 具体业务、F2、O1/O2 不在本轮。

## 1. 技术栈与版本

| 层 | 选型 | 版本 | 说明 |
| --- | --- | --- | --- |
| 后端 | Java + Spring Boot | 17 / 3.5.x | 不用 Spring Security，手写鉴权 Filter |
| 持久层 | MyBatis-Plus 或 MyBatis | 最新稳定 | 手写 SQL 亦可；不要引入 JPA |
| 数据库 | MySQL | 8.0 | 库名 `hundun_server` |
| 缓存 | Redis | 7.x | 会话、验证码、限流计数 |
| 前端 | Vue + Vite | 3.5 / 7.x | Composition API，不用 TypeScript |
| 状态/路由 | Pinia / Vue Router | 最新稳定 | |
| 包管理 | Maven / pnpm | — | 只跟踪 `pom.xml` 与 `pnpm-lock.yaml` |
| 端口 | 后端 5757 / 前端 5577 | — | 与设计一致 |

## 2. 目录结构（待创建）

```text
HundunServer/
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/hundun/server/
│       │   ├── common/         # 统一响应、异常、工具、配置
│       │   ├── auth/           # 注册、登录、验证码、会话 Filter
│       │   ├── user/           # 用户与身份
│       │   ├── service/        # 服务目录与可见性
│       │   ├── content/        # F06 公告 / 碎碎念 / 日志、上传（D022、D023）
│       │   └── admin/          # 用户管理、邀请码、内容管理
│       └── resources/
│           ├── application.yml
│           └── mapper/*.xml
├── frontend/
│   ├── package.json
│   └── src/                    # 2026-12-09 清空后仅恢复登录页，其余待重建
├── deploy/
│   ├── docker-compose.yml      # mysql + redis
│   └── nginx.conf              # 生产反代（部署期再填）
├── docs/
└── README.md
```

## 3. 数据库

> 目标 DDL，未执行。字段可微调，但唯一约束与语义不得变。

```sql
CREATE DATABASE IF NOT EXISTS hundun_server DEFAULT CHARSET utf8mb4;

CREATE TABLE users (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL UNIQUE,
  email         VARCHAR(128) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  status        TINYINT      NOT NULL DEFAULT 1,   -- 1 正常, 0 禁用
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE identities (
  id        BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id   BIGINT      NOT NULL,
  type      VARCHAR(16) NOT NULL,   -- ADMIN / FRIEND / ENGINEER / GUEST
  created_at DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_type (user_id, type)
);

CREATE TABLE invite_codes (
  id                 BIGINT PRIMARY KEY AUTO_INCREMENT,
  code               VARCHAR(32) NOT NULL UNIQUE,
  preset_identities  VARCHAR(64) NOT NULL,   -- 逗号分隔，如 FRIEND,ENGINEER
  max_uses           INT NOT NULL DEFAULT 1,
  used_count         INT NOT NULL DEFAULT 0,
  expires_at         DATETIME NULL,
  created_by         BIGINT NOT NULL,
  created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE invite_uses (
  id        BIGINT PRIMARY KEY AUTO_INCREMENT,
  invite_id BIGINT NOT NULL,
  user_id   BIGINT NOT NULL,
  used_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE services (
  id          BIGINT PRIMARY KEY AUTO_INCREMENT,
  code        VARCHAR(16) NOT NULL UNIQUE,   -- A1/S1/O1/O2/F1/F2
  category    CHAR(1) NOT NULL,              -- A/S/O/F
  name        VARCHAR(64) NOT NULL,
  description VARCHAR(255),
  url         VARCHAR(512) NOT NULL,         -- 跳转地址；仓库内用占位，真实值走配置
  status      VARCHAR(16) NOT NULL DEFAULT 'online', -- online/offline/preparing
  sort_order  INT NOT NULL DEFAULT 0
);

CREATE TABLE service_grants (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id    BIGINT NOT NULL,
  service_id BIGINT NOT NULL,
  allow      TINYINT NOT NULL,   -- 1 单独开通, 0 单独关闭
  UNIQUE KEY uk_user_service (user_id, service_id)
);

-- F06：公告 / 碎碎念 / 日志共用一表（D022）
CREATE TABLE IF NOT EXISTS posts (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  type         VARCHAR(16)  NOT NULL,                  -- ANNOUNCEMENT / THOUGHT / LOG
  title        VARCHAR(120) NULL,                      -- 公告与日志必填；碎碎念为 NULL
  content      TEXT         NOT NULL,
  cover_url    VARCHAR(512) NULL,                      -- 如 /uploads/2026/12/a1b2c3.webp
  pinned       TINYINT      NOT NULL DEFAULT 0,        -- 仅 ANNOUNCEMENT 生效
  status       VARCHAR(16)  NOT NULL DEFAULT 'published', -- published / draft
  published_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_posts_list (type, status, pinned, published_at)
);

-- 上传文件不建表（D023）：库内只存 URL，文件落盘。
```

验证码不建表，存 Redis：`email:code:{email}` → 6 位码，TTL 5 分钟。

## 3.5 服务初始数据（seed）

| code | category | name | description | url | status |
| --- | --- | --- | --- | --- | --- |
| A1 | A | Hermes | 服务器管理入口 | 占位 | online |
| A2 | A | 用户管理 | 管理本站用户、身份与服务授权 | `/admin` | online |
| S1 | S | Uptime Kuma | 服务器性能检测 | 占位 | online |
| O1 | O | HundunLab | 馄饨系列软件官网 | 占位 | preparing |
| O2 | O | 博客 | 个人博客 | 占位 | preparing |
| F1 | F | 大肥鱼 | 拉进 QQ 群 / 私聊、能记住很多人的 agent | 占位 | preparing |
| F2 | F | 文件存档 | 一人一个独立文件夹 | 占位 | preparing |

- `url` 以 `/` 开头 → 站内路由（前端 `router.push`）；否则 → 外链（`window.open` 新标签）。
- 真实外链地址不入库、不进公开仓库；仓库内用占位，部署时由配置或数据库覆盖。
- A2 与其他 A 类一样仅 Admin 可见；点击进入站内 `/admin` 页。

## 4. API 契约

统一响应：`{ "code": 0, "message": "ok", "data": ... }`；错误用标准 HTTP 状态（401/403/404/409/429），不用「HTTP 200 + 业务码」双语义。

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | `{username,email,password,inviteCode?}` → `{token,user}` |
| POST | `/api/auth/login/username` | 公开 | `{username,password}` → `{token,user}` |
| POST | `/api/auth/login/email` | 公开 | `{email,password}` → `{token,user}` |
| POST | `/api/auth/email-code/send` | 公开 | `{email}`；SMTP 未开返回 503「暂未开启」 |
| POST | `/api/auth/login/email-code` | 公开 | `{email,code}` → `{token,user}` |
| POST | `/api/auth/logout` | 登录 | 删除 Redis 会话 |
| GET | `/api/me` | 登录 | `{id,username,email,identities:[]}` |
| GET | `/api/services` | 登录 | 按可见性返回服务列表 |
| GET | `/api/services/{code}/entry` | 登录 | 服务入口：可见 → 200 `{code,url}`；存在但不可见 → 403（不含服务详情）；不存在 → 404（D018） |
| GET | `/api/admin/users` | ADMIN | `?page&size&keyword` |
| PATCH | `/api/admin/users/{id}/identities` | ADMIN | `{identities:["FRIEND"]}` 覆盖式设置 |
| PATCH | `/api/admin/users/{id}/services` | ADMIN | `{serviceId, allow}` 个人覆盖 |
| POST | `/api/admin/invite-codes` | ADMIN | `{presetIdentities,maxUses,expiresAt}` |
| GET | `/api/admin/invite-codes` | ADMIN | 列表 + 使用情况 |
| GET | `/api/posts` | 登录 | `?type=ANNOUNCEMENT|THOUGHT|LOG&limit=20`；只回 `published`，排序 `pinned desc, published_at desc`；`type` 为空时返回三类各取 `limit` 条 |
| GET | `/api/posts/{id}` | 登录 | 单条；非 `published` 一律 404 |
| GET | `/api/admin/posts` | ADMIN | `?type&status&page&size`；含草稿 |
| POST | `/api/admin/posts` | ADMIN | `{type,title?,content,coverUrl?,pinned?,status?,publishedAt?}` |
| PATCH | `/api/admin/posts/{id}` | ADMIN | 局部更新，字段同上；`type` 不可改 |
| DELETE | `/api/admin/posts/{id}` | ADMIN | 硬删；不级联删配图（D023） |
| POST | `/api/admin/uploads` | ADMIN | multipart `file` → `{url}`；≤5MB；jpg/png/webp |

F06 字段校验：`type` 必须在枚举内；公告与日志缺 `title` → 400；碎碎念带 `title` → 400（不接受空标题的"隐形公告"）；
`pinned=1` 只对公告生效，其余类型写入即 400，避免出现散落在别处的置顶。

上传约定（D023）：单文件 ≤ `UPLOAD_MAX_MB`（默认 5）；仅 `image/jpeg`、`image/png`、`image/webp`；
落盘路径 `{UPLOAD_DIR}/{yyyy}/{MM}/{uuid}.{ext}`；对外地址 `{UPLOAD_PUBLIC_PREFIX}/{yyyy}/{MM}/{uuid}.{ext}`，
默认前缀 `/uploads`；不使用原文件名，避免路径穿越与重名覆盖。

限流：登录类 10 次/60 秒（IP + 账号双维度）；发码 3 次/60 秒（IP + 邮箱）。

## 5. 鉴权与会话

1. 登录成功签发 JWT（HS256，载荷仅 `id` + `username`，不含角色，24h）。
2. 同时写 Redis `token:{id}` = 完整 token，TTL 30 分钟，每次请求续期。
3. 请求进入 Filter：取 `Authorization: Bearer <token>` → 验签 → 比对 Redis → 查库确认用户存在且未禁用 → 身份实时查库写入 ThreadLocal。
4. 登出 / 禁用 / 删号：删除 `token:{id}`，会话立即失效。
5. Redis 不可用时**不得**直接放行到管理接口；至少拒绝 ADMIN 类请求。

## 6. 身份与可见性

身份 → 默认可访问分类：

| 身份 | 默认分类 |
| --- | --- |
| ADMIN | A, S, O, F |
| FRIEND | F |
| ENGINEER | S |
| GUEST | O |

可见服务 = （各身份默认分类对应服务）∪（`service_grants.allow=1` 的服务）−（`service_grants.allow=0` 的服务）。
A 类服务只对 ADMIN 生效，个人开通也不得把 A 类开给非 ADMIN。

## 7. 注册与邀请码

1. 注册校验：用户名 1–32、邮箱格式、密码 6–20。
2. 未填邀请码 → 写入 `GUEST`。
3. 填邀请码 → 校验存在、未过期、`used_count < max_uses` → 按 `preset_identities` 写入身份 → `used_count+1`、写 `invite_uses`。
4. 邀请码无效/过期/用尽 → 409 并提示；用户可改为无码注册（GUEST）。
5. ADMIN 身份不可通过公开注册获得（只能由已有 ADMIN 直接设置或指定邀请码 preset 含 ADMIN，且默认不提供此类码）。

## 8. 前端页面（本节作废）

> **已作废（2026-12-09，D019）**：前端完全重构，下表的路由划分与页面职责不再作为施工依据。
> 后端接口契约（§4）不受影响；新页面规格待 Q008 裁决后另立文档。
> 现状补充（2026-12-09）：实际路由只有 `/`（门厅，D020）与 `/login`（旧版登录页原样保留）；下表其余页面均未恢复，后续分区一律长在 `/` 里，不再开子路由。

| 路由 | 页面 | 要点 |
| --- | --- | --- |
| `/login` | 登录 | 三 Tab：用户名/邮箱/验证码；SMTP 未开时隐藏验证码 Tab |
| `/register` | 注册 | 用户名/邮箱/密码 + 邀请码选填 |
| `/` | 首页 | 顶栏（Logo/用户名/退出，ADMIN 显示「管理」）；按分类分组服务卡片；跳转新标签 |
| `/admin` | 管理 | 用户列表、身份调整、服务开关、邀请码签发 |

视觉取值待定：不得再参照已归档的 `DESIGN.md`。Logo 源文件仍保留在 `docs/assets/`，是否沿用由新设计决定。

### 8.1 F06 页面（2026-12-10 新增，D022）

| 位置 | 内容 | 要点 |
| --- | --- | --- |
| `/` 第四屏 | 关于作者 | 静态版式，两列：右列「做过的事」四条（作品 + 一句说明，整条可点、新标签打开对应 GitHub 仓库），左列「荣誉」两条、「在别处找到我」三个圆形图标链接、「手上的工具」滚动条；不走接口，一屏内放下 |
| `/` 第五屏 | 芜柒的碎碎念 | 三块分区：公告（置顶优先）、碎碎念（无标题短句）、日志（日期倒序）；数据来自 `/api/posts` |
| `/admin` | 内容管理 | ADMIN 专属；三类内容的列表 / 新建 / 编辑 / 删除 / 置顶 / 草稿，条目录入可上传配图 |

- 第五屏与第四屏内容高于一屏，允许**屏内独立滚动**：指针进入可滚区域且该方向仍可滚时，不触发整屏翻页；滚到边界后继续滚才翻屏。
- 第四屏的社交与技术栈 logo 走本地图片资源（`frontend/public/logos/`），不引第三方 CDN。
- `/admin` 为 A2 服务的站内落点（D014），是「一条路由」规则的唯一例外：门厅分区不加路由，管理端独立成页。

## 9. 配置项

全部经环境变量注入，缺必填项启动失败。字段见根 `.env.example`（`DB_*`、`JWT_SECRET`、`REDIS_*`、`MAIL_*`、`APP_ORIGIN`）。
真实服务跳转地址（S1/A1）不入库、不写进公开仓库；由 `services.url` 初始化为占位，部署时用配置覆盖。

F06 上传（D023）新增三项，均有默认值，不配置也能启动：

| 变量 | 默认 | 含义 |
| --- | --- | --- |
| `UPLOAD_DIR` | `/srv/data/hundun-server/uploads` | 落盘根目录；容器内需挂载持久卷（O02） |
| `UPLOAD_PUBLIC_PREFIX` | `/uploads` | 对外访问前缀，由 Nginx 静态映射到同一目录 |
| `UPLOAD_MAX_MB` | `5` | 单文件上限 |

## 10. 分步任务（按序，每步可独立验收）

| 步骤 | 内容 | 完成标准 |
| --- | --- | --- |
| M1 | 建 backend/frontend 骨架、依赖、`docker-compose`（mysql+redis） | 两端能空跑起来 |
| M2 | 建表、实体、Mapper | 表建成，能插入/查询一条记录 |
| M3 | 注册（含邀请码）+ 三种登录 + 会话 Filter | A07/A08/A09/A12–A16 可验证 |
| M4 | 服务目录 + 可见性 + 跳转 | A01/A02/A03/A10/A11 可验证 |
| M5 | 登录/注册页 | 能走通注册→登录 |
| M6 | 首页服务网格 | 按身份显示、跳转可用 |
| M7 | 管理页 | 改身份/开关服务/发邀请码生效 |
| M8 | F06 后端：`posts` 表、内容读写接口、上传接口（**由芜柒实现**） | A19–A24 可验证 |
| M9 | F06 前端：第四屏关于作者、第五屏三块、`/admin` 内容管理（**已实现，待 M8 联调**） | 三块能读能写，配图能显示 |

## 11. 禁止事项

- 不引入 Spring Security 之外的额外鉴权框架；如用 Spring Security，必须满足第 5 节的会话与实时查库要求。
- 不复制底座 `15-hundun` 的代码、配置、SQL 历史数据（见 `RESEARCH.md` E002–E004）。
- 不提交 `.env`、真实数据库密码、真实服务地址。
- 不写「HTTP 200 + 业务码」的双语义错误处理。
- 不加 OSS、反馈、邮件回执等底座模块；邮件只用于验证码，且 SMTP 未配置必须优雅降级。
- 不自行扩大范围（F1 业务实现、F2、O1/O2、支付、第三方登录）。
- F06 前端不得内置假内容冒充已发布数据：接口未就绪时只显示空态，不预填示例条目。
- 上传文件不进 git（`uploads/` 已在 `.gitignore`）；前端不把图片转 base64 塞进 `content`。
- 不在前端做权限判断替代后端校验：`/admin` 的路由守卫只是体验，403 仍以接口为准。
