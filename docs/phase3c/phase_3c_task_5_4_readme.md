# Phase 3C — TASK 5：前端 4 个核心绩效页面、动态路由挂载与双仓库 README 维护

> **所属阶段**：Phase 3C 收口验收（前端核心链路 + 全量验证 + 文档同步）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `apps/risk-portal/src/pages/performance/` 落地 **4 个核心页面**（沿用现有 `shared-ui` 的 `<FinanceTable>`、`<FinanceChart>`、`<QueryFilterBar>`、`<ImportExportBar>`、`useTablePreference`，不做全站视觉精修）：
   - `WinRateAnalysisPage.vue`（组合绩效与胜率分析：组合/日期筛选、核心 KPI 摘要、净值/收益/回撤 `<FinanceChart>` 折线图、胜率指标 `<FinanceTable>`）
   - `AttributionPage.vue`（收益分解与归因：Brinson / Campisi / 资产贡献 Tab 切换、柱状/拆解图、MySQL `tm_campisi_mapping` 映射配置抽屉、异步重算触发按钮）
   - `CompetitionGroupPage.vue`（同业竞争组对比：同业组列表、成员排名对比表、内置“规模分档配置”抽屉对接 `user_scale_config`）
   - `PortfolioReportPage.vue`（组合报告工作台：面板/模板/历史报告快照列表、安全渲染预览【严禁裸 `v-html`，使用白名单净化文本/安全组件】、评论抽屉与异步导出）
2. 在 `apps/risk-portal/src/router/` 按 `capability: performance` 与权限码（`performance:*:view`）动态挂载 4 条路由。
3. 编写 `performancePages.test.ts` 前端页面渲染、XSS 安全渲染与能力裁剪单测。
4. **维护双仓库 `README.md`**：
   - 更新 `risk-platform-backend/README.md`：记录 `features.performance.enabled` 开关、Phase 3C 增量瘦身表计数、归因表锁定口径及跳过的遗留表清单。
   - 更新 `risk-platform-ui/README.md`：补充 Phase 3C 新增的 4 个核心绩效页面路由与权限码。

### Out-of-Scope（本 Task 严禁触碰）
- 不开发老 `ptlreport` 的拖拽排版画布编辑器。
- 不对 Phase 2/3A/3B 既有页面做全站视觉改版。

---

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`
- **新增** `apps/risk-portal/src/api/performanceApi.ts`
- **新增** `apps/risk-portal/src/pages/performance/`（`WinRateAnalysisPage.vue`、`AttributionPage.vue`、`CompetitionGroupPage.vue`、`PortfolioReportPage.vue`）
- **修改** `apps/risk-portal/src/router/index.ts` & `guards.ts`
- **新增** `apps/risk-portal/tests/performancePages.test.ts`
- **修改** `README.md`

### 后端仓库 `risk-platform-backend/`
- **修改** `README.md`

---

## 3. 详细技术规格

### 3.1 路由、切片能力与权限码映射
- `/performance/winrate` → `capability: performance` + `permission: performance:winrate:view`
- `/performance/attribution` → `capability: performance` + `permission: performance:attribution:view`
- `/performance/competition-groups` → `capability: performance` + `permission: performance:group:view`
- `/performance/reports` → `capability: performance` + `permission: performance:report:view`

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3C-5-01 | 正常 | 渲染 4 个核心绩效页面并验证 Mock API 交互（趋势图、Tab 拆解、分档抽屉、异步导出） | 无控制台报错，虚拟滚动与图表自适应正常 |
| T3C-5-02 | 边界/开关 | 模拟 `capabilities` 不含 `performance` | 侧边栏自动隐藏绩效菜单，直访被守卫拦截跳转 `/403` |
| T3C-5-03 | 安全 | 报告预览页传入含 `<script>` 的模拟 HTML | 不执行任何脚本，安全渲染文本 |
| T3C-5-04 | 文档 | 复核双仓库 `README.md` | 与 Phase 3C 实际开关、路由、增量表清单完全一致 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
# 1. 前端全量类型检查、规范检查、单测与生产构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build

# 2. 后端全量回归与架构门禁
cd F:\company\risk-platform-backend
mvn clean verify
```