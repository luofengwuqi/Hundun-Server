# `docs/prd/` — 编号证据链

版本：v0.1
更新日期：2026-12-03
适用基准：开发书 v0.1、决策台账 v0.1
状态：占位与交接说明；编号证据链尚未建立
本文维护：本目录的推荐结构与交接边界。
本文不维护：需求正文、来源快照、访谈记录（均由 `prd-creator` 建立）。
规划态声明：下列文件名是目标结构，不代表对应文件已经存在。

本目录由 `prd-creator` 维护，本文件只作占位与交接说明，不写需求正文。

## 推荐结构（重档）

```text
00-CONTEXT.md                 入口：当前状态、换人接手说明、历轮前情
01-SOURCE-REVIEW.md           来源比对：条款 → REQ / GAP，冲突与缺口
02-DECISIONS-AND-QUESTIONS.md 决策台账：D / Q，含访谈树（事实源）
03-PRD-DRAFT.md               PRD 正文（当前版，从 02 推导）
03-PRD-DRAFT-v<版本>-archive.md 旧版归档
04-INTERVIEW-LOG.md           访谈原答（02 的证据）
05-RESEARCH.md                外部核查 E 编号
07-CHANGE-IMPACT-<来源>.md    单次变更的影响分析
08-CLIENT-CONFIRMATION.md     对外核实单，待回签
sources/                      原件快照 + manifest.json
models/                       模拟脚本、数据、结果
```

数字前缀锁定阅读顺序，这个顺序有依赖含义，不要随意重排。

## 与 `docs/PROJECT_PLAN.md` 的关系

**两者不要同时维护两份产品范围。** 二选一：

- 本目录的 `03-PRD-DRAFT.md` 是正文 → `PROJECT_PLAN.md` 不建，或只作为指向它的索引。
- `PROJECT_PLAN.md` 是正文（开发书形态）→ 本目录只放来源快照、决策台账与访谈记录，
  不再写一份 PRD 正文。

无论哪种，`docs/DECISIONS.md` 与 `docs/ACCEPTANCE.md` 的分工不变：台账管决策，
验收清单管逐项结果，正文只管定义。

对外核实单二选一：走脚手架路线用根目录 `docs/CLIENT-CONFIRMATION.md`，
走本目录编号链用 `08-CLIENT-CONFIRMATION.md`；两处不得同时写内容。
若因交接同时存在，根目录文件只保留一行指向。

## 下一步

使用 `prd-creator` skill 生成完整证据链；它会按证据风险判档并建立编号体系。
立项期的结构与事实源约定由 `start-vibecoding` 负责，工程规则由 `agents-md` 负责。
