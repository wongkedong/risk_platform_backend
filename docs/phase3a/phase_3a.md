# Phase 3A 全局规格总纲（主数据域 `masterdata` + 集成域 `integration` 垂直切片）

> **阶段定位**：Spec-Driven Development — Phase 3A（第一批核心业务域垂直切片迁移）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1 + Phase 2 已完成：4 模块架构、`datamid-spi`、`datamid-plugins`、`risk-ext-api`、`risk-app` 含 `platform/`、`datamid/`、`acl/`）
> - 前端仓库 `risk-platform-ui/`（Phase 2 已完成：`packages/shared-ui`、`packages/datamid-admin`、`apps/risk-portal`、Nginx 模板）
> - 真实库表基线：MySQL `cebrisk_2.sql`（471 张表）+ ClickHouse `chdb` 全量 DDL CSV（281 张业务表）
> **工作区约定**：`../legacy/` 绝对只读，严禁修改老代码，严禁全量扫描老仓库，仅允许按 Task 指定的老文件路径定点查阅业务规则细节。

---

## 1. 背景与目标

Phase 1 与 Phase 2 已经建好了数据中台微内核、ACL 防腐层、BCrypt+JWT 统一认证、RBAC 权限底座以及 Vue 3 + Element Plus 现代前端工作台。Phase 3A 开启业务域垂直切片重构，**率先迁入全系统的单一事实来源（SSOT）——主数据域（`masterdata`）与统一导入导出集成域（`integration`）**：

1. **补齐 4 个底座小缺口**：在现有 `risk-app` 内落地主应用 `ClickHouseDataSource`、公共流式导出工具 `platform/export/`（替代老系统反引 `CreateExcelUtil`）、事务后领域事件桥接 `platform/event/`（`AFTER_COMMIT`），并升级 `ArchitectureGatesTest` 强制守护 `features/*` 垂直切片边界。
2. **主数据域垂直切片（`features/masterdata`，必开）**：迁移 9 个主数据模块（`classinfo`、`labelsystem`、`basedataconfig`、`assettarget`、`assettargetredemption`、`portfolioinfomgr`、`curvemkt`、`foreignderivative`、`leadperson`），一次性收口 `cjc_class_*`、`dwd_ast_info`、`dwd_ast_open_plan` 的多模块共写问题，对外发布 `MasterDataReadContract` 与 `EntityDeleteGuardExt` 删除守卫机制。
3. **集成域垂直切片（`features/integration`，可开关）**：迁移 `portbaseimport`（强制调 `masterdata` 命令写入，严禁直写 `dwd_ptl_info`）、`pyExport` 与 `itbDownload`（复用 `platform/export/` 与 Phase 1 `export_task` 异步导出队列）。
4. **前端核心链路落地**：在 `packages/shared-ui` 补齐 `useTablePreference` 与 `QueryFilterBar`/`ImportExportBar`；在 `apps/risk-portal` 落地 **5 个核心主数据页 + 通用导入导出弹窗**，并同步维护双仓库 `README.md`。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

以下内容**严禁在 Phase 3A 中实现或改动**：
- **缺失 DDL 的 3 张表**：`dwd_ind_label_cfg`、`tag_international_business`、`ptl_portfolio_authority` 在 MySQL 与 CK `chdb` 基线中均不存在，本期**跳过对应子接口**（仅在文档/契约清单标注 `[待核实表归属]`），严禁编造字段或写空跑 SQL。
- **Phase 3B/3C/3D 业务域**：不开发 `monitoring`、`fivelevel`、`threelist`、`performance`、`stresstest` 模块代码，也不将 `fivelevel` 的对外 `/interf/risk` 提前迁入 `integration`。
- **老实体整包搬运**：严禁复制 `fxjx_base` 的 564 个旧实体或 357 个旧 Mapper；所有新 Repository 仅按需定义最小字段与本域 SQL。
- **次要主数据前端页面**：本期前端先保核心链路（5 个核心主数据页 + 导入导出弹窗），`foreignderivative`、`leadperson`、`orgGroup`/`cardManage` 前端 CRUD 页留至后续小迭代。
- **非必要模块拆分**：不新增 Maven 子模块，不新增前端 pnpm Workspace 子包。

---

## 3. 整体架构与垂直切片开关

### 3.1 后端增量目录（落入现有 `risk-ext-api/` 与 `risk-app/`）

```text
risk-platform-backend/
├─ risk-ext-api/src/main/java/com/jxrisk/ext/api/
│  └─ masterdata/                     # 【新增】MasterDataReadContract 及公开只读 DTO
└─ risk-app/src/main/java/com/jxrisk/app/
   ├─ platform/
   │  ├─ config/ClickHouseDataSource.java    # 【新增】主应用 CK 数据源装配
   │  ├─ export/                             # 【新增】公共流式 Excel/CSV 导出（含公式注入防护）
   │  └─ event/                              # 【新增】AFTER_COMMIT 领域事件桥接缓存失效与 ./ext 订阅
   └─ features/
      ├─ masterdata/                         # 【必开】features.masterdata.enabled=true
      │  ├─ classinfo/ & label/
      │  ├─ portfolio/ & asset/
      │  └─ config/ & market/ & leadperson/
      └─ integration/                        # 【可开关】features.integration.enabled=true|false
         ├─ portimport/                      # portbaseimport（调 masterdata 命令，禁直写 dwd_ptl_info）
         └─ export/                          # pyExport + itbDownload（走 platform/export + export_task）
```

### 3.2 垂直切片开关规范（预锁定 Phase 3B/3C/3D 命名）
- `features.masterdata.enabled=true`（必开核心事实来源）
- `features.integration.enabled=true`（可开关）
- Phase 3B 预留独立并列开关：`features.monitoring.enabled`、`features.fivelevel.enabled`、`features.threelist.enabled`
- Phase 3C / 3D 预留：`features.performance.enabled`、`features.stresstest.enabled`

---

## 4. 跨 Task 共享契约与真实双库表主权清单

### 4.1 真实 MySQL 基线表（`cebrisk_2.sql`）
- `classinfo`：`cjc_class_info`、`cjc_class_astrule`、`cjc_class_astrule_logic`（注意历史列名 **`rule_maped_logic`**，单 `p`）、`cjc_class_astrule_sql`、`cjc_class_info_map`、`cjc_class_data_role`、`cjc_class_data_user`、`cjc_class_report_map`、`cjc_ast_typename_map`、`cjc_class_index_logic`、`cjc_class_index_map`、`cjc_class_info_enum_map`、`sys_field_mapper`
- `labelsystem`：`cjc_label_cfg`、`cjc_label_attr_cfg`、`cjc_label_params`、`cjc_label_params_ctrl`、`cjc_label_sat_field`、`cjc_label_info`
- `basedataconfig`：`benchmark_config`、`benchmark_effective_date`、`benchmark_scheme`、`invest_pool_list_log`、`tm_card`、`tm_card_grp`（注意主键列名为 **`GRD_ID`**，非 `GRP_ID`）
- `integration`：`export_task`（注意历史列名 **`REUSLT_FILE`**）、`user_download_task`、`tmp_importing_customer`

### 4.2 真实 ClickHouse 基线表（`chdb` 全量 CSV）与高危防坑白名单
所有 Repository 必须**显式绑定 MySQL 或 ClickHouse 数据源**（双库存在 33 张重名表，严禁隐式路由）。写入 ClickHouse 统一走 Phase 1 `ClickHouseCollapseWriter`（先探测 `system.tables.partition_key`，为空时不拼 `PARTITION`）：

| 表名 | 分区策略 | 排序键 / 引擎 | 必须原样保留的陷阱与历史拼写 |
| :--- | :--- | :--- | :--- |
| `dwd_ptl_info` | 无分区 | `(PORT_ID, START_DATE)` / `CollapsingMergeTree(_sign)` | 117 列、19 个非空无默认列；含 **3 个 `Array(String)` 列**（`AGENCY`、`SALEAREA`、`ASSIST_MANAGERS`）；**同时存在** `CON_BENCHMARK_DOWN` 与 `CONBENCHMARK_DOWN`；拼写 `CALEDAR_TYPE`、`SPV_IN_RATEGY` |
| `dwd_ast_info` | 无分区 | `(START_DATE, SEC_ID)` / `CollapsingMergeTree(_sign)` | 171 列，含非空 `COL_RATE`、`REPO_INITIAL_DATE`、`REPO_DUE_DATE`；拼写 `OUPON_SPECIES`、`STOCT_INVEST_NATURE`、`CHENG_TOU_ELVEL`、`CHENG_TOU_FALG` |
| `dwd_ast_open_plan` / `dwd_ptl_open_plan` | 无分区 | `SEQ_NO` / `CollapsingMergeTree(_sign)` | 各含 6 个非空审计/主键列 |
| `dwd_ast_institution` | 无分区 | `CUSTOMER_ID` / `CollapsingMergeTree(_sign)` | 含 `IS_MODIFY` 跳过覆盖语义 |
| `dwd_ptl_group_fund` | 无分区 | `(GROUP_ID, SEC_ID, VALID_DATE)` / `CollapsingMergeTree(_sign)` | **16 个非空无默认列**，批量写前必须校验或补安全默认值 |
| `dwd_ast_risk_free_rate` | 无分区 | **`SEC_NQ`** / `CollapsingMergeTree(_sign)` | 排序键拼写为 `SEC_NQ`（非 `SEC_NO`） |
| `dwd_mkt_benchmark_det` | 无分区 | `SEC_NO` / `CollapsingMergeTree(_sign)` | 此处为 `SEC_NO` |
| `dwd_mkt_curve_quote` | 月分区 `toYYYYMM(VALID_DATE)` | 6 列复合排序键 | `K_POINT Decimal(30,14)`，`N_POINT Decimal(32,14)` |
| `dwd_val_detail` / `dwd_mkt_benchmark_quote` / `dwd_mkt_index_quote` | 月分区 `toYYYYMM(VALID_DATE)` | `CollapsingMergeTree(_sign)` | 支持按分区执行 `OPTIMIZE` |
| `tag_foreign_derivative` | 无分区 | `ID Int32` / `CollapsingMergeTree(_sign)` | `ID` 为 `Int32` 非 `String` |

---

## 5. 全局不变量与防回归红线

1. **切片隔离红线**：`features/masterdata` 严禁依赖 `features/integration` 或任何下游业务域；`features/integration` 写入组合/资产数据必须经 `masterdata` 命令服务，严禁直写 `dwd_ptl_info` / `dwd_ast_info`。
2. **删除守卫红线**：删除组合、标的、分类节点、标签前必须依次调用所有已注册的 `EntityDeleteGuardExt` 实现，任一守卫拦截即返回错误码 `61001`（HTTP 409）。
3. **缓存与事件红线**：所有主数据写操作在 DB 事务提交后经 `platform/event/` 发布 `DomainEvent`，自动触发 `CacheInvalidationService` 的 L1 精准失效。
4. **前端性能与规范红线**：表格统一使用 `packages/shared-ui` 的 `<FinanceTable>`（>200 行虚拟滚动），严禁直接 `import axios` 或全量 `import * as echarts`。

---

## 6. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_3a_01_TASK1_BASE_GAPS_AND_CONTRACTS.md` | 4 个底座小缺口（CK 数据源、公共导出、事件桥接、切片门禁）+ `MasterDataReadContract` | Phase 2 完成 |
| **TASK 2** | `phase_3a_02_TASK2_MASTERDATA_CLASS_AND_LABEL.md` | `classinfo` 与 `labelsystem` 切片，收口 `cjc_class_*` 写主权与删除守卫 | 依赖 TASK 1 |
| **TASK 3** | `phase_3a_03_TASK3_MASTERDATA_CORE_ENTITIES.md` | `portfolio`/`asset`/`basedataconfig`/`curvemkt`/`foreignderivative`/`leadperson` 及契约实现 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_3a_04_TASK4_INTEGRATION_SLICE.md` | `features/integration`（`portbaseimport`、`pyExport`、`itbDownload`） | 依赖 TASK 1、3 |
| **TASK 5** | `phase_3a_05_TASK5_UI_CORE_AND_VERIFY.md` | `shared-ui` 通用件、5 个核心主数据页 + 导入导出弹窗、端到端验证与双仓库 `README.md` | 依赖 TASK 1 ~ 4 |