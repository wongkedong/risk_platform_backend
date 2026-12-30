# Phase 3D — TASK 3：压测结果分析、`CALC_PROC` 可解释性下钻、导出与首页卡片

> **所属阶段**：Phase 3D（结果分析读模型、流动性视图与异步导出）
> **前置依赖**：TASK 1、TASK 2 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `features/stresstest/result/` 实现基于 ClickHouse 6 张读模型的薄适配查询层（显式绑定 `@Qualifier("clickHouseJdbcTemplate")`，严禁 `SELECT *`）：
   - **组合级结果**：查询 `tag_st_port_ind_value`（72 列显式投影核心指标，保留 `AVG_REMAIN_DURAION_CTH`、`P_INVESTER_PERCENT`、`I_INVESTER_PERCENT`），结合 `MasterDataReadContract` 补全组合名称与管理人。
   - **资产级穿透明细**：分页查询 `tag_st_asset_ind_value`（57 列显式投影，保留 `OUPON_SPECIES`）。
   - **可解释性计算过程钻取**：按 `(testId, portId, indId)` 查询 `tag_st_port_ind_value_exp`，透出 **`CALC_PROC`** 计算过程与层级拆解。
   - **日频/静态指标与流动性风险**：查询 `tag_st_tag_daily_result`（注意 `VALID_DATE` 为 `DateTime`）、`tag_st_tag_static_result` 与 `tag_ptl_liquidity_risk`（82 列显式投影）。
2. **统一异步导出与报告汇总**：接入 `platform/export/StreamExportWriter` 与 `export_task`（保留 `REUSLT_FILE`），支持按 `testId` 导出组合+资产压测明细（含 CSV 公式注入防护）。
3. **注册 `DashboardWidgetExt`**：贡献压测概览首页卡片（`widgetId="stresstest-summary"`，`order=30`），展示最近一次压测任务状态与最差冲击组合，随 `features.stresstest.enabled` 自动显隐。

### Out-of-Scope（本 Task 严禁触碰）
- 不对任何 `tag_st_*` 或 `tag_ptl_liquidity_risk` 表执行写操作（写入仅归 TASK 2 执行引擎）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/stresstest/`：
- **新增** `result/`（`StressResultRepository.java`、`LiquidityRiskRepository.java`、`StressResultService.java`、`StressResultController.java`）
- **新增** `guard/StressTestDashboardWidget.java`（实现 `DashboardWidgetExt`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/stresstest/StressResultSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/stresstest/results/...`）
- `GET /results/{testId}/portfolios`（组合级结果列表 + 摘要）
- `GET /results/{testId}/assets`（分页资产级穿透明细，支持按 `portId`/`secId` 过滤）
- `GET /results/{testId}/explain?portId=...&indId=...`（返回 `CALC_PROC` 可解释性过程）
- `GET /results/liquidity?portId=...&bizDate=...`（流动性风险读模型）
- `POST /results/{testId}/exports`（提交异步导出任务返回 `AsyncReceipt`）

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3D-3-01 | 正常 | 查询 `testId` 组合级、资产级结果及 `CALC_PROC` 计算过程 | 列投影准确，无 `SELECT *`，`BigDecimal` 精度完整 |
| T3D-3-02 | 正常 | 查询 `tag_st_tag_daily_result`（`DateTime` 过滤）与 `tag_ptl_liquidity_risk` | 类型绑定无异常，返回标准 `PageResult` |
| T3D-3-03 | 正常/异步 | 发起 `POST /api/v1/stresstest/results/{testId}/exports` | 写入 `export_task` 返回 `taskId`，在下载中心可查 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="StressResultSliceTest,ArchitectureGatesTest"
```