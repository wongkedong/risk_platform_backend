# Phase 4B — TASK 3：核心业务前台 17 页信息密度与交互下钻精修

> **所属阶段**：Phase 4B（4 大业务域工作台统一精修，3B 聚焦业务前台）
> **前置依赖**：TASK 1、TASK 2 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
在不改变任何后端接口契约与权限/能力守卫的前提下，用统一的设计语言和通用件（`KpiMetricStrip`、`DetailDrawer`、`FinanceTable`、`FinanceChart`、`QueryFilterBar`）精修 `apps/risk-portal/src/pages/` 下 4 大业务域：

1. **主数据域（`masterdata/` 5 页）**：
   - `PortfolioListPage.vue` & `AssetListPage.vue`：顶部增加 `KpiMetricStrip`（组合/标的规模与状态统计）；点击行弹出 `DetailDrawer` 展示基础属性、数组标签（代销机构/销售区域）与赎回计划，替代粗糙的纯表单弹窗。
   - `ClassRulePage.vue`、`LabelSystemPage.vue`、`BenchmarkCurvePage.vue`：优化左右分栏比例（树/列表 280px 固定宽 + 右侧自适应）、收益率曲线图启用双主题自适应与期限点悬浮精准数值。
2. **风险监控、五级与三单域（`monitoring/` 3 页 + `fivelevel/` 1 页 + `threelist/` 1 页）**：
   - `MonitoringOverviewPage.vue`：顶部风险 KPI 摘要条 + 趋势/分布图联动下方穿透表（点击告警级别过滤明细）。
   - `IndicatorConfigPage.vue` & `RectifyAndLogPage.vue`：统一 Tab 切换样式、状态语义色（`StatusTag`）与整改详情抽屉。
   - `FiveLevelWorkbenchPage.vue` & `ThreeListPage.vue`：针对宽表（如 166 列 `tag_five_classify`）增加**字段分组快捷切换**（核心概览 / 风险评级 / 交易对手与增信 / 全部列）并冻结首两列（资产代码/名称），批注与历史快照统一收进右侧 `DetailDrawer`。
3. **绩效归因域（`performance/` 4 页）**：
   - `WinRateAnalysisPage.vue` & `AttributionPage.vue`：顶部收益/回撤/夏普/胜率 KPI 条 + Brinson/Campisi 拆解柱状图与明细表上下紧凑联动。
   - `CompetitionGroupPage.vue` & `PortfolioReportPage.vue`：同业排名高亮当前组合与分位条；报告安全预览抽屉排版精修（清晰层级、严禁裸 `v-html`）。
4. **压力测试域（`stresstest/` 3 页）**：
   - `StressConfigPage.vue` & `StressTaskPage.vue`：冲击参数表单分组卡片化；任务列表内嵌直观的 SSE 实时阶段进度条（`QUEUED` → `LOADING` → `CALCULATING` → `SUCCEEDED`）。
   - `StressResultPage.vue`：顶部**轻度 / 中度 / 重度三档冲击对比卡片** + 组合/资产穿透表 + 点击任意指标值弹出 **`CALC_PROC` 计算公式可解释性步骤抽屉**（代码等宽字体高亮公式与代入数值）。

### Out-of-Scope（本 Task 严禁触碰）
- **严禁修改 `packages/datamid-admin` 源码（3B）**。
- 严禁修改任何 API URL、权限码或 `capabilities` 路由守卫逻辑。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-ui/apps/risk-portal/src/pages/`：
- **修改** `masterdata/`（5 页）、`monitoring/`（3 页）、`fivelevel/FiveLevelWorkbenchPage.vue`、`threelist/ThreeListPage.vue`、`performance/`（4 页）、`stresstest/`（3 页）
- **更新** `apps/risk-portal/tests/`（补充 `DetailDrawer`、宽表列分组与 `CALC_PROC` 抽屉交互断言）

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4B-3-01 | 正常/交互 | 在组合页点击行打开 `DetailDrawer`，在五级分类页切换宽表列分组 | 抽屉数据完整、宽表列切换流畅无横向错位 |
| T4B-3-02 | 正常/可解释性 | 在 `StressResultPage` 点击指标值打开 `CALC_PROC` 抽屉 | 等宽清晰展示计算公式与步骤说明，三档对比卡片数据一致 |
| T4B-3-03 | 回归 | 运行全量前端单测（含 `masterdata`/`monitoring`/`performance`/`stresstest`） | 100% 通过，零控制台警告与类型错误 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
```