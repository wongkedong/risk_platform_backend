# Phase 4A 全局规格总纲（底座质变、低实施成本套件与 Docker 生产化压测）

> **阶段定位**：Spec-Driven Development — Phase 4A（从“业务迁移完结”迈向“性能质变、开发变简单、实施降本、彻底取代老系统”的新底座升级）
> **前置基线（节点 3 复核确认）**：
> - 后端仓库 `risk-platform-backend/`：7 个垂直切片全部就位（`masterdata`、`integration`、`monitoring`、`fivelevel`、`threelist`、`performance`、`stresstest`）；Flyway 已含 `V1_0_0` 与 `V3_4_0`；`tools/reconciliation-tool/fixtures/phase3-suite/` 全域对账套件与 `tools/ext-smoke-sample/` 已就绪；Docker 沙箱脚本位于 `deploy/docker/initdb/`（编号至 `05_`）。
> - 前端仓库 `risk-platform-ui/`：`packages/shared-ui`、`packages/datamid-admin`、`apps/risk-portal`（17 个业务页 + 壳层与中台页），已含 `deploy/docker/Dockerfile` 与 `deploy/nginx/risk-platform.conf`。
> **工作区约定**：`../legacy/` 绝对只读；Phase 4A 新增 MySQL 迁移脚本统一从 `V4_0_0__*.sql` 起号，Docker ClickHouse 增量脚本统一从 `06_`、`07_` 起号（修正 Phase 3D 双 `05_` 前缀重叠习惯）。

---

## 1. 背景与目标

Phase 1～3 已经清掉了老系统的技术栈与 80%+ 冗余表，但要避免新平台沦为“Spring Boot 3 + Vue 3 写出来的老系统”，Phase 4A 聚焦四项实质性底座升级（锁定决策 **1A / 2A / 3A / 4B**）：

1. **性能质变（2A）**：为高频驾驶舱、监控概览、绩效排名、五级分类汇总与压测摘要新增 **4 张 ClickHouse 主题窄表 + 物化视图预聚合**，避开 500 列级宽表实时扫描；落地 **查询 vs 重计算资源舱壁隔离**；验收 **Caffeine ↔ Redis 双模缓存切换**与 `DomainEvent` 失效一致性。
2. **开发变简单（声明式优先）**：将 `datamid` 升级为 **声明式语义视图与指标配置引擎**，把实体关联、指标口径、字典翻译与数据权限收口配置化，让常规查询页、看板卡片与导出通过配置生成，不再重复手写 CRUD 样板代码。
3. **实施成本骤降（3A 三件套）**：一次配齐 **标准入湖数据质量探针**（缺估值/主键重复/空值率突增/平台日断档自检）、**标品配置包版本化导入导出**（支持 Dry-Run 差分预览与回滚）、以及 **生产级 `./ext` 客户外挂脚手架**（`zgrisk` 出站推送 + 行内 SSO `AuthProviderExt`）。
4. **Docker 生产化与双规格压测（4B）**：打磨 `deploy/docker/docker-compose.yml` 资源硬限流、健康探针、`lite`（轻量版）/`full`（完整版）双规格预设与可选 `redis` Profile，配套备份恢复脚本与自动化性能压测基线。

---

## 2. 非目标（Out-of-Scope，严防越界）

- **不做全站前端视觉精修（1A）**：全站金融风 Design System、壳层重塑与详情抽屉交互升级留至 **Phase 4B** 独立收口；本期前端仅在 `datamid-admin` 挂载最简语义视图/配置包/数据质量管理入口。
- **不做裸机离线包与 `systemd`/`cgroups` 脚本（4B）**：本期聚焦 Docker Compose 生产化编排与容器级资源限流。
- **不破坏 Phase 3 对账基线**：所有新增窄表与物化视图与现有宽表读模型并存，`tools/reconciliation-tool/fixtures/phase3-suite/` 必须保持 100% 通过。
- **不破坏 7 个垂直切片隔离门禁**：`ArchitectureGatesTest` 必须持续全绿。

---

## 3. 整体增量架构

```text
risk-platform-backend/
├─ risk-app/src/main/resources/db/migration/
│  ├─ V4_0_0__init_semantic_engine.sql          # 【TASK 2】声明式语义视图与指标配置表
│  └─ V4_1_0__init_dq_and_config_pack.sql       # 【TASK 3】数据质量探针与标品配置包历史表
├─ risk-app/src/main/java/com/jxrisk/app/
│  ├─ platform/
│  │  ├─ resilience/                            # 【TASK 1】查询 vs 重计算资源舱壁隔离
│  │  ├─ cache/                                 # 【TASK 1】Caffeine <-> Redis 双模切换与一致性验证
│  │  ├─ dq/                                    # 【TASK 3】标准入湖数据质量探针
│  │  └─ configpack/                            # 【TASK 3】标品配置包导入导出（Dry-Run 差分 + 回滚）
│  └─ datamid/semantic/                         # 【TASK 2】声明式语义视图与指标配置引擎
├─ deploy/docker/
│  ├─ initdb/clickhouse/06_phase4a_clickhouse_narrow_mv.sql  # 【TASK 1】4 张主题窄表 + 物化视图
│  ├─ docker-compose.yml                        # 【TASK 4】生产化限流 + lite/full + redis Profile
│  ├─ .env.lite.example & .env.full.example     # 【TASK 4】双规格环境变量预设
│  ├─ backup.ps1 & restore.ps1                  # 【TASK 4】数据卷备份与恢复脚本
│  └─ OPS_RUNBOOK.md                            # 【TASK 5】生产运维与双规格交付手册
└─ tools/
   ├─ ext-customer-template/                    # 【TASK 3】生产级 ./ext 外挂脚手架（zgrisk + SSO）
   └─ perf-benchmark/                           # 【TASK 5】自动化性能压测与隔离验证工具
```

---

## 4. “防回退老系统”架构红线

1. **OLTP 与 OLAP 彻底分离**：新增语义配置、数据质量规则、配置包记录全部落 MySQL；ClickHouse 严禁写入交互式配置表，仅承接列式分析与物化视图预聚合。
2. **窄表优先**：高频驾驶舱、监控概览、绩效排名与压测摘要优先走主题窄表/物化视图，严禁在高频看板接口扫描 500 列级宽表。
3. **计算资源舱壁隔离**：交互查询与重型压测/万级导出必须运行在独立有界线程池与并发信号量中，禁止互相拖死。
4. **外挂零侵入**：客户定制逻辑（如 `zgrisk` 推送、行内 SSO）严禁写进 `risk-app` 主干，必须通过 `risk-ext-api` 放入 `./ext/`。

---

## 5. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_4a_01_TASK1_CK_NARROW_MV_AND_ISOLATION.md` | 4 张 CK 主题窄表/物化视图 + 资源舱壁隔离 + Caffeine/Redis 双模缓存 | Phase 3D 完成 |
| **TASK 2** | `phase_4a_02_TASK2_DECLARATIVE_SEMANTIC_ENGINE.md` | `datamid` 声明式语义视图与指标配置引擎 + 统一查询/导出 | 依赖 TASK 1 |
| **TASK 3** | `phase_4a_03_TASK3_LOW_COST_DELIVERY_KIT.md` | 数据质量探针 + 标品配置包导入导出 + 生产级 `./ext` 外挂脚手架 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_4a_04_TASK4_DOCKER_PROD_PROFILES_AND_DUAL_EDITION.md` | Docker 生产化限流编排 + `lite`/`full`/`redis` 双规格 + 备份恢复脚本 | 依赖 TASK 1 ~ 3 |
| **TASK 5** | `phase_4a_05_TASK5_PERF_BENCHMARK_AND_PHASE4A_VERIFY.md` | 自动化性能压测基线 + 全域回归验收 + 运维手册与双仓库 `README.md` | 依赖 TASK 1 ~ 4 |