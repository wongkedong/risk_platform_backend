# Phase 3C 全局规格总纲（绩效归因与组合分析域 `performance`）

> **阶段定位**：Spec-Driven Development — Phase 3C（绩效归因、胜率分析、同业竞争组、规模分档与组合报告垂直切片）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1～3B + 3B_A 已完成：`platform/`、`datamid/`、`acl/`、`features/masterdata`、`features/integration`、`features/monitoring`、`features/fivelevel`、`features/threelist` 及 Docker 4 容器沙箱）
> - 前端仓库 `risk-platform-ui/`（Phase 2～3B 已完成：`shared-ui`、`datamid-admin`、`risk-portal` 15 个核心页面）
> - 真实库表基线：MySQL `cebrisk_2.sql` + ClickHouse `chdb` 全量 DDL CSV + `phase3B_A` 精简基线（MySQL 88 表 + CK 46 表）
> **工作区约定**：`../legacy/` 绝对只读，严禁修改老代码，严禁全量扫描老仓库；仅在 TASK 2 授权定点只读查阅指定 Mapper XML 以确认双套归因表口径。

---

## 1. 背景与目标

Phase 3B 与 3B_A 已完成风险监控、五级分类、三单及 Docker 沙箱闭环。Phase 3C 聚焦原系统 `limit_manage` 中 **5 个绩效与组合分析模块**（`ptlreport`、`ptlwinrateanalysis`、`incomeDecompose`、`competitiongroup`、`userscaleconfig`），统一收敛为一个独立可开关的垂直切片 **`features/performance`**（`features.performance.enabled`）：

1. **增量数据库瘦身**：在 `phase3B_A` 精简基线（88 + 46 表）基础上，仅增量补齐 Phase 3C 真实依赖的 MySQL（约 10 张）与 ClickHouse 结果/辅助表，明确剔除随机后缀、`_test`、`_bak` 与 `Log` 引擎垃圾表。
2. **结果查询与配置收口（2A）**：本切片只负责绩效/胜率/收益分解/归因/同业排名的**结果表只读查询、多期汇总、映射与分档配置维护、报告管理及异步导出**；复杂归因重算继续留给 `fxjx_batch` / Python（`fin`），触发重算走 Phase 1 ACL 异步任务。
3. **归因表精准对齐（1A）**：授权 TASK 2 定点只读核对老代码少量 Mapper XML，锁定双套 Brinson / Campisi 表的实际生效口径，避免口径漂移。
4. **甩掉老遗留表（3A）**：抛弃 `ptl_portfolio`、`ptl_sec_valution`（统一走 `MasterDataReadContract` 与 `dwd_val_detail`），默认组合走偏好服务，暂不迁移 `li_mst_bank_netvalue`。
5. **前端核心链路（4A）**：在 `apps/risk-portal/src/pages/performance/` 落地 **4 个核心页面**（暂不做全站视觉精修，也不做老 `ptlreport` 拖拽排版画布编辑器），并同步更新 Docker 沙箱种子、冒烟脚本与双仓库 `README.md`。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

- **不实现 Java 实时归因重算引擎**：严禁在 Java 侧重写 Brinson / Campisi 逐日核心计算公式（2A）。
- **不迁移历史遗留与缺失表**：跳过基线缺失的 `dwd_brinson_data`；抛弃 `ptl_portfolio`、`ptl_user_port`、`ptl_sec_valution`、`li_mst_bank_netvalue`（3A）；严禁引入 `tag_ptl_perform_dailysr0bcxmk`、`tag_bond_campisi_bak_*`、`dwd_ptl_group_fund_old`、`dwt_ptl_group_process`（`Log` 引擎）等垃圾表。
- **严禁写入批处理产出表**：`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_fin_daily`、`tag_ptl_performance_rank`、`tag_ptl_asset_*`、`tag_ptl_group*` 及所有 Brinson/Campisi/HM/TM/CL 结果表均为**严格只读**。
- **不做前端拖拽画布与全站 UI 精修**：不开发老 `ptlreport` 拖拽画布编辑器，不改动 Phase 2/3A/3B 已有页面的视觉样式。
- **不开发 Phase 3D**：不触碰 `stresstest`（压力测试）相关代码与表。

---

## 3. 整体架构与切片边界

### 3.1 后端增量目录（落入现有 `risk-ext-api/` 与 `risk-app/`）

```text
risk-platform-backend/
├─ risk-ext-api/src/main/java/com/jxrisk/ext/api/
│  └─ DomainEvent.java                      # 【增补】EVENT_PERFORMANCE_CONFIG_CHANGED / EVENT_REPORT_CHANGED
├─ risk-app/src/main/java/com/jxrisk/app/features/
│  └─ performance/                          # 【可开关】features.performance.enabled=true|false
│     ├─ PerformanceModuleConfiguration.java
│     ├─ scale/                             # userscaleconfig（规模分档 CRUD）
│     ├─ group/                             # competitiongroup（同业竞争组与排名只读查询）
│     ├─ winrate/                           # ptlwinrateanalysis（绩效/风险/胜率宽表投影查询）
│     ├─ attribution/                       # incomeDecompose（收益分解、Brinson/Campisi/HM/TM/CL 与映射维护）
│     ├─ report/                            # ptlreport（面板/卡片/历史报告/评论/模板/收藏 + XSS 清洗 + 导出）
│     └─ guard/                             # EntityDeleteGuardExt + DashboardWidgetExt
└─ deploy/docker/initdb/                    # 增量追加 Phase 3C 瘦身 DDL 与合成演示种子
```

### 3.2 跨切片协作契约
- 读取组合、标的、分类树、标签、基准方案信息，**必须**通过 `MasterDataReadContract`，严禁直引 `features/masterdata` 内部 Repository 或实体。
- 异步导出统一复用 `platform/export/StreamExportWriter` 与 `export_task`（保留 `REUSLT_FILE`）下载中心；触发 Python 重算统一经 Phase 1 `acl` 异步任务。

---

## 4. 真实 DDL 防坑红线（严禁 AI 自动纠错）

1. **超宽表严禁 `SELECT *` + 拼写异常列**：
   - `tag_ptl_perform_daily`（558 列）含拼写异常列 **`SHARP_RTIO_THIS`** 与 `SHARPE_*` 并存；
   - `tag_ptl_risk_daily`（483 列，含 `WIN_RATE_*` 9 列）同时存在 **`SEMIVAR_*`** 与 **`SEMI_VAR_*`**；
   - `tag_ptl_group_fund` 用 `SHARP_*`/`KARMA_*`，而 `tag_ptl_group` 用 `SHARPE_MEDIAN_*`/`CALMAR_MEDIAN_*`。
   - **铁律**：所有超宽表 SQL 必须显式列投影，严禁 `SELECT *`。
2. **ClickHouse 特殊分区、引擎与非空约束**：
   - `tag_campisi_bond` 按**单日** `PARTITION BY VALID_DATE`（非月分区）；
   - `tag_bond_campisi_pierce` 含 `SETTINGS allow_nullable_key = 1`（`SEC_ID` 为 `Nullable(String)`）；
   - `dwd_ptl_manager_record` 为普通 `MergeTree`（无 `_sign`）；
   - `tag_ptl_performance_rank` 的 `START_DATE`/`END_DATE` 为 `DateTime`（其余 `tag_perform_*` 为 `Date`）；
   - `tag_bond_campisi`（20 非空列）、`tag_campisi_bond`（21 非空列）写/造数前须补齐必填列。
3. **双库映射表分离**：`tm_campisi_mapping`（MySQL，PK `DECISION_RULES`）与 `sys_campisi_mapping_table`（CK）结构不同，必须显式绑定数据源。
4. **MySQL 非空列**：`user_scale_config`（11 列，PK 自增）含 6 个非空无默认值列，写入前必须校验并填充审计字段。
5. **报告 HTML XSS 防护**：`ptl_panel_info.CONTENT` 与 `ptl_report_his_info.CONTENT` 为 `longtext` HTML，服务端入库与前端展示均须白名单清洗，严禁前端裸 `v-html`。

---

## 5. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_3c_01_TASK1_DELTA_DDL_SCALE_AND_GROUP.md` | 增量瘦身 DDL + `userscaleconfig` + `competitiongroup` + 删除守卫 | Phase 3B / 3B_A 完成 |
| **TASK 2** | `phase_3c_02_TASK2_WINRATE_AND_ATTRIBUTION.md` | 定点核对归因表 + `ptlwinrateanalysis` + `incomeDecompose` + L1 缓存 | 依赖 TASK 1 |
| **TASK 3** | `phase_3c_03_TASK3_PORTFOLIO_REPORT_ENGINE.md` | `ptlreport` 全套管理 + XSS 清洗 + 异步导出 + 首页卡片 | 依赖 TASK 1 |
| **TASK 4** | `phase_3c_04_TASK4_SANDBOX_SEED_AND_VERIFY.md` | 沙箱合成种子 SQL + `smoke-test.ps1` 增量 + 开关独立启停验收 | 依赖 TASK 1 ~ 3 |
| **TASK 5** | `phase_3c_05_TASK5_UI_CORE_AND_README.md` | 前端 4 个核心绩效页 + 动态路由挂载 + 双仓库 `README.md` 维护 | 依赖 TASK 1 ~ 4 |