# Phase 4B — TASK 2：机构级风控绩效总览驾驶舱（`HomePage.vue`）与饱满沙箱时序数据

> **所属阶段**：Phase 4B（首页驾驶舱重塑 + 2A 饱满演示数据扩充）
> **前置依赖**：TASK 1（双主题引擎、`KpiMetricStrip`、`FinanceChart` 升级就绪）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **重塑 `apps/risk-portal/src/pages/HomePage.vue` 为机构级风控绩效总览驾驶舱**：
   - **顶层 KPI 指标带**（使用 `KpiMetricStrip`）：汇总展示受管组合数、总资产规模（亿元）、当日监控预警/超限数、五级分类关注及以下占比、数据质量健康度（随 `capabilities` 自动隐藏未启用切片的指标卡）。
   - **中层双栏主视觉图表**（使用 `FinanceChart`）：左栏“近 30 交易日代表组合净值与超额收益走势折线图”，右栏“风险监控预警级别分布 / 压测轻中重度冲击对比柱状图”，支持点击图例交互与空态优雅兜底。
   - **底层动态扩展卡片网格**：自动承接后端已启用切片注册的 `DashboardWidgetExt` 卡片（`dq-health`、`monitoring-overview`、`fivelevel-summary`、`threelist-summary`、`performance-summary`、`stresstest-summary`），每张卡片提供一键直达对应业务页的快捷入口。
2. **新增饱满合成演示种子数据（2A，不破坏既有种子主键与 `phase3-suite` 对账基准）**：
   - 后端新增 `deploy/docker/initdb/mysql/07_phase4b_rich_demo_seed_mysql.sql`（幂等 `INSERT IGNORE`）：扩充至 20+ 演示组合元数据关联、多条监控指标与整改/日志记录、多条压测情景与历史任务。
   - 后端新增 `deploy/docker/initdb/clickhouse/07_phase4b_rich_demo_seed_clickhouse.sql`：
     - 写入 **20 个演示组合**（`dwd_ptl_info`）与 **30+ 演示标的**（`dwd_ast_info`），覆盖多种策略、部门与 `Array(String)` 代销机构；
     - 写入 **45 个连续交易日**的 `tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`dwd_mkt_curve_quote` 与 `li_isup_point_val`（含正常/预警/审批/违规分布），自动触发 Phase 4A 物化视图 `ads_*` 聚合；
     - 写入多条 `tag_five_classify`、`tag_three_summary`/`tag_three_list` 与 `tag_st_port_ind_value`/`tag_st_port_ind_value_exp`（含真实可读 `CALC_PROC` 公式），让全站图表与虚拟滚动表格呈现饱满的真实生产观感。

### Out-of-Scope（本 Task 严禁触碰）
- 不修改后端任何 Java 业务代码或 `tools/reconciliation-tool/fixtures/phase3-suite/`。
- 不修改其他 17 个业务页（留给 TASK 3）。

---

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`
- **修改** `apps/risk-portal/src/pages/HomePage.vue`
- **新增** `apps/risk-portal/tests/homeDashboard.test.ts`

### 后端仓库 `risk-platform-backend/`
- **新增** `deploy/docker/initdb/mysql/07_phase4b_rich_demo_seed_mysql.sql`
- **新增** `deploy/docker/initdb/clickhouse/07_phase4b_rich_demo_seed_clickhouse.sql`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4B-2-01 | 正常/前端 | 分别在 `full` 与 `lite` `capabilities` 下渲染 `HomePage.vue` | `full` 完整展示 KPI 带 + 双栏主图 + 全部切片卡片；`lite` 自动隐藏禁用切片卡片且布局不留白洞 |
| T4B-2-02 | 正常/种子 | 在 Docker 沙箱重置执行 `07_phase4b_rich_demo_seed_*.sql` | 零语法/非空/主键冲突报错，曲线图展示 45 天连续趋势，表格展示 20+ 组合 |
| T4B-2-03 | 回归/对账 | 执行 `reconciliation-tool` `phase3-suite` | 4 组域对账保持 100% `PASS` |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
cd F:\company\risk-platform-ui
pnpm -r test
cd F:\company\risk-platform-backend
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json
```