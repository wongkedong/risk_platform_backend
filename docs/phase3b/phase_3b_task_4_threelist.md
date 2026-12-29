# Phase 3B — TASK 4：`features/threelist` 三单独立切片

> **所属阶段**：Phase 3B（三单独立可开关切片）
> **前置依赖**：TASK 1（`DomainEvent`、`MasterDataReadContract`）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app/src/main/java/com/jxrisk/app/features/threelist/` 初始化独立切片，注册 `FeatureModuleDescriptor("threelist", "三单管理域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.threelist.enabled` 控制。
2. 基于 ClickHouse `chdb` 真实表实现三单核心能力（全部走 `@Qualifier("clickHouseJdbcTemplate")` + `ClickHouseCollapseWriter`）：
   - **三单汇总（`tag_three_summary`）**：保留拼写 **`CUSTER_NAME`**；写入确保 `AMOUNT_CHANGE` 为非空 `Decimal(30,4)`。
   - **三单明细（`tag_three_list`）**：保留拼写 **`CUSTER_NAME`** 与 **`LAST_PERIOD_BANLANCE`**。
   - **批次管理（`tag_three_batch`）**：排序键为 `IS_VALID`（`String DEFAULT 1`），切换有效批次时必须通过 `ClickHouseCollapseWriter` 折叠旧记录。
   - **部门责任人（`tag_three_department_lead`）**与**三单风险日志（`tag_three_risk_log`）**：写入 `tag_three_risk_log` 时 5 个非空列必须按 `RISK_TYPE`（`0` 汇总 / `1` 明细）填充另一侧默认 `'0'`。
   - **异步导出**：接入 `platform/export/StreamExportWriter` 与 `export_task` 下载中心。
3. 注册 `EntityDeleteGuardExt`（拦截被三单明细引用的主数据资产删除）与 `DashboardWidgetExt`（`widgetId="threelist-summary"`）。

### Out-of-Scope（本 Task 严禁触碰）
- 不得直接依赖 `features/monitoring` 或 `features/fivelevel` 内部类。
- 不将 `tag_three_*` 误写至 MySQL。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/threelist/`：
- **新增** `ThreeListModuleConfiguration.java`
- **新增** `ThreeListRepository.java`、`ThreeListService.java`、`ThreeListController.java`
- **新增** `ThreeListDeleteGuard.java`、`ThreeListDashboardWidget.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/threelist/ThreeListSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/threelist/...`）
- `GET /summary`（分页/筛选汇总列表，含统计计数）
- `GET /items`（分页/筛选明细列表）
- `GET/POST /batches`、`POST /batches/{batchId}/activate`（激活新批次，折叠更新 `IS_VALID`）
- `GET/POST /department-leads`
- `GET/POST /risk-logs`
- `POST /exports`（异步导出）

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3B-4-01 | 正常 | 写入汇总（`CUSTER_NAME`/`AMOUNT_CHANGE`）与明细（`LAST_PERIOD_BANLANCE`） | 折叠写入成功且查询结果字段对齐真实列名 |
| T3B-4-02 | 正常 | 写入 `RISK_TYPE=0` 与 `RISK_TYPE=1` 的 `tag_three_risk_log` | 另一侧非空列自动填 `'0'`，无非空报错 |
| T3B-4-03 | 边界/开关 | 以 `--features.threelist.enabled=false` 启动 | `threelist` 路由、守卫与卡片均不注册 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="ThreeListSliceTest,ArchitectureGatesTest"
```