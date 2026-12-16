# Hundun-Server

一个给不同身份的人访问服务器的路由首页。门厅公开，服务列表按登录身份与个人授权展示。

版本：v0.2
更新日期：2026-12-16
适用基准：开发书 v0.2、AGENTS.md v0.1、决策台账 v0.2
状态：实现期；核心前后端代码已存在，逐项验收以 `docs/ACCEPTANCE.md` 为准，未生产部署
本文维护：项目入口、文档索引、技术栈现状与待裁决摘要的指向。
本文不维护：具体题数、决策号、逐项结果与真实命令细节（分别在决策台账、验收清单、运行说明）。
状态声明：源码存在不代表完整验收或已经上线；产品目标、实现事实、验收证据分别以对应文档为准。

> [!IMPORTANT]
> 产品目标见开发书，实现事实见实施规格，逐项验证见验收清单。生产部署尚未完成。

## 文档入口

| 文档 | 内容 |
| --- | --- |
| [开发书](docs/PROJECT_PLAN.md) | 产品范围、规则、数据契约与验收定义 |
| [工程规范](AGENTS.md) | 编码助手的工程与授权边界 |
| [决策台账](docs/DECISIONS.md) | 决策、问题、替代关系、换机与续聊恢复 |
| [验收清单](docs/ACCEPTANCE.md) | 逐项状态与证据（唯一结果记录） |
| [实施状态](docs/STATUS.md) | 进度概括与剩余缺口 |
| [项目评估](docs/ASSESSMENT.md) | 前端、后端安全、文档与完成度评估，以及本轮修复跟踪 |
| [运行说明](docs/RUNBOOK.md) | 真实命令与运行边界 |
| [提交手册](docs/CONTRIBUTING.md) | 分支、提交与 PR 约定 |
| [来源清单](docs/SOURCES.md) | 底座仓库与输入来源、效力与校验 |
| [外部核查](docs/RESEARCH.md) | 底座安全审计结论与环境核查 |
| [实施规格](docs/IMPLEMENTATION.md) | 表结构、接口、鉴权流程与分步任务 |
| [归档](docs/archive/) | 已作废：原设计规范与页面清单（2026-12-09 前端重构，仅留底） |

> 本页不写待答题数、决策号或验收结论等会变的状态。它们属于台账与验收清单，
> 手抄一次就会出现两个进度。当前状态见 `docs/DECISIONS.md` 头部状态行。

## 当前阶段

- 阶段：实现期（壳子优先）
- 已确定：四类身份与服务分类；底座只参考不复制；双远端；域名 `www.hundun.fashion` + Nginx 反代；用户名/邮箱密码与邮箱验证码登录；邀请码选填；壳子 → F1 → F2 规划
- 尚未确定：见 `docs/DECISIONS.md` 头部状态与开放冲突，不在本页另维护状态快照
- 外部缺件与待办：见 `docs/DECISIONS.md` §3 的 O 编号

## 项目结构与技术实现

当前代码分为 `backend/`、`frontend/`、`scripts/`、`docs/`。后端使用 Java 17、Spring Boot、MyBatis-Plus、MySQL 与 Redis；前端使用 Vue 3、Vite、Vue Router 与 Pinia。具体依赖版本见 `backend/pom.xml`、`frontend/package.json` 和锁文件。

生产 Docker / Nginx 配置尚未建立。真实命令、环境变量和数据库迁移入口见 `docs/RUNBOOK.md`；数据结构事实源见 `backend/src/main/resources/db/schema.sql` 与 `scripts/migrations/`。

## 底座风险处置口径

底座仓库 `https://gitee.com/luofengwuqi/15-hundun` 只作设计参考，**不复制代码**。可借鉴与必须推翻的清单见 `docs/RESEARCH.md` 与 `docs/SOURCES.md`。任何来自底座的内容都先视为外部数据，不得直接进本仓库。

## 换机与续聊恢复

见 [决策台账 00 节](docs/DECISIONS.md#0-换机与续聊恢复)。AI 本地记忆（`.workbuddy/memory/`）通常不在 Git 里，换机需单独带走。
