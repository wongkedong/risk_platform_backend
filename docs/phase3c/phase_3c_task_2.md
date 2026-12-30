# Phase 3C — TASK 2：胜率分析（`ptlwinrateanalysis`）与收益分解归因（`incomeDecompose`）

> **所属阶段**：Phase 3C（绩效宽表投影查询与归因结果查询/映射维护）
> **前置依赖**：TASK 1（`features/performance` 切片与增量 DDL 就绪）
> **定点参考老源码（仅只读核对双套归因表口径，严禁修改）**：
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/incomeDecompose/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/ptlwinrateanalysis/`

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **定点核对并锁定归因表口径（1A）**：先只读查阅上述两个老模块目录中的少量 Mapper XML，确认当前生产实际读取的 Brinson / Campisi 表名与列口径，并在代码注释与接口说明中明确记录锁定结果。
2. **实现 `winrate` 子域（`ptlwinrateanalysis`）**：
   - 显式列投影只读查询 ClickHouse `tag_ptl_perform_daily`（558 列，注意拼写 `SHARP_RTIO_THIS` 与 `SHARPE_*`）、`tag_ptl_risk_daily`（483 列，含 `WIN_RATE_*` 9 列及 `SEMIVAR_*`/`SEMI_VAR_*`）、`tag_ptl_fin_daily`（147 列）；
   - 提供组合绩效指标概览、区间净值/收益率/回撤时序曲线数据、胜率分析统计；
   - 接入八段式缓存（TTL 10min，随平台日推进与 `EVENT_PERFORMANCE_CONFIG_CHANGED` 失效）。
3. **实现 `attribution` 子域（`incomeDecompose`）**：
   - 只读查询锁定口径后的 Brinson 归因（组合级/行业级）、Campisi 债券归因（注意 `tag_campisi_bond` 按单日 `PARTITION BY VALID_DATE`，`tag_bond_campisi_pierce` 含 `Nullable` `SEC_ID`）、资产配置与收益贡献（`tag_ptl_asset_allt`、`tag_ptl_asset_contribute`）、以及选股择时模型（`tag_perform_cl_ptl`/`_hm_ptl`/`_tm_ptl`）；
   - 实现 `tm_campisi_mapping`（MySQL，PK `DECISION_RULES`）映射规则 CRUD（严禁与 CK `sys_campisi_mapping_table` 混淆）；
   - 提供异步重算触发入口（委托 Phase 1 `acl` 提交异步任务，严禁在 Java 侧实现实时归因公式计算）。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写 Java 侧 Brinson / Campisi 核心算法（2A）。
- 不查询缺失表 `dwd_brinson_data`。
- 严禁对任何 `tag_ptl_*`、`tag_perform_*`、`tag_campisi_*`、`tag_bond_campisi*` 执行写操作。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/performance/`：
- **新增** `winrate/`（`WinRateRepository.java`、`WinRateService.java`、`WinRateController.java`）
- **新增** `attribution/`（`AttributionRepository.java`、`CampisiMappingRepository.java`、`AttributionService.java`、`AttributionController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/performance/WinRateAndAttributionTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/performance/...`）
- 绩效与胜率：
  - `GET /winrate/summary?portIds=...&bizDate=...`
  - `GET /winrate/timeseries?portId=...&startDate=...&endDate=...`（供 `<FinanceChart>` 渲染净值/收益/回撤趋势）
  - `GET /winrate/metrics?portIds=...&startDate=...&endDate=...`（分页明细）
- 收益分解与归因：
  - `GET /attribution/brinson?portId=...&startDate=...&endDate=...`
  - `GET /attribution/campisi?portId=...&startDate=...&endDate=...`
  - `GET /attribution/contributions?portId=...&bizDate=...`（资产配置与收益贡献）
  - `GET/POST/PUT/DELETE /attribution/campisi-mappings`（MySQL `tm_campisi_mapping`）
  - `POST /attribution/recalculate`（经 Phase 1 ACL 提交异步任务返回 `AsyncReceipt`）

### 3.2 超宽表与分区查询硬规则
- `WinRateRepository` 所有 SQL 仅投影业务必需的 15～30 个显式列，严禁 `SELECT *`。
- 查询 `tag_campisi_bond` 必须携带 `VALID_DATE BETWEEN ? AND ?` 条件以命中单日分区裁剪。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3C-2-01 | 正常/缓存 | 查询组合绩效摘要、时序曲线与胜率指标并二次请求 | 显式投影无语法错，二次请求命中缓存；平台日推进后缓存失效 |
| T3C-2-02 | 正常 | 查询 Brinson / Campisi / 贡献拆解结果 | 返回 `BigDecimal` 精确数值，无 `SELECT *` |
| T3C-2-03 | 正常 | 维护 MySQL `tm_campisi_mapping`（PK `DECISION_RULES`） | 正常增删改查，不误连 ClickHouse |
| T3C-2-04 | 安全/只读 | 校验 `WinRateRepository` 与 `AttributionRepository` | 对所有 CK 结果表无任何写 SQL |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="WinRateAndAttributionTest,ArchitectureGatesTest"
```