# Phase 3B 全局规格总纲（风险监控域 `monitoring` + 五级分类 `fivelevel` + 三单 `threelist`）

> **阶段定位**：Spec-Driven Development — Phase 3B（核心风险监控、五级分类与三单垂直切片迁移）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1 + Phase 2 + Phase 3A 已完成：`platform/`、`datamid/`、`acl/`、`features/masterdata/`、`features/integration/`、`risk-ext-api/`）
> - 前端仓库 `risk-platform-ui/`（Phase 2 + Phase 3A 已完成：`shared-ui` 含 `FinanceTable`/`FinanceChart`/`QueryFilterBar`/`ImportExportBar`/`useTablePreference`、`datamid-admin`、`risk-portal` 含 5 个主数据页）
> - 真实库表基线：MySQL `cebrisk_2.sql`（471 张表）+ ClickHouse `chdb` 全量 DDL CSV（281 张业务表）
> **工作区约定**：`../legacy/` 绝对只读，严禁修改老代码，严禁全量扫描老仓库，仅允许按 Task 指定的老文件路径定点查阅业务规则细节。

---

## 1. 背景与目标

Phase 3A 已完成主数据单一事实来源（`masterdata`）与统一导入导出（`integration`）的垂直切片落地。Phase 3B 的目标是迁入风险监控领域的 **13 个核心业务模块**，并按商业售卖粒度拆分为 **3 个独立可开关的垂直切片**：

1. **`features/monitoring`（`features.monitoring.enabled`）**：解开老系统 4 模块双向循环依赖（SCC2），收口 `li_isup_*` 与 `li_individ_*` 写主权；实现对 `fxjx_batch` 日终产出的 `li_isup_point_*` / `li_isup_log` 严格只读查询、风险分析、整改跟踪与监控日志；将 `li_specific_asset_type` 设为 MySQL 单写源（SSOT）并经 `AFTER_COMMIT` 事件同步 ClickHouse。
2. **`features/fivelevel`（`features.fivelevel.enabled`）**：迁入五级分类评级、确认、历史批次快照（`tag_five_classify_his`）、风险日志与导出；五级分类字典统一切换为 Phase 2 `UnifiedDictService`；资产属性回写通过 `risk-ext-api` 新增的 `MasterDataAssetCommand` 完成，严禁直写 `dwd_ast_info`。
3. **`features/threelist`（`features.threelist.enabled`）**：迁入三单（白名单/关注/禁投等）汇总、明细、批次切换、部门责任人、风险日志与异步导出。
4. **外部接口与推送解耦**：`/interf/risk/**` 入站接口统一收口至 `features/integration` 并强制改为 API 签名/Token 校验（彻底废除老免鉴权白名单）；`zgrisk` 出站推送抽象为 `risk-ext-api` 扩展监听器接口（`ExternalRiskPushExt`），客户按需放入 `./ext/` 外挂 JAR 实现。
5. **前端核心工作台落地**：在 `apps/risk-portal/src/pages/` 按切片落地 **5 个核心页面**，结合 `capabilities` + 权限码动态裁剪菜单，并同步维护双仓库 `README.md`。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

以下内容**严禁在 Phase 3B 中实现或改动**：
- **跳过 4 张基线缺失表**：`rsk_event_para_rel`、`tag_risk_manager_feedback_his` 直接跳过对应子接口（标注 `[待核实表归属]`）；`ptl_fiveclass_dictcod` / `ptl_fiveclass_dictlis` 不纳入 Flyway 建表，五级分类字典统一走 `UnifiedDictService`。
- **严禁写批处理产出表**：`li_isup_point_val`、`li_isup_point_det_val`（CK）与 `li_isup_log`（MySQL）由 `fxjx_batch` 独占产出，Phase 3B 严格只读。
- **Phase 3C/3D 业务域**：不开发 `performance`（绩效归因与报告）与 `stresstest`（新版压力测试）模块代码。
- **老免鉴权白名单回流**：严禁在 `SecurityConfig` 中放行无签名的 `/interf/risk/**`。
- **次要前端页面**：本期先保核心链路（5 个核心页），`visualconfig` SQL 调试界面与冷门个性化编辑页留至后续迭代。

---

## 3. 整体架构、DAG 解环与切片开关

### 3.1 后端增量目录（落入现有 `risk-ext-api/` 与 `risk-app/`）

```text
risk-platform-backend/
├─ risk-ext-api/src/main/java/com/jxrisk/ext/api/
│  ├─ masterdata/
│  │  ├─ MasterDataAssetCommand.java        # 【新增】供 fivelevel 回写资产五级分类属性
│  │  └─ MasterDataReadContract.java        # 【增补】新增默认方法 findPortfoliosByCriteria(...)
│  ├─ DomainEvent.java                      # 【增补】补充监控/五级/三单事件类型常量
│  └─ ExternalRiskPushExt.java              # 【新增】zgrisk 等外部风险推送外挂扩展点
└─ risk-app/src/main/java/com/jxrisk/app/features/
   ├─ masterdata/                           # 实现 MasterDataAssetCommand 与 findPortfoliosByCriteria
   ├─ integration/                          # 【增补】interf/risk/** 入站 API 签名鉴权适配
   ├─ monitoring/                           # 【可开关】features.monitoring.enabled=true|false
   │  ├─ config/ (indicator, param, visual, portfolio, autorelate, individ, specificasset)
   │  └─ runtime/ (overview, riskanalyze, rectify, monitorlog)
   ├─ fivelevel/                            # 【可开关】features.fivelevel.enabled=true|false
   └─ threelist/                            # 【可开关】features.threelist.enabled=true|false
```

### 3.2 `monitoring` 内部 SCC2 解环 DAG（严禁反向依赖）
```text
indicator（指标定义）
   ↓
param（指标参数，MySQL SSOT） ← visual（可视化配置，只调 param 命令，禁直写参数 Mapper）
   ↓
portfolio（组合监控点 & 产品包） ← autorelate（自动关联规则）
   ↓
individ（个性化条件与特殊阶段）
   ↓
runtime（概览 / 风险分析 / 整改 / 监控日志，严格只读 li_isup_point_*）
```

---

## 4. 真实 DDL 防坑白名单（严禁 AI 自动纠错）

### 4.1 MySQL 真实表约束（`cebrisk_2.sql`）
- **双库重名强制锁 MySQL**：`li_isup_indicator_para_dtl` 在 MySQL 为 11 列配置主表（PK `(PARA_CODE, PARA_GRANULARITY)`）；CK `chdb` 同名表仅 1 列 `CONTENT String`（`TinyLog`）。**必须显式使用 MySQL 主数据源**。
- **历史表名拼写**：`li_isup_fix_recode`（是 `recode` 不是 `record`）。
- **MySQL 非空无默认校验**：`li_isup_indicator`（10 列）、`li_individ_condition_line`（10 列）、`li_individ_special_stage`（9 列）、`li_individ_condition_custom`（9 列）、`li_isup_rectify_det`（7 列，含 `SN`/`INPUT_TYPE`）及 `remind_event_list`（PK `PRIMARY_KEY_ID`），写前必须补齐审计与必填字段。
- **`li_specific_asset_type` 双库同步口径**：**MySQL（18 列，PK `SPECIFIC_ID`）为唯一写主权（SSOT）**，事务提交后经 `AFTER_COMMIT` 领域事件调用 `ClickHouseCollapseWriter` 同步至 CK（19 列，`CollapsingMergeTree(_sign)`）。

### 4.2 ClickHouse 真实表约束（`chdb` 全量 CSV）
- **仅 4 张月分区表**：`dwd_risk_appetite`、`dwd_val_detail`、`tag_val_pt_detail`、`vw_tag_val_pt_detail`（均 `PARTITION BY toYYYYMM(VALID_DATE)`）；其余全部为无分区 `CollapsingMergeTree(_sign)`。
- **历史拼写与特殊排序键白名单**：
  - `tag_five_classify`（166 列）：`ORDER BY (SEC_ID, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT)`，注意 **`FUND_SORCE`**（缺 `U`）。
  - `tag_five_classify_his`（170 列，含非空 `BATCH_DATE String`）与 `tag_five_classify_his_temp`（169 列）。
  - `tag_five_risk_log`：`ORDER BY (SEC_ID, assumeNotNull(COMMENT_TIME))`，`COMMENT_TIME` 为非空 `DateTime`。
  - `tag_three_summary`：存在拼写 **`CUSTER_NAME`**；`AMOUNT_CHANGE` 为非空 `Decimal(30,4)`。
  - `tag_three_list`：存在拼写 **`CUSTER_NAME`** 与 **`LAST_PERIOD_BANLANCE`**。
  - `tag_three_batch`：`ORDER BY IS_VALID`（`IS_VALID String DEFAULT 1`），更新批次走折叠替换语义。
  - `tag_three_risk_log`：5 列非空，按 `RISK_TYPE`（`0` 汇总 / `1` 明细）填充另一侧默认值 `'0'`。

---

## 5. 全局不变量与防回归红线

1. **切片严格隔离**：`monitoring`、`fivelevel`、`threelist` 三者之间严禁互引对方内部类或 Repository；跨切片仅允许通过 `risk-ext-api` 契约与 `DomainEvent` 协作。
2. **主数据写主权红线**：`fivelevel` 严禁直写 `dwd_ast_info`，必须通过 `MasterDataAssetCommand` 回写。
3. **删除守卫与缓存闭环**：主数据组合/标的被监控规则、五级分类或三单引用时，`EntityDeleteGuardExt` 必须拦截删除并返回 `61001`（HTTP 409）；所有配置变更事务提交后触发 L1 精准缓存失效。
4. **前端规范红线**：所有业务页统一使用 `<FinanceTable>` + `useTablePreference` + `<FinanceChart>`（按需引入）+ `httpClient`，严禁直接 `import axios` 或全量 `import * as echarts`。

---

## 6. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_3b_01_TASK1_MONITORING_CONFIG_CORE.md` | `risk-ext-api` 增量契约 + `features/monitoring` 配置侧 + 删除守卫注册 | Phase 3A 完成 |
| **TASK 2** | `phase_3b_02_TASK2_MONITORING_RUNTIME_AND_LOG.md` | `features/monitoring` 运行查询侧（概览/风险分析/整改/日志）+ 首页卡片 | 依赖 TASK 1 |
| **TASK 3** | `phase_3b_03_TASK3_FIVELEVEL_AND_EXT_RISK.md` | `features/fivelevel` 切片 + `/interf/risk` 签名鉴权入站 + `zgrisk` 外挂推送点 | 依赖 TASK 1 |
| **TASK 4** | `phase_3b_04_TASK4_THREELIST_SLICE.md` | `features/threelist` 切片（汇总/明细/批次/部门/风险日志/导出）+ 守卫与卡片 | 依赖 TASK 1 |
| **TASK 5** | `phase_3b_05_TASK5_UI_AND_VERIFY.md` | 5 个核心监控工作台前端页面、动态路由挂载、切片启停验收与双仓库 `README.md` | 依赖 TASK 1 ~ 4 |