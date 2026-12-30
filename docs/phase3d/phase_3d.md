# Phase 3D 全局规格总纲（压力测试域 `stresstest` + Phase 3 全域对账收口）

> **阶段定位**：Spec-Driven Development — Phase 3D（压力测试垂直切片迁移 + 从“兼容迁移”转向“立新底座”的分水岭 + Phase 3 正式收口）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1～3C + 3B_A 已完成：`platform/`、`datamid/`、`acl/`、`features/masterdata`、`features/integration`、`features/monitoring`、`features/fivelevel`、`features/threelist`、`features/performance` 及 Docker 4 容器沙箱）
> - 前端仓库 `risk-platform-ui/`（Phase 2～3C 已完成：`shared-ui`、`datamid-admin`、`risk-portal` 19 个核心页面）
> - 对账工具基线：`tools/reconciliation-tool/`（Phase 1 已就绪）
> **工作区约定**：`../legacy/` 绝对只读，严禁修改老代码；严禁引入旧版 `stresstestmanage` 代码或旧表。

---

## 1. 背景与目标

Phase 3D 既是业务域垂直切片的最后一环，也是新平台**彻底摆脱老系统架构惯性**的关键转折点：

1. **MySQL 状态与 ClickHouse 分析彻底分离（1A）**：放弃老系统将交互式压测情景/模板写入 ClickHouse（`scene_template*`、`scene_redeem_rate`、`st_ind_sub` `Log` 引擎）的反模式；通过 Flyway `V3_4_0__init_stresstest_tables.sql` 建立一套**干净的新标准 MySQL 压测配置与任务表**；ClickHouse 仅保留 6 张结果与流动性宽表作为列式分析读模型（通过薄适配层兼容 `tag_st_*`）。
2. **彻底清退旧版压测（2A）**：正式下线旧版 `stresstestmanage` 及 30 张历史旧表（25 张 `stt_*`、`sttc_systemparameter`、4 张 `tag_zjx*`，外加 `simulated_combination`、`var_sign`），不迁代码、不建旧表。
3. **双引擎可插拔执行器与 SSE 闭环（3A）**：在 `ModelExecutorSpi` 体系下抽象 `StressExecutionEngine`，同时提供 `fin-remote`（走 Phase 1 `FinAsyncStressAdapter` 对接老 `fin`）与 **`local-deterministic`（轻量本地确定性计算引擎）**；接入 `DbLocalTaskQueue` 异步执行、取消/超时熔断与 SSE 实时进度推送，并同步落地 `riskfactorcalc` 敏感度试算。
4. **可解释性下钻与全域精度对账收口（4A）**：支持基于 `tag_st_port_ind_value_exp.CALC_PROC` 的计算过程钻取；打通 `tools/reconciliation-tool` 建立 **Phase 3 全域金融精度自动化对账回归套件**；前端落地 **3 个核心压测页面**，同步维护双仓库 `README.md` 与节点 3 复核清单。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

- **严禁迁移旧版压测**：不迁移 `stresstestmanage`、不建任何 `stt_*` / `tag_zjx*` / `st_ind_sub` / `scene_template*` / `scene_redeem_rate` 表。
- **不把交互配置写进 ClickHouse**：所有情景、模板、冲击参数、流动性系数、任务状态必须在 MySQL 维护。
- **不做全站 UI 视觉精修**：前端 3 个压测页沿用现有 `shared-ui` 样式规范，统一视觉精修留至 Phase 4。
- **不提前执行 Phase 4 双规格压测调优**：本期完成功能闭环与精度对账回归即可。

---

## 3. 整体架构与切片边界

### 3.1 后端增量目录（落入现有 `risk-ext-api/` 与 `risk-app/`）

```text
risk-platform-backend/
├─ risk-ext-api/src/main/java/com/jxrisk/ext/api/
│  └─ DomainEvent.java                      # 【增补】EVENT_STRESSTEST_CONFIG_CHANGED / EVENT_STRESSTEST_COMPLETED
├─ risk-app/src/main/resources/db/migration/
│  └─ V3_4_0__init_stresstest_tables.sql    # 【新增】干净的新标准 MySQL 压测配置与任务表
├─ risk-app/src/main/java/com/jxrisk/app/features/
│  └─ stresstest/                           # 【可开关】features.stresstest.enabled=true|false
│     ├─ StressTestModuleConfiguration.java
│     ├─ config/                            # 情景、模板、冲击参数、流动性系数、输出指标 CRUD
│     ├─ engine/                            # StressExecutionEngine SPI + fin-remote + local-deterministic + riskfactorcalc
│     ├─ task/                              # 任务编排、DbLocalTaskQueue 异步执行、取消/超时熔断、SSE 推送
│     ├─ result/                            # tag_st_* / tag_ptl_liquidity_risk 薄读适配、CALC_PROC 钻取、报告与导出
│     └─ guard/                             # EntityDeleteGuardExt + DashboardWidgetExt
└─ deploy/docker/initdb/                    # 增量追加 6 张 CK 压测结果表 DDL 与合成演示种子
```

### 3.2 跨切片协作契约
- 组合、标的、曲线、基准等主数据信息统一经 `MasterDataReadContract` 只读消费，严禁直引 `features/masterdata` 内部类。
- 异步导出统一复用 `platform/export/StreamExportWriter` 与 `export_task`（保留 `REUSLT_FILE`）；异步队列与 SSE 进度复用 Phase 1 `DbLocalTaskQueue` / `AclTaskController`。

---

## 4. ClickHouse 压测读模型真实防坑白名单（6 张无分区 `CollapsingMergeTree(_sign)`）

所有 CK 查询必须显式绑定 `@Qualifier("clickHouseJdbcTemplate")` 并显式列投影（严禁 `SELECT *`）：

| 表名 | 列数 / 排序键 | 必须原样保留的真实拼写与类型陷阱 |
| :--- | :--- | :--- |
| `tag_st_port_ind_value` | 72 列 / `(TEST_ID, PORT_ID)` | 非空 `NEXT_OPEN_START_DATE:Date`；拼写 **`AVG_REMAIN_DURAION_CTH`**、**`P_INVESTER_PERCENT`**、**`I_INVESTER_PERCENT`** |
| `tag_st_asset_ind_value` | 57 列 / `(TEST_ID, ST_OBJ_TYPE, PORT_ID, SEC_ID, CODE)` | 6 个非空列含 `MDATE:Date`；拼写 **`OUPON_SPECIES`** |
| `tag_st_port_ind_value_exp` | 13 列 / `(TEST_ID, PORT_ID, IND_ID, CODE, LEVEL)` | 5 个非空列；含 **`CALC_PROC`** 计算过程列（供可解释性下钻） |
| `tag_st_tag_daily_result` | 14 列 / 7 非空列 | 注意 **`VALID_DATE` 为 `DateTime`**（非 `Date`） |
| `tag_st_tag_static_result` | 13 列 / 5 非空列 | 静态指标结果读模型 |
| `tag_ptl_liquidity_risk` | 82 列 / `(PORT_ID, VALID_DATE, PENETRATE_CLASS)` | 8 个非空列；流动性风险分析读模型 |

---

## 5. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_3d_01_TASK1_SCHEMA_AND_CONFIG_CORE.md` | Flyway 新标准 MySQL 压测表 + CK 6 表增量 DDL + 配置 CRUD + 删除守卫 | Phase 3C 完成 |
| **TASK 2** | `phase_3d_02_TASK2_EXECUTION_ENGINE_AND_SSE.md` | 双引擎执行器（`fin-remote` / `local-deterministic`）+ 异步任务/SSE + `riskfactorcalc` | 依赖 TASK 1 |
| **TASK 3** | `phase_3d_03_TASK3_RESULT_REPORT_AND_EXPORT.md` | 压测结果分析、`CALC_PROC` 钻取、流动性读模型、报告与异步导出 + 首页卡片 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_3d_04_TASK4_RECONCILIATION_AND_SANDBOX.md` | Phase 3 全域金融精度自动化对账套件 + Docker 沙箱种子 + 冒烟与开关启停验收 | 依赖 TASK 1 ~ 3 |
| **TASK 5** | `phase_3d_05_TASK5_UI_CORE_AND_PHASE3_CLOSEOUT.md` | 前端 3 个核心压测页 + 动态路由 + 双仓库 `README.md` + 节点 3 复核清单 | 依赖 TASK 1 ~ 4 |