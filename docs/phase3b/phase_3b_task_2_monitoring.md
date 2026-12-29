# Phase 3B — TASK 2：`features/monitoring` 运行查询（概览/分析/整改/日志）与首页卡片

> **所属阶段**：Phase 3B（监控运行跟踪侧）
> **前置依赖**：TASK 1（`features/monitoring` 切片与配置侧完成）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `features/monitoring/runtime/` 下实现 4 个运行跟踪子域：
   - **监管概览（`overview`）**：读取 CK 只读表 `li_isup_point_val`、`dwd_risk_appetite`（月分区 `toYYYYMM(VALID_DATE)`）聚合预警/审批/违规计数与趋势数据，接入八段式缓存（TTL 5min，随 `EVENT_MONITORING_RULE_CHANGED` 或平台日推进失效）。
   - **风险分析（`riskanalyze`）**：读取 CK 只读表 `li_isup_point_val`、`li_isup_point_det_val`（含穿透维度与明细下钻），支持通过 `StreamExportWriter` 或异步导出队列导出明细。
   - **整改管理（`rectify`）**：MySQL 侧读写 `li_isup_rectify`、`li_isup_rectify_det`（校验 7 个非空列含 `SN`/`INPUT_TYPE`）与 `remind_event_list`（PK `PRIMARY_KEY_ID`）。
   - **监控日志（`monitorlog`）**：只读分页查询 MySQL `li_isup_log`。
2. 实现 **`DashboardWidgetExt`** 贡献监控概览首页卡片（`widgetId="monitoring-overview"`，`order=10`）。

### Out-of-Scope（本 Task 严禁触碰）
- **严禁写入** `li_isup_point_val`、`li_isup_point_det_val`、`li_isup_log` 三张批处理产出表。
- 不实现 `tag_risk_manager_feedback_his` 相关接口（基线缺失，标注 `[待核实表归属]`）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/monitoring/runtime/`：
- **新增** `OverviewRepository.java`、`OverviewService.java`、`OverviewController.java`
- **新增** `RiskAnalyzeRepository.java`、`RiskAnalyzeController.java`
- **新增** `RectifyRepository.java`、`RectifyService.java`、`RectifyController.java`
- **新增** `MonitorLogRepository.java`、`MonitorLogController.java`
- **新增** `MonitoringDashboardWidget.java`（实现 `DashboardWidgetExt`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/monitoring/MonitoringRuntimeSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/monitoring/runtime/...`）
- 概览：`GET /overview/summary?bizDate=...`、`GET /overview/trend?startDate=...&endDate=...`
- 风险分析：`GET /analysis/results`（分页筛选组合/指标/违规级别）、`GET /analysis/results/{indId}/details`（穿透下钻）
- 整改：`GET/POST /rectifications`、`PUT /rectifications/{seqNo}`、`POST /rectifications/{seqNo}/details`、`GET /reminds`
- 日志：`GET /logs`（按日期/级别/组合/指标分页只读查 `li_isup_log`）

### 3.2 只读与性能约束
- `OverviewRepository` 与 `RiskAnalyzeRepository` 显式注入 `@Qualifier("clickHouseJdbcTemplate")`，查询 `dwd_risk_appetite` 必须携带 `VALID_DATE` 范围以命中 `toYYYYMM(VALID_DATE)` 月分区。
- 禁止使用 `double`/`float` 计算指标值或占比，统一使用 `BigDecimal`。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3B-2-01 | 正常/缓存 | 连续两次查询同一 `bizDate` 监控概览，再触发平台日推进后查询 | 二次请求命中缓存；平台日推进后重新查询回源 |
| T3B-2-02 | 正常 | 新增整改主单及明细（含 `SN`、`INPUT_TYPE`） | 正常落库 MySQL `li_isup_rectify` / `li_isup_rectify_det` |
| T3B-2-03 | 安全/只读 | 检查运行侧 Repository 方法签名与 SQL | 对 `li_isup_point_*` 与 `li_isup_log` 无任何 `INSERT`/`UPDATE`/`DELETE` |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="MonitoringRuntimeSliceTest,ArchitectureGatesTest"
```