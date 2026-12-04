# Hundun Server 前端

身份感知的服务器路由首页。本目录当前只包含**骨架 + 登录页**，视觉 token 一律以 `docs/DESIGN.md` 为准。

## 技术栈

Vue 3.5（Composition API，**不用 TypeScript**）+ Vite 7 + Vue Router 4 + Pinia 3。

## 跑起来

```bash
cd frontend
npm install
npm run dev        # http://localhost:5577
```

- 开发端口 **5577**，`/api` 由 Vite 代理到后端 `http://localhost:5757`。
- `npm run build` 产出 `dist/`；`npm run preview` 本地预览构建结果。
- 后端未启动时，提交登录会提示「连不上服务器」，属预期。

## 环境变量

复制 `.env.example` 为 `.env.local`（已被根 `.gitignore` 忽略）：

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE` | `/api` | 接口前缀；开发期走 Vite 代理 |
| `VITE_SMTP_ENABLED` | `false` | `false` 时登录页「验证码」Tab 置灰并提示「暂未开启」 |

> 后端就绪后，SMTP 能力应改为由服务端接口下发（SMTP 未配置必须优雅降级），不要再依赖前端写死。

## 已实现 / 未实现

- 已实现：`/login` 三 Tab（用户名 / 邮箱 / 验证码）、表单校验、错误与加载态、密码显隐、Toast、注册入口、响应式布局。
- 已实现：`/register` 仅为占位页（本轮不做注册页），`/` 暂时重定向到 `/login`。
- 未实现：首页服务网格、管理页、真实接口联调（后端未开工）。

## 目录

```text
src/
├── api/          # fetch 封装、会话 token、auth 接口
├── assets/brand/ # logo 副本，源文件在 docs/assets/
├── components/   # 品牌区、登录表单、手绘波浪线、印章
├── router/
├── stores/       # auth / toast
├── styles/       # tokens.css（DESIGN.md 的 CSS 变量）与 base.css
└── views/        # LoginView、RegisterPlaceholder
```

## 备注

- `docs/IMPLEMENTATION.md` 的目标包管理器写的是 pnpm；本轮任务要求 `npm install`，因此锁文件为 `package-lock.json`，待规格侧裁决后再统一。
- `src/assets/brand/*.svg` 是 `docs/assets/` 的副本，改 Logo 时两边同步。
