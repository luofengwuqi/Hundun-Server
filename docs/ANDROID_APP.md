# Hundun-Server 安卓端开发交接

版本：v1.9
更新日期：2027-01-01
适用基准：本文件记录的访谈决定、当前项目 `AGENTS.md`，实施状态截至 2027-01-01
状态：**`2027.1.2`（构建 `2027010002`）已发布到 Gitee 和 GitHub。安卓更新优先走 Gitee，验证见 §9.8。**
本文维护：安卓端需求决定、产品边界、技术方案、更新接口契约、实施状态与验收口径
本文不维护：真实构建/运行命令（见 `docs/RUNBOOK.md`）与生产部署操作
交接对象：接手正式签名、生产 APK 发布、真机验收与后续维护的编码/运维会话

> 第 4–7 节记录已确认规格，第 9 节记录实际执行结果。真机和正式签名发布状态以验收记录为准。

## 0. 交接摘要

- 安卓端通过 APK 安装。点击桌面图标后，WebView 在 `https://hundun.fashion/` 同源地址显示包内的 Vue 页面，业务 API、上传文件及管理网关从服务器读取。
- `2027.1.1` 起可从左侧抽屉的「访问线路」手动切换公网或已配置的内网门厅，两种线路都支持包内前端和同源 API。内网使用 HTTP，只应在可信局域网内启用。
- 采用 Kotlin + Android WebView。主站与站内页面留在主站标签；跨域独立服务也在同一个 App 内打开，放在外站标签里。标签放在可收起的抽屉中，边缘小把手常驻应用内所有页面之上。
- 本轮不是只做首页：现有用户端、管理端、写作页、主机监控（当前主分支存在）和独立管理应用入口均需完成手机端可用性验证与修复。
- 自动更新由 Gitee / GitHub Releases 提供：两仓库同一版本各自发布同一签名 APK 与 `hundun-update.json`。当前源码先查 Gitee，仅在 Gitee 无法提供有效发布时检查 GitHub，下载校验后经 Android 系统安装器确认安装。旧后端 `/api/app/update` 与 `/api/app/download/{versionCode}` 保留作历史兼容，`2026.4.1` 起不再由新客户端调用。
- 版本号采用季度规则 `YYYY.季度.序号`（季度按 Asia/Shanghai，序号从 1 起），如 `2026.4.1` 对应 `versionCode=2026040001`；后续同季度递增为 `2026.4.2`，跨季度重置为下一季度 `.1`。
- 公网／内网文件站与公网 Magpie 登录使用受限的原生 SSO 桥：客户端向对应网关兑换一次性码，把服务 Cookie 写入新建的外站 Profile，再打开服务。没有把主站票据复制到服务标签。
- 最低 Android 10（API 29）；一加十二做完整验收；Mate 9 只做条件性验证，不为单台旧机扩大范围。
- 正式图标已由芜柒确认使用网站 Logo（奶油底红色云朵 `Server`），已落地为 Android 自适应图标、单色图标及加载/错误页品牌图。
- 2026-12-24 已生成仓库外发布签名密钥：`~/keystores/hundun-server-release.jks`（别名 `hundun-server`，证书 SHA-256 `9ef4ef23d8929307f588917a8333cbeb474afb67cf7579ed06dca7e72f4bce66`），口令只在仓库外 `~/.config/hundun/android-release.env`；芜柒须自行备份密钥与口令。此前安装的 `1.1.2` Debug 包使用不同签名，需卸载一次再安装正式包，之后才能沿用 Releases 覆盖更新。
- 2026-12-22 生产入口已切换：`https://hundun.fashion/` 返回新门厅，`/api/app/update` 匿名返回 `{"code":0,"message":"ok","data":null}`；`dev.hundun.fashion` 保留作回滚入口，生产旧更新目录为空。

### 首版进度（2026-12-22）

- 后端更新服务已实现：`GET /api/app/update`、`GET /api/app/download/{versionCode}`、`ANDROID_UPDATE_DIR` 与 `AuthFilter` 仅 GET 精确公开规则；`mvn -B -f backend/pom.xml test` 共 16 项通过。
- 前端手机适配已实现，`npm run build` 通过（1819 modules）。Vite 构建以 Chrome 88 语法为目标，补充了 `AbortSignal` 兼容封装，调整了窄屏滚动、导航、表格、弹窗和共享触控尺寸。
- `android/` 已建立 Kotlin + Android WebView 工程：应用 ID `com.hundun.server.android`，桌面名 `Hundun Server`，`minSdk 29` / `compileSdk 36` / `targetSdk 36`，Gradle Wrapper 8.14.3、AGP 8.13.2、Kotlin 2.2.20；已实现主站/外站标签、隔离 Profile、抽屉与小把手、返回策略、文件选择、下载、自动更新与系统安装器。
- Android JVM 单元测试 27 项通过，lint 0 错误、31 警告。首版 Debug APK `1.0.1`（构建 2）已用 `apksigner verify` 校验并在 Android 16 模拟器安装。Release 的缺签名门禁、临时测试签名构建与安装已验证。
- 正式图标已替换为网站 Logo（含自适应图标、Android 13+ 单色层及加载/错误页品牌图）。Android 16 模拟器联调用同一套 Vue、Spring、MySQL 和 Redis 完成注册登录、后台筛选分页、写作选图发布和帮助 HTML 上传；另用隔离测试页验证外站隔离、返回、下载落盘及 `1.0.0 → 1.0.1` 覆盖更新。Android 14 的 WebView 113 可打开门厅，使用外站功能时会提示更新 WebView。
- 针对手机端仍显示旧“施工中”页面的问题，主站加载已改为重置加载状态并携带 `Cache-Control: no-cache`、`Pragma: no-cache` 重新向服务器校验，抽屉新增“刷新主站页面”。Android 16 模拟器已复验可进入公网新门厅、刷新以及网络超时后重试恢复。正式发布签名、生产 APK 发布、一加十二真机与真实账号生产回归仍待完成。代码在本地工作区，Debug APK 和检查报告在被 `.gitignore` 排除的构建目录中，尚未提交或推送。

## 1. 目标与边界

### 1.1 目标

给使用普通 Wi-Fi 或移动数据的手机用户一个独立入口：安装后直接进入 Hundun-Server，在 App 内完成当前站点的全部既有流程，并改善手机上的前端可用性。分发方式是小范围直接发送 APK，不上架应用商店。

### 1.2 首版必须做

- 原生安卓壳：启动、导航、返回键、系统栏与软键盘避让、加载态和错误恢复。
- 主站与站内页面的完整使用；保留现有 Vue 前端和服务器端鉴权，不用安卓原生页面重写业务。
- 同一 App 内的外站标签和可隐藏标签抽屉；小把手在应用内所有页面内容之上。
- 现有用户端与管理端的手机适配；不能用“桌面正常”代替手机验收。
- 文件选择、表单上传及必要的外站文件下载。
- 自动检查并引导安装同签名更新包；后端提供更新查询与下载 API。

### 1.3 明确不做

- 不上架 Google Play 或国内应用商店；不接支付、广告、推送、统计 SDK。
- 不重写 Kuma、Hermes、File Browser、博客、文件存档等独立服务；它们只作为站外目标在 App 内打开和验证。
- 不给主站增加原生登录页，不在安卓层保存账号密码，不从外部页面导入主站 Cookie/Token。
- 不新增拍照、录像、定位、通讯录或应用内通知功能；不申请这些权限（更新安装所需的系统权限除外）。
- 不承诺离线浏览、不恢复已关闭的外站标签、不做多设备同步、不做浏览器扩展或任意地址栏。
- 不新增后台“上传更新包”管理页；更新包由运维在服务器发布目录发布。
- 本编码任务不直接部署生产、不把密钥/真实入口写进仓库；生产由 Hermes 按授权执行。

### 1.4 工程纪律

- 修改前端或任何界面/样式前，先加载并使用当前环境提供的 `frontend-design` skill；沿用根 `AGENTS.md` 的授权、提交和敏感信息边界。
- 当前前端既有桌面与手机组件共存，不升级框架、不整仓格式化、不夹带无关重构。桌面布局不能被手机修复破坏。
- 支持开发与验证所需的 `android/`、`frontend/`、`backend/` 变更和对应测试/文档；不把当前工作区其他人的未合并改动并入本次成果。
- 先核对工作区现状再动手。访谈时工作区 HEAD 为 `1101485`，且存在他人未提交修改（如 `frontend/public/favicon.svg`、`frontend/src/views/HomeView.vue`、`frontend/src/views/home/JournalScreen.vue`）；不要 stash、reset 或覆盖这些改动。

## 2. 已确认决定

| 编号 | 主题 | 已确认决定 |
| --- | --- | --- |
| Q1 | 入口与网络 | App 从 `https://hundun.fashion/` 进入；目标用户用普通 Wi-Fi 或移动数据访问；将来可能更换门厅域名。 |
| Q2 | 分发 | 不上架应用商店，小范围使用，直接安装 APK。 |
| Q3 | 基本体验 | 点桌面图标直达门厅；隐藏浏览器地址栏；用户在 App 内单独登录，沿用服务器会话期限；不要求与系统浏览器共享登录。 |
| Q4 | 功能与体验 | 首版覆盖访客浏览、注册登录、服务可见性、帮助页、独立服务等流程；解决手机端体验问题，把现有网页端完整搬到手机端使用。 |
| Q5 | 前端实现 | 复用现有 Vue 与已有手机组件，不另写一套原生业务界面；只做有实际依据的移动端修复和改进。 |
| Q6 | 首页与视觉 | 保留现有四屏内容、品牌视觉和既有导航方式，不默认重做；有把握的可用性改进可以做，桌面保持原样。 |
| Q7 | 换域 | 门厅地址是构建时配置；换域后用同应用 ID、同签名的覆盖安装包，用户在新源重新登录。 |
| Q8A | 多标签 | 独立服务与主站分标签，但仍全部在 App 内；标签默认隐藏在一个可拉出的抽屉里。 |
| Q8B | 外站隔离 | 外站标签不共享主站登录态、主站管理 Cookie 或主站原生能力，不开放原生桥。 |
| Q9 | 范围 | 一次性完成现有站点的完整搬迁：用户端和管理端都在同一轮内完成，不只做首页。 |
| Q10 | 兼容 | 最低 Android 10（API 29）。一加十二做完整验收；Mate 9 仅作条件性验证，如果支持它需要明显扩大适配或改造，就明确列为不兼容，不阻塞首版。 |
| Q11 | 标识 | 应用 ID 固定为 `com.hundun.server.android`；桌面名称为 `Hundun Server`；正式图标已由芜柒确认为网站 Logo（奶油底红色云朵 `Server`），并已落地为自适应图标与单色图标。 |
| Q12 | 更新 | 要自动更新检查与下载，由用户确认后调用 Android 系统安装器；不做无提示静默安装。 |
| Q13 | 文件 | 写作与后台只通过系统文件选择器选已有图片或 HTML 文件；首版不新增拍照入口，也不新增通知、定位、通讯录权限。 |
| Q14A | 抽屉与小把手 | 抽屉默认隐藏；边缘可点击的小把手默认显示在所有应用内页面内容的最上层，不使用边缘滑动拉扯（避免与 Android 返回手势冲突）。 |
| Q14B | 返回 | 外站按一次返回直接回门厅；主站按站内历史返回，回到门厅根页后两次返回退出 App；退出后不恢复外站标签。 |
| Q15A | 更新服务 | 更新包放在 Hundun-Server 生产环境服务器，由现有后端提供公开的更新查询、APK 下载 API；首版不做后台发布界面。 |
| Q15B | 更新策略 | 自动检查不阻塞进入门厅；普通更新允许暂缓，并提供手动检查；后端可声明最低可用版本，低于它的旧版必须先更新。 |
| Q15C | 更新域名 | 不单独设置稳定更新域名；更新接口与门厅共用生产域名，接受“同域共命运”：门厅换域时需手动发新 APK 才能恢复自动更新。 |

### 2026-12-23 补充确认

- 加载方式采用「把前端直接这个嵌到这个APP里面」「拿数据的时候再去，访问服务器」。包内前端随 APK 一起更新，保留在线版作为回退入口。
- 第四屏要求「图片应该设计为能打开浏览」。配图、日志封面和普通 Markdown 图片打开同页预览，同一篇内容的多张图可切换。带链接的 Markdown 图片打开作者提供的地址。
- 把手要求「能贴着左边垂直移动的」。拖动后记住位置，轻点开关抽屉。
- 封面标题先要求「需要始终在中间 太窄允许换行」，随后补充「不想覆盖图片」，并提供缩小字号的单行参考图。手机端 `HUNDUN SERVER` 在画框内水平居中，放在小屋和地平线上方的留白里。极窄时可按单词换行。
- 第三屏手机端要求「先荣誉 别处 工具 做过的事情」。页面依次显示「荣誉」「在别处找到我」「手上的工具」「做过的事」。

### 2026-12-24 补充确认

- 文件站按账号切换登录方式后，旧 APK `1.1.2` 仍打开 `https://files.hundun.fashion/` 并得到 nginx `401 Authorization Required`。确认根因是旧包内前端早于 SSO 改动；本版由主站前端经受限原生桥接完成 SSO，旧浏览器/在线版仍保留弹窗表单提交。
- APK 检查更新改走 GitHub / Gitee Release；之后每次发版同一 APK 同时发布到两个仓库的 Release。
- 版本规则：`YYYY.季度.发布序号`，季度指自然季度，序号从 1 起。例如 2026 年第四季度第一次发布为 `2026.4.1`；`versionCode` 由同一规则计算，不手工自增。
- 抽屉中「刷新主站页面」「切换到在线版」「检查更新」三项操作固定在抽屉底部，标签列表在上方剩余区域滚动。

### 2027-01-01 补充确认

- 芜柒：「应该优先走gitee 这个很重要 得对国内用户友好」。Gitee 成为更新检查和正常下载的首选，GitHub 保留作检查兜底；继续双端发布。

## 3. 当前事实与待补输入

### 3.1 开工前已核对事实（2026-12-22，保留原记录）

> 以下为开工前基线记录；其中“尚无 android 工程”等表述已被本轮实现取代，当前实现与验证结果见第 9.1 节。

- 公网：`https://hundun.fashion/` 与 `https://www.hundun.fashion/` 均显示施工页，根路径返回 `200`，`/login` 和 `/api/health` 返回 `404`；TLS 校验通过。
- WuQiServer 只读探测：后端 `http://127.0.0.1:5757/api/health` 返回 `200 application/json`；按仓库历史记录的前端监听入口带 Host 探测得到 `421`，当前真正的前端公网转发路径需由运维确认。不要把它当成已知可用的正式 App 入口。
- 仓库前端为 Vue 3 + Vite 7 + Vue Router 历史模式 + Pinia；当前路由包含 `/`、`/admin`、`/write`、`/admin/host-monitor`、`/services/:code/help`、`/admin/gateway`、`/login`、`/register`。
- 门厅在 `720px` 以下已有手机布局，但仍由固定视口、整屏滑动和内部滚动共同控制；登录、注册、写作已有移动组件；管理布局仍有固定侧栏网格。移动端需要在真机上逐页验证，不能仅按断点推断可用。
- 前端 API 直接使用 `AbortSignal.timeout`；Vite 7 默认构建目标为 Chrome 107。若低版本 WebView 没有相应能力，需要改造与重测，不能只降低 APK 的 `minSdk` 就宣称兼容。
- 当前机器 PATH 中没有可用的 `adb`、`sdkmanager`、`gradle`，仓库也还没有 `android/` 工程或 Gradle Wrapper；实现前需要按官方工具链准备固定版本（不使用 `curl ... | bash`）。
- 后端现有公开路径采用 `AuthFilter` 中的显式白名单；更新 API 必须明确列入仅 GET 的公开规则。现有上传目录配置、`WebConfig` 资源映射、`ApiResponse` 统一响应格式已存在，可沿用工程风格，不要复制底座仓库代码。
- 记录时其他会话正在修改前端文件；开工前以最新主分支与工作区复核真实页面/功能，并保护已有未提交改动。

### 3.2 发布与真机验收

- 正式应用图标：已由芜柒确认使用网站 Logo，并已落地为自适应图标、单色图标与品牌图。
- 发布签名密钥已于 2026-12-24 生成并保存在仓库外（见 §0）；芜柒须备份 `~/keystores/hundun-server-release.jks` 与 `~/.config/hundun/android-release.env`，遗失后无法对已安装设备做覆盖升级。
- 运维已让 `https://hundun.fashion/` 提供新门厅、API、文件站 SSO 和 HTTPS 入口；旧生产更新目录继续留空，新版本通过 GitHub / Gitee Releases 分发。
- `v2026.4.1` 已在两个仓库发布，公开下载与模拟器验证见 §9.5。一加十二真机和真实账号文件站登录待验收。
- 实际测试 Mate 9 当前系统版本与 WebView 版本；若测试成本或改造范围过大，按 Q10 记录为不支持。

## 4. 功能范围与页面清单

以下以当前主分支的页面能力为准；若开工时主干已增加新页面或新管理模块，先更新清单，再决定是否纳入。手机与桌面共用同一业务接口和权限规则。

| 范围 | 入口/模块 | 首版要求 |
| --- | --- | --- |
| 门厅 | `/` 的四屏、登录/账号入口 | 访客能浏览公开内容并进入登录/注册；登录后能看到本人可见服务；服务帮助入口、外站入口及账号信息可用。 |
| 账户 | `/login`、`/register`、退出与重置/会话失效路径 | 用户名/邮箱密码登录、注册、服务端启用的邮箱验证码路径、登录后返回原目标、退出和 401 后重新登录。保留服务端限流与错误信息。 |
| 服务帮助 | `/services/:code/help` | 复用现有沙盒 HTML 阅读方式；返回服务列表；权限与服务端状态规则不改变。 |
| 服务入口 | 门厅服务卡片 | 站内入口留在主站；已上线跨域外站进入 App 内“外站标签”；筹备中/无权限/下线/地址错误按现有语义展示。 |
| 写作 | `/write` | 文字发布、图片选择/上传（含多图限制）、错误提示、提交成功后的现有行为；桌面移动写作交互不可退化。 |
| 管理端 | `/admin` 七个面板：用户管理、服务管理、服务帮助、邀请用户、文章管理、操作记录、关于页 | 所有面板在手机宽度可操作；表格、筛选、分页、对话框、确认操作、重复提交防护、上传和错误态均可完成。保留桌面版。 |
| 主机监控 | `/admin/host-monitor`（当前主分支已存在） | 若开工时仍保留，纳入手机验收：指标排版、手动刷新、打开 Netdata 原面板等入口在手机可用；外部面板按外站标签规则打开。 |
| 独立管理应用 | `/admin/gateway` 与同源 `/admin/apps/*` | 保留现有管理入口核验、Cookie 交换和管理员权限；同源网关在 App 的主站标签内完成，不拆成与主站隔离的外站。 |
| 站外服务与链接 | 服务卡片中的跨域 `EXTERNAL` 地址；关于/碎碎念等公开内容里的外站链接 | 进入 App 内同名外站标签；第三方服务本身不重写，逐个记录其登录、上传、下载、WebSocket 等实测结果。 |

## 5. 技术方案

### 5.1 壳的形态与技术栈

- 原生 Android 应用，Kotlin；最低 `minSdk 29`（Android 10）。`compileSdk`/`targetSdk` 采用开工时可用的稳定官方 SDK，并在 Gradle 配置中固定，不追着预览版走；若目标 SDK 强制边到边展示，必须处理窗口 insets，不能靠关闭安全显示掩盖。
- 独立模块目录 `android/`，包含 Gradle Wrapper、版本锁定、签名与构建配置、单元测试。不要把安卓工程做成嵌套 Git 仓库。
- Android WebView 显示现有站点。Gradle 将 `frontend/dist` 打进 `assets/web`，主站文档及静态资源由 WebView 拦截回调读取，地址保持配置的主站源。
- 依赖只引入必要稳定库；不引入统计/广告/推送/网络拦截框架。所有版本在构建文件中固定并记录，不复制旧项目依赖。

### 5.2 主站标签与安全基线

- 发布构建默认使用构建配置的 HTTPS 公网源（当前为 `https://hundun.fashion/`）。使用者可在抽屉确认切换到两个固定内网源之一。只有选择了内网线路，才允许对两个预置的内网 IP 使用 HTTP。不会自动从 HTTPS 切到 HTTP，也不会在两条线路间搬运登录状态。
- 主站 WebView 启用 JavaScript 与 DOM Storage（现有 Vue/登录令牌依赖），允许同源 Cookie；不开启文件/内容访问、不开启混合内容，不跳过 TLS 证书错误。API 仍在网页内直接调用，不向网页注入原生 Token。
- 主站只允许受信任主站源内的顶层导航：站内路由、`/admin`、`/write`、`/admin/host-monitor`、`/services/*/help`、`/admin/gateway`、同源 `/admin/apps/*` 均留在主站标签。不得让主站 WebView 自由跳到任意外站；外部地址改由外站标签打开。
- **外站弹窗接手**：点击跨域服务时，网页同步打开 `about:blank`，等接口核验后才填写真实地址。安卓壳销毁临时窗口，同源目标留在主站，允许的跨域地址进入独立外站标签。公网模式只接受 HTTPS 外站；内网模式额外接受受信内网主机的 HTTP 服务。`file:`、`content:`、`intent:`、`javascript:`、`data:` 等协议继续拒绝。
- 主站外链（如关于、碎碎念里的外链）同样走上述导航规则；`mailto:` 等非 HTTP(S) 链接暂不纳入首版。后端继续作为可见性、入口有效性和权限的唯一裁决者，前端核验不能被安卓层绕过。
- **服务 SSO 桥接**：`HundunServiceLogin` 接受 `{service,action,code}`，仅处理主站根页面主框架发来的消息。兑换网关按服务限制到精确来源和 `/_hundun/sso`，不跟随重定向。按线路验证响应、落地路径和相应的 host-only Cookie，新建外站 Profile 后写入。原 `HundunFileBrowser` 消息接口保留供旧网页走公网文件站。外站没有原生桥或主站票据。
- 正式构建禁用 WebView 调试，不在日志记录 Token、Cookie、密码或含凭据的 URL；关闭 Android 云备份或排除 WebView 数据，避免登录态随系统备份迁移。

### 5.3 外站标签与数据隔离

- “外站”按网页源区分：跨域独立服务、关于/碎碎念中的跨域链接进入外站标签；同源站内路由和同源 `/admin/apps/*` 留在主站标签。内网线路的明文例外仅限预置主机，其他站点仍须 HTTPS。
- 外站标签独立 WebView，不注入主站脚本、Token 或 Cookie，不调用主站原生能力；禁止外站标签加载任何预置门厅源。切换线路会关闭旧外站标签，新标签使用不同的隔离 Profile。
- 需要独立登录的服务由用户自行登录，文件站和公网 Magpie 则使用各自的 SSO Cookie。主站 Cookie/Token 不进入外站。
- 每个外站标签显示可辨认的页面标题/站点域名和加载状态，至少提供刷新/关闭（关闭也可在抽屉内完成）；不能把外站伪装成无地址栏的主站页面。外站内部新窗口/`target=_blank` 默认在同一个外站标签内继续导航，避免外站无限制造 App 标签。
- 外站标签内按一次系统返回直接回主站（见 5.5），不要求按外站浏览历史逐级返回；外站标签保留在抽屉中。
- 第三方页面的登录、表单上传、下载、WebSocket、重定向或新窗口可能受 WebView 限制。逐项真机验证并记录；无法支持的明确列为该外站或该能力的限制，不写成“浏览器全兼容”。

### 5.4 标签抽屉与常驻小把手

- 小把手是原生覆盖层，位于主站 WebView、外站 WebView、加载态、错误态、登录和管理页的内容之上；除系统弹窗/系统安装界面等系统层外不隐藏。它不改变 WebView 的布局宽度。
- 把手贴着左侧可用边缘。首次打开时按用户截图放在左上方，位于可拖距离的约 7%。轻点开关抽屉，垂直拖动可避开网页控件。可拖范围位于系统栏、屏幕刘海和输入法之间。把手位置在主站和外站间共享，旋转后按可用高度比例重算，下次启动或覆盖安装后恢复最近位置。
- 展开后以浮层显示「门厅」和各外站标签（标题、当前状态），可切换、关闭、回到门厅；当前标签可识别，外站标签可关闭，主站标签不可关闭；关闭当前外站标签后回到主站。点选某个标签或点遮罩后抽屉自动收起；打开抽屉不销毁网页。
- 标签列表在上方滚动；抽屉底部固定「刷新主站页面」「切换到在线版」（仅包内入口可用时显示）「检查更新」、版本号与更新来源。无外站标签时抽屉仍可打开并清楚显示当前只有门厅。
- 抽屉的展开/收起是 UI 状态，不写入服务端，不在 App 冷启动后恢复。
- 抽屉里的可点击组件遵循无障碍可访问名称和字体放大要求；使用当前站点/现有界面的视觉语言，不另起一套无关主题。改前端/界面之前遵守 `frontend-design` skill 要求。

### 5.5 返回键、退出与后台

按以下优先级统一处理系统返回（手势返回与实体/导航键同样适用）：

1. **抽屉展开**：先收起抽屉，不切网页、不退出 App。
2. **外站标签处于前台**：一次返回立即切回主站标签；不先执行外站网页历史返回；该外站标签保留在抽屉中，下次切换回来仍在其页面。
3. **主站标签**：若主站 WebView 能沿站内历史返回（例如从 `/admin`、`/write`、服务帮助等子页回来），先按一次返回站内上一页。
4. **主站已到门厅根页**：第一次返回不退出，显示“再按一次退出”等提示；短时间窗口（建议 2 秒）内第二次返回才结束 App 任务。超过窗口重新计时。

退出 App 后不持久化或恢复外站标签；下次启动打开主站门厅根页。主站登录态是否存在由 App 的 WebView 存储与服务端会话（D029：空闲 7 天、最长 30 天）决定，不额外生成原生登录态。

### 5.6 加载、网络与错误

- 默认从 `assets/web` 读取 Vue 页面、脚本、样式、字体、插画和背景音乐。`/api`、`/uploads`、`/admin/apps` 由 WebView 走主站网络。原有的同源会话存储与 Cookie 由 WebView 管理。
- 如果包内入口缺失，WebView 使用完整在线版。抽屉可切换「在线版」与「包内版」，切换在本次运行中有效。使用本机 HTTP 地址的 Debug 联调始终从联调服务器读取页面。
- 门厅先渲染，再向服务器核验已有会话。登录相关页面和受保护页面仍等待会话核验。断网时可打开包内页面，动态内容和账号操作需要网络。
- 启动显示加载状态；主文档网络失败、超时、DNS/连接错误、HTTP 5xx/4xx 错误页应可恢复：提供重试，保持小把手和抽屉可用。SSL 错误绝不提供“继续访问”。
- 主站 API 的 401/403/409 等继续由 Vue 前端按现有逻辑处理；安卓不把接口错误粗暴替换成整页错误。后台错误也不得清掉用户已有登录态。
- WebView 不可用、系统组件被禁用或 WebView 数据目录异常时给出可读说明并退出/重试，不显示空白页面。
- 自动更新检查失败、GitHub/Gitee 列表不可达或没有发布包时，不阻塞访问门厅；手动检查时才显示更新服务错误。

### 5.7 文件选择、上传与下载

- 实现 `WebChromeClient.onShowFileChooser`，用 Android 系统文件选择器（Storage Access Framework/系统文档选择器）选择已有文件并返回给 WebView。按页面 `accept`/`multiple` 传递选择条件；取消选择返回空结果，不能让页面一直等待。
- 写作与后台首版必须验证的输入：图片 `image/jpeg`、`image/png`、`image/webp`（含多选/逐张上传），服务帮助配置的 `.html`/`.htm` 文件。类型、大小、像素、内容安全仍由现有后端校验；安卓选择器不是安全边界。
- 不实现相机拍摄入口，不申请相机、外部存储读取、定位、通讯录或联系人权限；选文件不要求广泛存储读取权限。
- `DownloadListener` 将网页下载交给 `SiteFileDownloader`，通过 `MediaStore.Downloads` 写入系统的 `Download`。开始、完成或失败在 App 内提示。下载仅跟随同源重定向，每一跳按目标 URL 从所属 WebView Profile 取 Cookie，传输失败时清理未完成条目。正式包要求 HTTPS。
- 外站的上传/下载并非每个服务都会使用；以实际可达服务真机验证为准并逐项记录。

### 5.8 手机前端适配

- 复用现有 Vue 组件与视觉语言，先按 Q5/Q6 在真实手机 WebView 和手机浏览器对既有页面做基线检查，再修可复现的问题，不做无依据的大改版。
- 重点核验并修复以下可在源码中定位的风险区域：
  - 门厅 `/`：固定视口、`overflow: hidden`、整屏触摸滑动与屏内滚动叠加可能导致内容难到达或手势冲突；保留四屏与动效，但手机必须能滚动、点击、阅读长文和返回。
  - 登录/注册：已有移动组件；检查软键盘遮挡、错误提示、提交按钮可达、长文本/大字体与横竖屏切换。
  - 服务帮助：`100dvh` 等视口单位和 iframe 内容在旧/不同 WebView 的高度与滚动。
  - 管理端 `/admin`：当前固定侧栏网格在窄屏不适合直接使用；将导航、面板、表格（需横向滚动容器）、筛选表单、分页、弹窗和确认操作改成可操作的手机布局，桌面布局不变。
  - 写作 `/write`：已有移动组件；检查选图入口、上传进度/错误、提交成功态。
  - 主机监控与关于/碎碎念：指标网格、长文/代码块/表格、图片与横向溢出；长内容不得撑破页面。
- 手机 WebView 使用的页面不能出现整页横向滚动、长期遮盖内容的浮层、无法关闭的弹窗、被软键盘挡住的输入控件；安全区与 Android 系统栏/输入法 insets 必须处理。
- 桌面样式、路由行为、登录守卫、权限判断和后端契约保持不变。页面修复应尽量通过可复用断点/样式完成，避免复制桌面逻辑。
- 实施后把真实使用的构建、运行与验证命令补进 `docs/RUNBOOK.md`，把数据结构/接口变化补进 `docs/IMPLEMENTATION.md`；不要杜撰尚未验证的命令。

### 5.9 自动更新与域名取舍

- **更新来源**：客户端先读取 `https://gitee.com/api/v5/repos/luofengwuqi/Hundun-Server/releases?per_page=10`。Gitee 返回合法发布时以它为准，哪怕已是最新版，也不请求 GitHub；超时、不可达或没有合法发布才请求 `https://api.github.com/repos/luofengwuqi/Hundun-Server/releases?per_page=10`。每个源检查最多等待 12 秒，忽略 draft/prerelease，仅接受 `vYYYY.Q.N`（或无 `v` 前缀）的正式 Release；按版本从高到低读取清单，每个 Release 必须同时含 `hundun-update.json` 与 `hundun-server-<versionName>.apk`。
- **版本规则**：`YYYY.季度.序号`，季度取自然季度（Asia/Shanghai），序号每季度从 1 起。`versionCode = 年 * 1,000,000 + 季度 * 10,000 + 序号`，例如 `2026.4.1 → 2026040001`、`2026.4.2 → 2026040002`、`2027.1.1 → 2027010001`。Gradle 构建与客户端的 `UpdateRules` 都强制校验版本名与 `versionCode` 对应关系，禁止手工跳号或回退。
- **清单格式**（`hundun-update.json`，schema 1）：`versionCode`、`versionName`、`minSupportedVersionCode`、`sha256`、`sizeBytes`、`apkAsset`、`notes`。`apkAsset` 必须严格等于 `hundun-server-<versionName>.apk`；`sha256` 为 64 位小写十六进制；`notes` 纯文本 ≤2000 字符。当前 `minSupportedVersionCode` 基线为 `2026040001`（即 `2026.4.1`）。
- **下载校验**：从返回有效发布的源下载，下载失败不自动切源。仅允许 HTTPS 与受信主机——GitHub 为 `github.com`、`api.github.com`、`*.githubusercontent.com`；Gitee 为 `gitee.com`、`*.gitee.com`。最多跟随 5 次重定向且每跳重新校验；下载后仍校验 `sizeBytes`、`sha256`、包名、`versionCode`/`versionName` 与签名证书，写入临时文件并清理，再由 Android 系统安装器确认安装，不做静默安装。
- **更新策略**：每次冷启动自动检查一次，并支持抽屉内手动检查；最新版本高于当前版本时展示版本号、来源、更新说明和“稍后/更新”。选择稍后只记住跳过的版本号，同版本不再自动弹窗，手动检查仍可打开。低于 `minSupportedVersionCode` 时只允许更新或退出，但网络失败不把用户锁在门外。
- **域名变化**：门厅换域时更新源（GitHub/Gitee Releases）不变，新 APK 重新编译为新门厅源；旧安装会先经 Releases 发现新版本，安装后在新源重新登录。若旧安装签名或门厅源不兼容，则仍需手动安装一次指向新域的 APK。
- 旧后端 `/api/app/update` 与 `/api/app/download/{versionCode}` 仅保留兼容旧版本；`2026.4.1` 起客户端不再依赖它，换域也不再导致自动更新失联。旧 `1.1.2` Debug 包没有 Release 更新逻辑且签名不同，需卸载并手动安装一次 `2026.4.1`。

## 6. 历史兼容：旧后端更新服务契约

> **2026-12-24 起新 APK 不再调用本节的同域更新 API**；它保留在后端用于兼容旧安装，仍须满足只读公开与安全边界，但不再作为新版本发布渠道。新发布渠道见 §5.9 与 §7。

本节记录后端 2026-12-22 的实现（`backend/src/main/java/com/hundun/server/appupdate/`、`AuthFilter`、配置与测试）。若后续维护发现与现有路由冲突，应保持“公开只读查询、整数版本下载、同源 HTTPS、无用户数据”的契约，不可改变安全边界。

### 6.1 配置与目录

- 新增配置（名称可按现有 `AppProperties` 风格规范落地，环境变量必须可注入）：`ANDROID_UPDATE_DIR`，默认 `./data/android-releases`，生产由部署挂载持久目录，不放进 Git。
- 目录布局：

```text
<ANDROID_UPDATE_DIR>/
  latest.json
  hundun-server-2.apk
  hundun-server-1.apk
```

- 版本文件名由服务端按整数 `versionCode` 生成；接口不接受任意文件名或路径。禁止目录列表、符号链接逃逸和路径穿越。APK 只允许 `GET` 下载，不经过 `UPLOAD_DIR` 的 `/uploads` 公共静态映射。
- `latest.json` 字段：

```json
{
  "versionCode": 2,
  "versionName": "1.0.1",
  "minSupportedVersionCode": 1,
  "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "sizeBytes": 12345678,
  "notes": "修复手机端返回与布局问题"
}
```

约束：`versionCode` 为 1..2147483647 的整数；`versionName` 是非空短字符串；`minSupportedVersionCode` 为 0..`versionCode` 的整数；`sha256` 为 64 位小写十六进制；`sizeBytes` 为正整数；`notes` 为纯文本（不渲染 HTML/Markdown，限长，建议不超过 2000 字符）。

- 发布顺序：先把完整 APK 写入发布目录并核对哈希/大小，再原子替换 `latest.json`（同目录临时文件 + rename）。同一 `versionCode` 的 APK 不得覆盖替换；版本号只增不减。旧版本文件至少保留到下一版本发布后，确保正在更新中的客户端可完成下载。

### 6.2 公开接口

| 方法 | 路径 | 鉴权 | 响应 |
| --- | --- | --- | --- |
| GET | `/api/app/update` | 公开、无需登录 | `200` JSON 统一响应；`data` 为最新版本对象或 `null` |
| GET | `/api/app/download/{versionCode}` | 公开、无需登录 | APK 二进制流；不存在返回 `404` JSON 错误 |

只有 `GET` 可以公开；其他方法不得因前缀匹配被放行。现有 `AuthFilter` 的 `PUBLIC_PATHS` 是精确路径列表，实现时必须同时处理 `/api/app/download/{versionCode}` 的仅 GET 放行规则；不要放宽其他 `/api/*`。这两个接口不返回用户、账号或内网信息，也不依赖登录会话。

`GET /api/app/update` 正常示例（`apkUrl` 由服务端生成相对路径，客户端按配置的主站源解析）：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "versionCode": 2,
    "versionName": "1.0.1",
    "minSupportedVersionCode": 1,
    "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
    "sizeBytes": 12345678,
    "apkUrl": "/api/app/download/2",
    "notes": "修复手机端返回与布局问题"
  }
}
```

- 发布目录不存在或没有 `latest.json`：返回 `200`，`data: null`，App 视为暂无更新。
- `latest.json` 存在但格式非法、APK 缺失、大小/哈希不匹配：记录服务端错误并返回 `503` JSON；App 不阻塞进入门厅，手动检查显示更新服务暂不可用。
- `/api/app/download/{versionCode}` 仅接受正整数，返回对应已发布 APK；未找到返回 `404` JSON，不提供目录列表。响应必须包含正确 `Content-Type: application/vnd.android.package-archive`、`Content-Length`、`Content-Disposition: attachment; filename="hundun-server-<versionCode>.apk"`；JSON 查询响应不得被长期缓存，可设 `Cache-Control: no-store`。
- 不在更新流程中要求登录或接收账号凭据；网关/代理继续使用现有 HTTPS，不把更新目录直接暴露为可浏览目录。

### 6.3 实现位置与验证

- 后端更新逻辑放在独立 `appupdate` 相关类/控制器（按现有包结构命名），新增 DTO、配置校验、资源流响应与测试；不改动现有用户/服务权限逻辑。
- 使用隔离临时目录准备正常、空目录、非法 JSON、缺失 APK、哈希不符、版本号非法、路径穿越、非 GET 请求等测试夹具；实际部署目录不使用测试样例。
- 不新增数据库迁移，不新增管理后台 UI。生产发布由 Hermes/芜柒按授权操作；在真实代码完成后，把发布步骤补入 `docs/RUNBOOK.md`，配置项补入 `.env.example`/`docs/IMPLEMENTATION.md`。

## 7. 原生工程、构建与发布

### 7.1 工程与配置

- 已落地目录：`android/`（Gradle Wrapper、`app/`、单元测试）、配合现有 `frontend/` 与 `backend/` 改动；根 `.gitignore` 已排除 APK、AAB、签名材料、`android/.gradle/`、`android/local.properties` 与 `signing.properties`，保留 Gradle Wrapper。
- 应用 ID：`com.hundun.server.android`；桌面名：`Hundun Server`。首次公开版本起不改变应用 ID，否则无法同签名覆盖安装。
- 构建参数 `HUNDUN_SITE_ORIGIN`：发布构建必填，必须为 HTTPS 完整源（当前 `https://hundun.fashion/`）；主站 API 与文件站 SSO 仍从该源读取。Debug 可使用隔离本地测试源，仅 Debug 网络配置允许本机明文开发地址，Release 禁止明文与非受信任证书。
- 版本号统一在 `android/version.properties` 维护，必须满足 `YYYY.季度.序号` 与 `versionCode` 公式；Gradle 在配置阶段校验，不一致直接失败。发版前用 `node scripts/android-release.mjs next-version --write` 生成下一版本号。
- 发布签名从仓库外路径的环境变量读取：`HUNDUN_RELEASE_STORE_FILE`、`HUNDUN_RELEASE_STORE_PASSWORD`、`HUNDUN_RELEASE_KEY_ALIAS`、`HUNDUN_RELEASE_KEY_PASSWORD`；缺失时 Release 构建在 `validateReleaseConfig` 失败，绝不回退 Debug 证书。本机配置文件为 `~/.config/hundun/android-release.env`，keystore 为 `~/keystores/hundun-server-release.jks`；禁止把 keystore、口令或更新凭据提交到仓库。
- Manifest 声明 `INTERNET` 与 `REQUEST_INSTALL_PACKAGES`。系统文件选择器按所选文件授权，App 写入自己创建的 `MediaStore.Downloads` 条目。

### 7.2 交付与发布门禁

- 代码验收完成后交付：`android/` 工程、前端手机修复、文件站 SSO 桥接、GitHub/Gitee Release 更新客户端、发版脚本 `scripts/android-release.mjs`、更新后的文档、可复现的 Debug/Release 构建说明、真机验收记录。
- 小范围试用使用正式签名 APK。一加十二的验收覆盖安装、覆盖升级、返回和自动更新。
- 从 Debug 包切换到不同签名的 Release 包时，Android 要求先卸载测试包，卸载会清除该测试包内的登录态。试用分发应从首个正式签名包开始，后续保持应用 ID 和发布签名一致并递增 `versionCode`。
- 发版流程：提交并推送代码 → `prepare` 校验 APK 签名/版本/包名并生成 `hundun-update.json` → `publish --dry-run` → `publish` 同步创建 GitHub 与 Gitee Release（同一 APK 与清单），并回读公开清单核验。脚本拒绝脏工作树与非正式签名 APK；同一版本不得覆盖已发布附件，部分上传失败可加 `--resume` 补传。详细命令见 `docs/RUNBOOK.md`。
- `2026.4.1` 已提供小范围试用所需的正式图标、发布签名、生产 HTTPS 门厅和 API、双端 Release。一加十二全量验收与签名备份状态仍待确认。

## 8. 实施顺序

以下为施工阶段记录。截至 2026-12-22，第 1–7 阶段已有实现，第 8 阶段已完成文档与隔离验收；当晚生产门厅与更新 API 已上线主域名，但发布目录为空、尚无正式签名 APK，一加十二真机全量验收仍待后续完成。生产部署与回滚证据见 `docs/RUNBOOK.md` 的「2026-12-22 生产上线与主域名切换」。

1. **先交底和准备工具链**：复核当前工作区、路由和管理模块；确定安全的主分支/分支策略（按 `docs/CONTRIBUTING.md`）；准备官方 Android SDK/构建工具/Gradle Wrapper 和必要开发环境，不覆盖其他会话的改动。
2. **后端更新服务**：按第 6 节实现公开查询/下载接口、配置与测试；用临时目录验证异常输入，不改业务库表。
3. **前端基线审计与手机修复**：先用现有手机 WebView/浏览器记录每个页面的实际故障，再按 Q5/Q6 处理；先做帮助、登录注册、写作、管理布局，再回归桌面构建。任何界面修改前加载 `frontend-design` skill。
4. **安卓主站壳**：完成工程与安全 WebView、入口、加载/错误/打开外站流程、同源管理网关；验证无 JS bridge 时现有 `window.open` 流程能正确被接管。
5. **标签抽屉与导航**：实现常驻小把手、外站标签及隔离、切换/关闭、按 5.5 的返回和双击退出；处理键盘、insets、横竖屏与进程重建。
6. **文件/下载/移动端细节**：系统文件选择器验证图片和 HTML；外站下载；逐页手机回归，包括手机浏览器与 WebView 的差异。
7. **自动更新**：2026-12-24 已将更新源从同源 `/api/app/update` 迁移到 GitHub / Gitee Releases；同源接口保留作旧版兼容。
8. **全量验收与交接**：按第 9 节记录证据；补齐 `docs/RUNBOOK.md`、`docs/IMPLEMENTATION.md` 等真实命令/配置说明；把未执行项、限制和发布前阻塞写清。

## 9. 验收清单

状态口径：`通过 / 失败 / 未执行 / 受环境阻塞`。记录测试设备、系统版本、WebView 版本、环境（隔离测试或生产）、日期、证据位置和实际结果。第 9.1 节只记录已经实际执行的结果；未执行和受环境阻塞项不得被模拟器结果替代。

| 编号 | 验收项 | 可判定标准 |
| --- | --- | --- |
| A01 | 构建与安装 | Debug/Release 均可按规定配置构建；Release 缺失签名时失败而不是偷偷用 Debug 证书；一加十二可安装；应用 ID、名称、最低版本正确；仓库无密钥/发布凭据/更新包。 |
| A02 | 启动与主站 | 桌面图标打开后到达配置的主站根页；主站不显示地址栏；日志中无 Token/Cookie 泄漏；HTTPS 正常，证书错误不被跳过；无网络/5xx 能重试。 |
| A03 | 登录与会话 | 访客、普通用户、管理员都能完成对应流程；注册/登录/退出/重新打开 App/服务端吊销或过期后的提示与网页规则一致；软键盘不遮挡输入与提交；不把凭据存入原生层。 |
| A04 | 服务与帮助 | 服务列表按身份与个人权限显示；筹备中/无权/下线/错误响应正确；站内入口留在主站；帮助页面可读、可滚动、可返回；普通内容公开阅读行为不变。 |
| A05 | 抽屉与小把手 | 小把手在主站、外站、登录注册、管理、帮助、加载与错误页面均位于内容上层且可点击；抽屉默认隐藏、可展开/收起/切换/关闭；不依赖边缘滑动；不遮挡关键提交控件/输入法区域；无外站时仍可打开抽屉。 |
| A06 | 返回与退出 | 抽屉展开时返回先关闭抽屉；外站一次返回直接回门厅且标签仍在；门厅子页面先沿站内历史返回；门厅根页第一次提示、短时间内第二次退出；重开 App 回门厅根页且不恢复外站标签。 |
| A07 | 外站与隔离 | 跨域服务在 App 内外站标签打开并显示可辨认的域名/标题；不把主站会话或 Cookie 注入外站；外站不能加载主站源/借主站令牌；外站内部多窗口不会无限制造标签；同源管理网关仍使用主站管理员会话。 |
| A08 | 手机全量页面 | 用户端与管理端逐页在手机 WebView 和手机浏览器验证，包含至少一个真实手机宽度下的表格/筛选/分页/弹窗/确认操作/长文/图片；无整页横向溢出、关键内容不可达、键盘遮挡或不可关闭弹窗；桌面无回归。 |
| A09 | 文件上传 | 写作和管理端能通过系统文件选择器选取并要求图片/HTML；多选、取消、超限、格式错误和上传失败都有正确反馈；服务端校验仍生效；没有拍摄、存储读取等额外权限弹窗。 |
| A10 | 下载与动态页面 | 至少对实际可用的外站验证下载流程（若存在下载入口）及 WebView 必要行为（如 Kuma 的 WebSocket）；成功下载可找到、失败有提示；未能验证的服务/能力列入限制，不冒称通过。 |
| A11 | Release 更新清单 | GitHub 与 Gitee Release 均含同版本 APK 与 `hundun-update.json`；清单版本、哈希、大小与包名合法；公开列表与下载可读；旧后端同域更新 API 保持只读兼容。 |
| A12 | 更新流程与策略 | 应用优先检查 Gitee，有有效发布则不请求 GitHub，Gitee 不可用或无有效发布才回退 GitHub；普通更新可稍后；低于最低版本时必须更新或退出且网络失败不锁死门厅；下载校验大小/哈希/包名/版本/签名；更新须经系统确认而非静默。 |
| A13 | 设备与兼容 | 一加十二完成全部验收；记录实际 Android 与系统 WebView 版本；Mate 9 若实测则记录具体系统/WebView 与通过项，失败或修复成本过大时列为不兼容，不阻塞首版；未实测机型不承诺。 |
| A14 | 发布门禁 | APK 使用正式签名和正式图标，生产门厅、API 与双端 Release 均通过 HTTPS 访问。签名密钥与发布凭据保存在仓库外，由芜柒保管。 |
| A15 | 文件站登录 | 主站已授权账号点击 F2 后，应用内完成 SSO 并打开文件站，不出现 401；外站页面无法访问原生桥接，主站 Cookie 不注入外站；在线版仍保留弹窗表单登录。 |

### 9.1 本轮实施与验证结果（2026-12-22）

#### 生产部署更新（2026-12-22 晚间）

- `https://hundun.fashion/` 已切换到新生产实例，`www.hundun.fashion` 以 `308` 归正到主域名；`dev.hundun.fashion` 保留旧发布作为回滚入口。
- 生产更新 API 已随新后端上线并验证：匿名 `GET /api/app/update` 返回 `200` 且 `data: null`；缺失版本下载返回 `404`；前导零版本、非 GET 更新请求和 `POST` 返回 `401`。生产 `android-releases` 目录当前为空，未发布任何 APK 或 `latest.json`。
- 构建、公网探测、TLS、既有上传保留与回滚方式记录在 `docs/RUNBOOK.md`。当晚部署未执行真实账号登录回归、正式签名 APK 构建与一加十二真机验收；后续完成的正式图标替换、旧页面修复和 `1.0.1` 验证见下。正式分发前的发布门禁仍以第 7.2 节为准。

#### 图标与旧页面修复（2026-12-22 后续）

- 芜柒确认正式图标为网站 Logo（奶油底红色云朵 `Server`）。已生成多密度 `ic_launcher_foreground.png`、`ic_launcher_monochrome.png`、`ic_brand_mark.png`、`ic_launcher.png` 与 `ic_launcher_round.png`，更新自适应图标 XML 并删除旧占位矢量资源。
- 主站加载前重置加载/错误状态并发送 `Cache-Control: no-cache`、`Pragma: no-cache`，避免继续显示旧“施工中”页面；抽屉新增“刷新主站页面”，点击后收起抽屉、切回主站并重新加载当前主站地址。
- 版本号升为 `1.0.1`（构建 2）。`./android/gradlew -p android :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` 通过：27 项单测、lint 0 错误/31 警告；Debug APK 通过 `apksigner verify`。
- Android 16 模拟器（API 36，WebView `133.0.6943.137`）安装新版后打开 `https://hundun.fashion/`，成功进入新门厅且无地址栏；桌面显示新 Logo，抽屉显示主站标签、“刷新主站页面”、“检查更新”和 `v1.0.1 · 构建 2`。已验证刷新触发重新加载，以及网络超时后点“重试”恢复进入新门厅。
- Android 14 模拟器本轮因模拟网络 partial connectivity / 超时，未能稳定复验公网页面；不据此判定 Android 14 页面失败。此前隔离测试已确认其 WebView 113 不支持多 Profile。
- 正式发布签名、生产 APK 发布、一加十二真机与真实账号生产回归仍未完成；本轮改动未提交、未推送。

以下为隔离验收阶段记录（2026-12-22）。

#### 已执行检查

| 检查 | 实际命令 / 环境 | 结果 |
| --- | --- | --- |
| 后端构建与测试 | `mvn -B -f backend/pom.xml test` | 通过：16 tests，0 failures，0 errors，BUILD SUCCESS；覆盖更新服务/控制器与 `AuthFilter` 公开路径 |
| 前端生产构建 | `cd frontend && npm run build` | 通过：Vite 7.3.8，1819 modules transformed |
| Android JVM 单元测试 | `./android/gradlew -p android :app:testDebugUnitTest` | 通过。27 项，0 失败，0 错误。 |
| Android Debug 构建 | `./android/gradlew -p android :app:assembleDebug`，`apksigner verify`，`aapt dump badging` | 通过。`com.hundun.server.android`，`1.0.1`（构建 2），`minSdk 29`、`targetSdk 36`，默认入口 `https://hundun.fashion/`。最终 APK 通过验签并在 Android 16 模拟器安装，进入公网新门厅。 |
| Android lint | `./android/gradlew -p android :app:lintDebug` | 通过。0 错误、31 警告。[lint 报告](../android/app/build/reports/lint-results-debug.html) |
| Release 构建 | `./android/gradlew -p android :app:assembleRelease -PHUNDUN_SITE_ORIGIN=https://hundun.fashion/` | 显式清除四项签名变量后，`:app:validateReleaseConfig` 按预期退出 1。隔离目录用临时密钥签名时构建、`apksigner` 校验与模拟器安装均通过，APK 清单未声明 `debuggable`。 |
| 更新接口联调 | Spring、隔离发布目录与模拟器 | 匿名 GET 查询无发布时返回 `data: null`，发布后返回清单，下载字节与源 APK 一致。不存在的版本返回 404，匿名 HEAD 返回 401。 |
| Android 16 模拟器 | API 36，系统 WebView `133.0.6943.137`，手机 Chrome 133，`userdebug` 镜像 | `18088`/`18089` 为隔离浏览测试页与模拟更新源，`18090` 为联调 Vue 与 Spring 的隔离站点。以下记录具体通过项。 |
| Android 14 模拟器 | API 34，系统 WebView `113.0.5672.136`，隔离测试源，2026-12-22 | 见下 |

#### Android 16 壳与更新

- 主站加载隔离测试页，无地址栏，主站 Cookie 正常；小把手位于内容上层，抽屉默认隐藏、可展开、可关闭。
- 外站标签使用独立 Profile：外站服务器日志未出现主站 Cookie，外站 `document.cookie` 只有自身 Cookie；外站内 `window.open('/next', '_blank')` 在当前外站标签继续导航，不无限新增标签。
- 外站点击回主站源链接被拦截并提示「外站不能加载门厅页面」，未向主站源发出请求；主站同源 `window.open('about:blank', '_blank')` 管理入口留在主站 WebView 并携带主站 Cookie。
- 系统返回：抽屉展开时先收起；外站前台时一次返回回主站且标签保留；主站子页沿站内历史返回；主站根页两次返回退出，重新打开只显示主站，不恢复外站标签。
- 系统 DocumentsUI 可选择 PNG 并交给网页读取。主站和外站测试页的下载均直接写入 `Download`，内容与源文件一致。外站下载请求只带该标签自身的 Cookie。同源与跨源重定向的规则另由 JVM 单测覆盖。
- 自动更新：通过临时隔离发布目录提供同 Debug 签名的 v2 包，完成自动发现、下载、大小与 SHA-256 校验、包名/版本/签名校验、系统「安装未知应用」授权、系统安装器确认更新到 `1.0.1`（构建 2），主站 Cookie 保留。测试中修复了一个真实缺陷：读取已安装包签名时遗漏 `GET_SIGNING_CERTIFICATES`，导致同签名包被误判为签名不一致；修复后在模拟器通过。
- 更新策略：普通更新点「稍后」后同版本不再自动弹出，抽屉「检查更新」可手动重现；强制更新低于最低支持版本时只能更新/退出，下载遇到网络失败时提供「暂不更新」回到门厅。
- 最终代码在创建门厅 WebView 后、加载页面前请求关闭网页调试。在本轮 `userdebug` 系统镜像上，WebView 对临时签名 Release 也开放了调试端口。普通系统镜像上的正式包仍须复验，平台行为见第 10 节。

#### 隔离站点手机回归

- Android 16 WebView 以 412 CSS px 联调实际前后端与隔离库。匿名门厅、注册的必填校验和成功注册、普通账号的后台门禁、退出和管理员登录均已验证。联调注册使用隔离配置，正式邮箱验证码未覆盖。
- 后台七个面板均已打开并检查页面宽度。用户列表成功翻到第二页，筛选后回到第一页，可打开用户详情并返回；关于页新增弹窗可完整显示并取消。
- 后台通过系统选择器选取并保存 `.html`，启用门厅问号入口。A2 帮助页加载已保存的沙盒文档，可返回服务列表。
- 写作页用系统选择器多选 PNG，上传后成功发布，门厅碎碎念显示正文和图片。软键盘弹出时，写作输入和发表按钮可触达。
- 公开关于和碎碎念页面完成窄屏检查。主机监控与独立管理入口完成页面和错误态冒烟，隔离环境没有接入真实 Netdata 或独立管理应用。
- 模拟器 Chrome 133 复跑门厅、注册页、管理员登录、七个面板、筛选分页、帮助、写作、主机监控和网关的页面检查；1366 px 桌面视口复查后台布局。上述视口未发现整页横向溢出。

#### Android 14 模拟器已验证与限制

- 主站、抽屉、返回、文件选择器和下载监听可工作；但该机 WebView 113 不支持 `WebViewFeature.MULTI_PROFILE`，打开外站时弹出「当前系统 WebView 不支持隔离浏览」并拒绝打开。
- 该行为是安全边界：不以共享主站 Cookie/Profile 的方式降级；门厅仍可正常使用，需更新系统 WebView 后使用外站标签。Android 10+ 设备若 WebView 不支持多 Profile，也会遇到相同提示。

#### 未执行 / 受环境阻塞

- 一加十二真机全量验收：**未执行**；Mate 9 真机验收：**未执行**（Mate 9 若系统低于 Android 10 则不满足 `minSdk 29`；即使可安装，旧 WebView 不支持多 Profile 时外站标签不可用）。
- 正式门厅及更新接口联调、真实外站登录和下载、Kuma 的 WebSocket 与 Netdata 实时指标：**受环境阻塞**。当轮公网入口是施工页，隔离环境只有测试服务；当晚生产门厅与空更新接口已上线，但真实账号与真机全量联调仍未执行。
- 正式签名包、生产 APK 发布流程和普通系统镜像上的 Release 网页调试关闭验证：**未执行**。正式图标已完成替换；临时签名包及其签名文件随隔离环境清理。
- 该隔离轮次未执行 Git 提交、推送或生产部署。

#### 验收项状态

| 编号 | 状态 | 说明 |
| --- | --- | --- |
| A01 | 未执行 | Debug 和临时签名 Release 构建、安装与签名门禁已验证；正式 Release 包与一加十二安装待验 |
| A02 | 未执行 | 模拟器可进入隔离站点与公网新门厅，已验证刷新与超时重试；生产业务入口、证书错误和真机完整验证待执行 |
| A03 | 未执行 | 隔离站点注册、管理员登录、退出和普通账号后台门禁通过；正式邮件验证码、真机键盘与会话失效待验 |
| A04 | 未执行 | 隔离站点后台配置 HTML、帮助阅读与返回服务列表通过；服务状态及个人权限组合待完整验证 |
| A05 | 未执行 | 主站/外站模拟页的抽屉与小把手通过；登录、注册、管理、帮助、错误态的逐页覆盖未执行 |
| A06 | 通过 | Android 16 模拟器验证抽屉关闭、外站返回、主站历史返回、根页双击退出与不恢复外站标签 |
| A07 | 通过 | Android 16 模拟器验证独立 Profile、Cookie/存储隔离、外站禁回主站源、外站弹窗不扩增标签；Android 14 旧 WebView 安全拒绝；真实第三方服务未覆盖 |
| A08 | 未执行 | 412 px WebView 与 Chrome 的主要页面回归通过，1366 px 桌面后台布局已检查；真实设备上的完整逐页操作待验 |
| A09 | 未执行 | 系统选择器多选 PNG、上传发布、单选并上传 HTML 通过；超限、格式错误和异常链路待完整验证 |
| A10 | 受环境阻塞 | 隔离主站/外站文件落盘与 Cookie 边界通过；真实第三方服务的下载和 WebSocket 待验 |
| A11 | 通过 | 16 项后端测试覆盖公开查询/下载、无发布、非法清单/APK、路径与鉴权边界；2026-12-22 已部署生产并验证空发布返回 `data:null` 与公开鉴权边界，正式 APK 尚未发布 |
| A12 | 通过 | 隔离模拟发布完成 Debug 同签名 v1→v2 全链路，以及稍后、手动检查、强制更新网络失败恢复；生产 HTTPS 与正式签名发布未执行 |
| A13 | 未执行 | Android 16（API 36/WebView 133）与 Android 14（API 34/WebView 113）模拟器结果已记录；一加十二与 Mate 9 未实测 |
| A14 | 未执行 | 生产 HTTPS 门厅、更新 API 与空发布目录已验证，正式图标已替换；发布签名、正式签名 APK、生产 APK 发布与一加十二真机验收未完成 |

### 9.2 包内前端与手机交互（2026-12-23）

- 当轮 Debug APK 为 `1.1.0`（构建 3），约 17 MB。Vite 构建、APK 签名校验以及 Android 16 模拟器从构建 2 覆盖安装均通过。安卓单测 36 项通过，lint 0 错误、31 警告。
- Android 16 模拟器开启飞行模式并关闭 Wi-Fi 后冷启动，门厅和按需加载的登录页均可打开。恢复联网后，包内页面访问生产 `/api/health` 返回 `200` JSON。隔离的 `/api/me` 响应延迟期间，已保存测试会话的门厅仍能显示，收到响应后再更新账号信息。
- 抽屉可双向切换包内版和在线版。用临时移除 `assets/web/index.html` 的 Debug 测试包验证了完整在线回退，之后恢复正常 APK。包内的背景音乐播放通过。
- 构建 3 的第一屏在 1366、412、320、240 和 190 CSS px 下均检查了画框标题的水平和垂直居中，320、240、190 CSS px 下按单词换两行。现行布局见 §9.4。
- 使用隔离测试帖子检查第四屏的 Markdown 正文图、碎碎念配图和日志封面。大图按原长宽比显示，双图可切换，关闭和 `Esc` 可回原图入口，预览中的滚轮手势未触发门厅翻屏。
- 在主站验证把手垂直拖动、轻点开关抽屉、旋转、避让软键盘和重启后恢复位置。在独立外站标签验证共用把手位置、继续拖动和按一次返回回到主站。
- 待执行项目包括一加十二真机回归、真实生产账号的覆盖升级回归、正式签名与生产 APK 分发。

### 9.3 包内宋体与把手位置（2026-12-23）

- 首页欢迎文案修正为「欢迎来到馄饨Server。」。门厅、登录和注册共用宋体字体栈，系统缺少对应字体时加载包内 Noto Serif SC。前端锁定 `@fontsource-variable/noto-serif-sc` 版本，构建自动收集 WOFF2 分片及 [OFL 许可](../frontend/public/licenses/noto-serif-sc.txt)。
- 当轮 Debug APK 为 `1.1.1`（构建 4），约 23 MB。前端构建、APK 签名校验、36 项安卓单测和 lint 检查通过，lint 有 31 项警告。
- Android 14（WebView 113）模拟器断网后新装启动，确认欢迎文案实际使用包内宋体，登录和注册页也能离线加载该字体。新装把手位置、垂直拖动、轻点开关和重启恢复均通过。Android 16 模拟器从构建 3 覆盖安装通过，已保存的把手位置保留。

### 9.4 手机首页标题和第三屏顺序（2026-12-23）

- 手机首页标题缩小、拉开字距，居中放在插画上半部的留白。Firefox 在 190、240、320、360、412 和 720 CSS px 下验证了单行布局，155 CSS px 下验证了按单词换行。
- 第三屏在 360 CSS px 下确认「荣誉 → 在别处找到我 → 手上的工具 → 做过的事」的阅读顺序，正文可滚动到底。
- [Debug APK](../android/app/build/outputs/apk/debug/app-debug.apk) 为 `1.1.2`（构建 5），约 22 MiB。前端构建及 APK 验签通过，包内 257 个网页资源与隔离构建逐字节一致。安卓 JVM 单测 36 项通过，lint 0 错误、31 警告。
- Android 16 模拟器（WebView `133.0.6943.137`）从构建 4 覆盖安装成功，飞行模式下目视确认首页标题显示在小屋与地平线上方。一加十二真机与生产 APK 发布待验收。

### 9.5 文件站 SSO、Release 更新与抽屉底部按钮（2026-12-24）

- **401 根因与修复**：`1.1.2` 包内 `frontend/dist` 早于服务端 File Browser SSO 改动，点击 F2 后直接打开 `https://files.hundun.fashion/`，没有 `__Host-HUNDUN_FILES` Cookie，被 nginx 返回 `401 Authorization Required`。新前端在检测到原生 `HundunFileBrowser` 时把服务端签发的一次性 `action`/`code` 交给主站原生桥；`FileBrowserLogin` 在后台以 `Origin: https://hundun.fashion` POST 到 `/_hundun/sso`，校验 303、`Location: /` 与完整 Host Cookie 属性后，把 Cookie 写入隔离外站 Profile 再打开文件站。普通浏览器与在线版继续走原弹窗表单提交。
- **文件站相关测试**：新增 `FileBrowserLoginTest` 覆盖 action 白名单、路径/查询/协议拒绝、完整 Cookie 属性校验与重复 Cookie 拒绝；`UpdateRulesAndParserTest` 覆盖季度版本映射、清单 schema、Release 列表过滤、双端主机白名单与重定向策略。安卓 JVM 单测共 41 项通过（0 失败、0 错误），`npm --prefix frontend run build` 通过（1820 modules）。
- **更新迁移**：APK 不再请求 `/api/app/update`；`UpdateClient` 并行读取 GitHub/Gitee Releases，忽略 draft/prerelease，校验 tag 与清单版本一致性后取最高 `versionCode`；`UpdatePackagePreparer` 只跟随受信域 HTTPS 重定向并校验大小、SHA-256、包名、版本与签名。`UpdateClient` 在离线或单端错误时回退另一端，全部不可达时才报告检查失败。
- **版本与发布脚本**：`android/version.properties` 升为 `2026.4.1` / `2026040001`，Gradle 校验版本名与构建号一致。新增 `scripts/android-release.mjs`，提供 `next-version`、`prepare`、`publish`；`prepare` 用 `aapt dump badging` 与 `apksigner verify` 校验 Release 包并生成 `hundun-server-2026.4.1.apk`、`hundun-update.json`、`SHA256SUMS`，`publish` 同步创建双端 Release 并核验公开清单。
- **正式签名包（本地产物）**：`android/app/build/releases/2026.4.1/hundun-server-2026.4.1.apk`，21,547,129 字节，SHA-256 `5b6b0dfe38166e2520165faf9b67a118d169db27dcaaca4a676962093580ddcc`，签名证书 SHA-256 `9ef4ef23d8929307f588917a8333cbeb474afb67cf7579ed06dca7e72f4bce66`（仓库外密钥）；`aapt` 确认包名 `com.hundun.server.android`、`versionCode=2026040001`、`versionName=2026.4.1`，未声明 `debuggable`。
- 两端已正式发布 `v2026.4.1`。匿名下载的 `hundun-update.json` 和 APK 与本地产物逐字节一致，APK 均通过 SHA-256 和签名核验。下载分别经 `release-assets.githubusercontent.com` 与 `foruda.gitee.com`。[GitHub Release](https://github.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.1) · [Gitee Release](https://gitee.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.1)
- Android 16 模拟器卸载旧 Debug 包后安装正式包，正常进入 `https://hundun.fashion/` 门厅。抽屉标签列表在上方，「刷新主站页面」「切换到在线版」「检查更新」固定于底部。手动检查提示「已是最新版本」。
- 在 Android 16 模拟器上用同签名的 `2026.3.1` 隔离测试包复验覆盖升级。应用启动后从 Gitee 发现 `2026.4.1`，下载并校验 APK，取得安装权限后经系统安装器确认。Android 包管理器确认已升级到 `2026.4.1`（`2026040001`）。
- 一加十二真机全量验收、真实账号在正式包内完成 F2 文件站登录仍待执行。

### 9.6 手机端激活码与按账号授权（2026-12-30）

- `2026.4.1` 打包时使用 `b507118` 的前端，缺少 `d8d2629` 的 A6 按账号授权和 `adeb8e7` 的软件激活码面板。新版包内前端已同步这两项业务。旧版用户可从抽屉选择「切换到在线版」访问已上线的站点功能。
- 管理员从「后台管理 → 软件激活码」进入豪猫的错题本发码页。手机上可生成、复制、停用和重新启用，分别查看有效状态、设备激活状态与激活时间。请求中断后重新读取列表，避免自动重发。操作记录支持按三种激活码操作筛选。
- 用户详情在手机上并排显示服务名与授权开关。账号获准使用 A6 后可查看主机概览。后台管理与 Netdata 原面板仍要求管理员身份。
- **已通过**。前端生产构建、42 项安卓 JVM 单测、Lint（0 错误、30 警告）、Debug 包签名校验。普通 Debug 包和本次独立测试包中的 254 个网页文件均与前端构建产物逐字节一致。
- **隔离验证**。从独立测试包提取页面，以 Chromium 和模拟接口验证发码防连点、复制与手动复制提示、停用确认及取消、启用、翻页与失败重试、操作记录筛选、授权开关、A6 放行与撤权、后台拒绝访问和 F2 主站消息。320、360、368、390、412、720、899 CSS px 的激活码页面均无横向溢出。1366 px 下保留桌面表格。
- **正式包**。WuQiServer 通过 SSH 从 FMB 取回原签名文件并以权限 `0600` 保存。使用源码 `f4a3f01` 构建，证书指纹与 `2026.4.1` 一致，正式包内 254 个网页文件与前端生产构建逐字节相同。
- **发布**。APK 为 21,551,228 字节，SHA-256 为 `814cf133b0f5ce4fd1382a0ce520582abf9c4a248ac6f85edb2c4e68e176b639`。Gitee 的公开 APK 和清单均与本地文件逐字节相同，GitHub 的公开 Release API 返回的附件 SHA-256 均与本地一致。最低支持构建为 `2026040001`。[GitHub Release](https://github.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.2) · [Gitee Release](https://gitee.com/luofengwuqi/Hundun-Server/releases/tag/v2026.4.2)
- **覆盖升级**。Android 16 模拟器通过 adb 完成正式包覆盖安装，并单独复验旧版从 Gitee 发现、下载和校验更新，经系统安装器确认后升级到 `2026.4.2`。两次覆盖升级均保留首次安装时间。
- **待验**。一加十二真机、真实账号发码和文件站登录尚未验收。独立测试包 `com.hundun.server.android.preview` 可与正式版并装，登录状态独立。

### 9.7 公网与内网线路（2027-01-01）

- **使用**：连接可信局域网，打开抽屉「访问线路」，选择内网门厅并确认。门厅重新载入，按当前线路登录，再从第二屏进入服务。保持「包内版」可使用新版 App 的服务桥；「在线版」行为仍以站点已部署的网页为准。离开内网后从抽屉切回公网。
- **服务选路**：复用主站 `493203a` 的 `lan_url` 和账号授权。F2 内网走独立文件站网关，在外站 Profile 写入 `HUNDUN_FILES_LAN`，不跳公网。A7 内网直达，公网走 `HUNDUN_MAGPIE` 的 HTTPS SSO。服务是否可见以及是否允许打开仍由服务端决定。
- **已验证**：WuQiServer 上两条内网门厅的健康接口均返回 200。47 项安卓 JVM 单测、10 项后台入口契约测试通过，Lint 0 错误、30 警告。以正式 APK 提取的页面和模拟接口通过 6 项 Chromium 回归（双线路选路、授权拒绝、内网地址编辑、旧桥和普通网页兼容）。包内 254 个网页文件与前端生产构建逐字节一致。
- **正式包**：`2027.1.1`（`2027010001`），21,562,668 字节，SHA-256 `af193fabd0e96f2970ed71d32e3aa91f2446129479135c4a7932cc80219e8c2d`。签名证书与 `2026.4.2` 一致，最低支持构建仍为 `2026040001`。
- **发布**：双端 `v2027.1.1` 均指向 `4d7ec47`，公开 APK 与更新清单均已下载并与本地产物逐字节核对。[GitHub Release](https://github.com/luofengwuqi/Hundun-Server/releases/tag/v2027.1.1) · [Gitee Release](https://gitee.com/luofengwuqi/Hundun-Server/releases/tag/v2027.1.1)
- **待验**：本轮未在 Android 模拟器或一加十二上安装；真实账号的内网 F2、Magpie 和覆盖升级待验。未部署生产站点。

### 9.8 Gitee 优先更新（2027-01-01）

- **已验证**：新增 6 项更新客户端单测，覆盖 Gitee 正常时不请求 GitHub，以及超时、空列表、无效清单和双端不可达等情况。全量安卓 JVM 单测 53 项通过，Lint 0 错误、30 警告，Debug APK 构建及签名校验通过。
- **正式发布**：`2027.1.2`（`2027010002`）沿用 `2027.1.1` 的签名，包内 254 个网页文件与生产构建逐字节一致，最低支持构建仍为 `2026040001`。APK 为 21,560,820 字节，SHA-256 为 `f0b5eb6115f60ec3e2883ab580de48be7df94a2766b0f2340f3026475f6e1270`。
- **双端回读**：两端公开 Release 列表均出现 `v2027.1.2`，标签指向 `c8828fc`；匿名下载的 APK 和更新清单与本地产物逐字节一致，APK 均通过签名校验。[Gitee Release](https://gitee.com/luofengwuqi/Hundun-Server/releases/tag/v2027.1.2) · [GitHub Release](https://github.com/luofengwuqi/Hundun-Server/releases/tag/v2027.1.2)
- **待验**：未在真机上验证国内网络更新。旧 `2027.1.1` 仍走旧策略，安装 `2027.1.2` 后才使用 Gitee 优先。未部署生产站点。

## 10. 参考资料与现有实现入口

本地依据：

- [项目工程与授权规范](../AGENTS.md)
- [运行说明与当前部署现状](RUNBOOK.md)
- [决策台账](DECISIONS.md)
- [安卓构建与入口配置](../android/app/build.gradle.kts)、[版本号](../android/version.properties)、[WebView Activity](../android/app/src/main/java/com/hundun/server/android/MainActivity.kt)
- [文件下载](../android/app/src/main/java/com/hundun/server/android/files/SiteFileDownloader.kt)、[更新客户端](../android/app/src/main/java/com/hundun/server/android/update/)、[服务端更新实现](../backend/src/main/java/com/hundun/server/appupdate/)
- [前端路由](../frontend/src/router/index.js)、[请求封装](../frontend/src/api/http.js)、[会话存储](../frontend/src/api/session.js)
- [门厅视图](../frontend/src/views/HomeView.vue)、[管理布局](../frontend/src/views/admin/AdminLayout.vue)、[服务帮助](../frontend/src/views/ServiceHelpView.vue)、[移动写作](../frontend/src/views/write/WriteMobile.vue)
- [后端鉴权公开路径](../backend/src/main/java/com/hundun/server/auth/AuthFilter.java)、[应用配置](../backend/src/main/java/com/hundun/server/common/AppProperties.java)

技术参考（以官方文档为准，实际 API 能力需在目标手机验证）：

- [Android WebView 概览](https://developer.android.com/develop/ui/views/layout/webapps/webview)
- [WebChromeClient 多窗口与文件选择回调](https://developer.android.com/reference/android/webkit/WebChromeClient)
- [WebViewClient 导航拦截](https://developer.android.com/reference/android/webkit/WebViewClient)、[WebSettings](https://developer.android.com/reference/android/webkit/WebSettings)
- [AndroidX WebView Profile](https://developer.android.com/reference/androidx/webkit/WebViewCompat#setProfile(android.webkit.WebView,java.lang.String))、[MediaStore.Downloads](https://developer.android.com/training/data-storage/shared/media)
- [WebView 调试开关](https://developer.android.com/reference/android/webkit/WebView#setWebContentsDebuggingEnabled(boolean))、[Chromium 测试镜像的默认调试行为](https://chromium.googlesource.com/chromium/src/+/HEAD/android_webview/docs/net-debugging.md)
- [Android 应用签名](https://developer.android.com/studio/publish/app-signing)、[PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller)、[REQUEST_INSTALL_PACKAGES](https://developer.android.com/reference/android/Manifest.permission.REQUEST_INSTALL_PACKAGES)
- [Android minSdk 与目标 SDK](https://developer.android.com/guide/topics/manifest/uses-sdk-element)
- [Vite 7 迁移与默认构建目标](https://v7.vite.dev/guide/migration)

## 附录 A：访谈原答摘录

仅收录芜柒在本次安卓端访谈中的原话（保留相关部分），用于追溯决定来源；技术推理由第 2、5、6 节给出。

- 第 1 轮：
  - `1 面向用普通 Wi-Fi 或移动数据即可访问的手机用户 站点入口hundun.fashion（以后有概率会换掉）`
  - `2 这个不上架应用商店 小范围使用`
  - `3 没问题`
  - `4我建议是的 现在比较大的一个问题是网页端在手机上前端体验不太好 需要相当于是把网页端搬到手机端上面`
- 第 2 轮：
  - `5 使用现有的 除非你有信心做的更好`
  - `6 暂时保留吧（除非你有信心做的更好）`
  - `7 好`
  - `8 apk能套壳浏览器吗`
  - `9建议一次性完成搬迁`
  - `10 我的手机是一加十二 应该使用者的手机都是2020年以后的`
- 第 3 轮：
  - `8 默认浏览器在 App 上方打开 这个可以用套壳的浏览器吗`
  - `10 如果向下兼容有什么后果吗`
  - `11 图标正在重置 暂不定`
  - `12 建议能自动更新`
  - `13 可以`
- 第 4 轮：
  - `8A 可以分标签 但是我希望标签像是一个抽屉一样可以隐藏`
  - `8B同意`
  - `10A我最老的手机是mate9 如果适配成本过大则不再向下兼容`
  - `11A 同意`
  - `12A 同意`
- 第 5 轮：
  - `10B 同意`
  - `14A 同意 小把手是对的 默认在所有页面的上层`
  - `14B 按返回的情况：1在主站 返回两次退出应用 2在外站（如file brower这种）退出一次到主站`
  - `15 更新包建议就在hundunServer的生产环境（服务器）里某处提供 并提供下载的api接口`
- 第 6 轮：
  - `14C 同意，15A 同意，15B 同意，15C 不独立了 因为我也就这一个域名 yirongjurongyisunjusun`
