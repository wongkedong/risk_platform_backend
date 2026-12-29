# Phase 1 全局规格总纲（数据中台微内核、插件底座、ACL 防腐层与对账基线）

> **阶段定位**：Spec-Driven Development — Phase 1（后端底座与中台闭环）
> **工作区约定**：新主仓库 `risk-platform-backend/`（独立 Git）与只读老代码区 `../legacy/` 同级；AI 编程工具主工作目录为 `risk-platform-backend/`，**严禁修改 `../legacy/` 下任何文件**，仅允许按各 Task 指定的老文件路径定点核对细节。
> **技术基线**：JDK 17 + Spring Boot 3.5.x + Spring Modulith + Maven 3.9.x + Flyway + MySQL 8.0 + ClickHouse（`CollapsingMergeTree(_sign)`）。

---

## 1. 背景与目标

老系统由 7 个碎片化服务（`ycweb`、`dpweb`、`limit_manage`、`jxdatamid`、`adapter`、`fin`、`ycbatch`/`fxjx_batch`）组成，存在中间件堆砌（Dubbo、Hazelcast、Ehcache、Eureka、Gateway、`WEB-INF/lib`）、压测吃满资源拖垮在线查询、实施运维成本高、定制化污染主干等核心痛点。

Phase 1 的核心目标是**建立极简、高复用、轻重绝对增量、支持深度定制外挂的新后端底座**，并跑通后端中台与兼容区的端到端闭环：
1. **4 模块标品架构落地**：收敛为 `datamid-spi`、`datamid-plugins`、`risk-ext-api`、`risk-app`（单 JAR 多角色 `--app.role=all|biz|datamid|worker` + `PropertiesLauncher` 支持 `-Dloader.path=./ext` 客户外挂包）。
2. **中台微内核与双源插件**：实现 MySQL + ClickHouse 方言（含替代 `writable_ck` 的标准 `_sign` 折叠写入）、SQL 注入安全校验、SQL 单元/复合模型执行、轻量模式基础设施（Caffeine + DB 任务表队列）及 `./plugins/` 隔离加载器。
3. **兼容区 ACL 闭环**：在不修改 `fin` 算法和 `fxjx_batch` 核心逻辑的前提下，完成 `fin-online`/`fin-heavy` 动静分离路由、`getPyResult` 适配、异步压测 8 态状态机与 SSE 推送、`fin` 反向兼容被调端点，以及跑批回调驱动的缓存精准失效。
4. **外挂与对账基线**：验证 `./ext` 客户定制外挂包加载机制，落地自动化金融精度对账工具骨架并跑通首期垂直冒烟。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

以下内容**严禁在 Phase 1 中实现或改动**：
- **前端工程**：不初始化 `risk-platform-ui`、不写任何 Vue/TS 页面（留至 Phase 2）。
- **业务域迁移**：不迁移 `limit_manage/api` 下的 43 个业务模块，不搬运 `fxjx_base` 的 564 个实体/357 个 Mapper（留至 Phase 3）。
- **统一登录与 RBAC**：不在 Phase 1 重写登录、验证码、UPMS 菜单权限（仅在 `risk-ext-api` 预留认证扩展点接口，实现留至 Phase 2）。
- **重型分布式中间件**：不引入 Redis 集群、Kafka/RabbitMQ、Hazelcast、Ehcache、Eureka、Nacos、Dubbo、Quartz（重型基础设施扩展包留至 Phase 4）。
- **非锁定数据库方言**：不实现 Oracle、DB2、GBase、GoldenDB、HDFS；PostgreSQL 仅保留方言枚举与桩接口。
- **核心资产内部代码**：严禁修改 `../legacy/fin_indicators/`、`../legacy/service-limitmanage/fxjx_batch/` 内部算法与业务代码。
- **Python 并行协调表**：严禁主动修改或覆盖 `cjc_dask_config`、`jxp_batch_run_coord`、`jxp_group_job`、`jxp_job_log` 四张表的既有数据与结构。

---

## 3. 整体架构与数据流

### 3.1 标品 4 模块拓扑（唯一主仓库）

```text
risk-platform-backend/
├─ pom.xml                           # 父 POM（JDK17 + Spring Boot 3.5.x + Enforcer 门禁）
├─ datamid-spi/                      # 【模块1】纯契约（仅 JDK17 + slf4j-api，零框架、零金融业务词）
├─ datamid-plugins/                  # 【模块2】内置标准插件（MySQL/ClickHouse 方言 + 样本 A ETL 插件）
├─ risk-ext-api/                     # 【模块3】业务扩展点 SPI、统一响应/错误码、CacheEnvelope、事件契约
├─ risk-app/                         # 【模块4】唯一标品可执行 JAR（PropertiesLauncher + Spring Modulith）
│  └─ src/main/java/com/jxrisk/app/
│     ├─ platform/                   # 底座：角色路由校验、扩展点注册中心、缓存治理、统一异常处理
│     ├─ datamid/                    # 中台微内核：数据源管理、SQL 模型引擎、轻量调度/队列、插件加载器
│     ├─ acl/                        # 防腐层：fin-online/heavy 路由、压测状态机/SSE、fxjx_batch、fin 反向兼容
│     └─ features/                   # 垂直切片占位目录（Phase 3 迁入业务切片，Phase 1 仅保留包边界校验）
└─ tools/
   ├─ ext-smoke-sample/              # 客户外挂包 ./ext/ 冒烟样板（独立打 jar，不打入 risk-app.jar）
   └─ reconciliation-tool/           # 金融精度自动化对账工具（CLI / 可被 CI 调用）
```

### 3.2 核心数据流
1. **模型查询流**：调用方 → `datamid` 模型执行端口 → SQL 安全校验 + 缓存查询（八段 Key）→ MySQL/ClickHouse 方言插件执行（或经 `acl` 路由至 `fin-online`）→ 输出统一 `TabularResult`。
2. **ETL 跑批流**：`datamid` 调度器 → 双源插件加载器定位 `EtlPipeline` 插件 → 分块流式 `Reader → Processor → Writer`（写 `<target>_TMP` → 行数校验 → 幂等合并/`_sign` 折叠）→ 提交检查点 → 发布 `ETL_PLUGIN_LOAD` 事件触发 L1 缓存失效。
3. **异步压测/导出流**：调用方 → `acl` 幂等键校验 → 写入 `jx_acl_task`（`QUEUED`）→ 隔离队列路由至 `fin-heavy` → 状态机流转（CAS 更新）+ SSE `/api/v1/acl/tasks/{taskId}/events/stream` 推送 → 终态回调触发缓存失效。
4. **`fin` 反向兼容流**：`fin`（155 个 notebook）→ `acl` Inbound Legacy Facade（`/dataModel/getModelConfigList`、`/dataModel/getAllDbConnList`、`/port/getUserPortList`、`/export/exportStatusUpdate` 及别名 `/export/pythonExportFinished`）→ 读取兼容元数据表/更新 `export_task`。

---

## 4. 跨 Task 共享契约（所有 Task 必须严格遵守）

### 4.1 统一 8 态任务状态机（`TaskState`）
全系统唯一对外枚举：`PENDING_SUBMIT`、`QUEUED`、`RUNNING`、`CANCELLING`、`SUCCEEDED`、`FAILED`、`CANCELLED`、`TIMEOUT`。
- `FORCED` 仅为调度属性 `forced=true`，**严禁**作为状态枚举值。
- 终态（`SUCCEEDED`/`FAILED`/`CANCELLED`/`TIMEOUT`）不可回退；状态更新必须基于乐观锁/CAS。
- 事件状态字段使用 `SUCCEEDED`、`FAILED`、`TIMED_OUT`、`CANCELLED`、`PARTIAL`（`TaskState.TIMEOUT` 映射事件 `TIMED_OUT`）。

### 4.2 统一响应体与 5 位错误码分段
- `ApiResponse<T>`：`{ code, message, data, traceId, timestamp, path, details }`。
- 成功固定 `code = "0"`；分页时 `data` 为 `PageResult<T>{ items, total, pageNo, pageSize, hasMore }`。
- 错误码分段：`10xxx`（通用参数/幂等/限流）、`20xxx`（中台内核/模型/方言）、`30xxx`（ETL 插件）、`40xxx`（`fin` ACL）、`50xxx`（`fxjx_batch` ACL）、`60xxx`（业务域）、`70xxx`（认证权限）、`80xxx`（缓存/基础设施）、`90xxx`（系统兜底）。

### 4.3 统一八段缓存 Key 与 `CacheEnvelope`
- Key 格式：`{namespaceVersion}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}`
- `CacheEnvelope` 包含：`cacheKey, namespace, namespaceVersion, tenantId, domain, cacheName, scope, bizDateOrLatest, primaryKey, bizDates[], tags[], modelRefs[], paramsDigest, createdAt, ttlSec, sourceVersion, epoch`。
- 失效三级：L1（按 `bizDates` + `modelRefs`/`tags` 精准淘汰）、L2（命名空间限流全清）、L3（`cache_epoch` 自增兜底）。

### 4.4 真实基线 DDL 锁定清单（基于 `cebrisk_2.sql` 与 `tables_202612291700.csv`）
- **MySQL 真实表名与列名纠偏（严禁 AI 猜测或“自动纠错拼写”）**：
  - `cjc_view`：真实列名为 `VIEW_NAME`、`VIEW_PARAMS`（非 `APP_NAME`/`APP_PARAMS`）。
  - `jxd_datamodel_readinfo`：包含保留字列 `` `SQL` ``，SQL 语句必须反引号转义。
  - `jxd_datamodel_datasource`：`DB_URL` 为 `varchar(1024)`。
  - 复合模型 Join 关系表为 `cjc_class_index_map`（`CLASS_INFO_ID` + `INDEX_TEXT`），库中不存在 `jxd_model_index_map`。
  - `export_task`：真实列名为历史拼写 **`REUSLT_FILE`**（严禁改为 `RESULT_FILE`），含 `LOCK_VERSION`、`DEL_FLAG`。
  - `jxd_interfacelog`：按年 RANGE 分区表，复合主键 `(seq_no, endtime)`，写入时 `endtime` 必须非空。
  - `tm_sys_parameter`：`SYSID`、`PARACODE`、`PARAVALUE`（存储 `TICM-ZT` 缓存开关等参数）。
- **ClickHouse 真实引擎与字段约束**：
  - `dwd_ast_info`、`tag_st_asset_ind_value`、`tag_st_port_ind_value`、`tag_st_port_ind_value_exp` 均为单机引擎 `CollapsingMergeTree(_sign)` 且**无 `PARTITION BY`**。
  - 保留历史拼写白名单：`OUPON_SPECIES`、`STOCT_INVEST_NATURE`、`CHENG_TOU_ELVEL`、`CHENG_TOU_FALG`（`dwd_ast_info`）、`AVG_REMAIN_DURAION`（`tag_st_port_ind_value`）。
  - `dwd_ast_info` 非 `Nullable` 列（如 `COL_RATE Decimal(30,14)`、`REPO_INITIAL_DATE Date`、`REPO_DUE_DATE Date`）写入时必须填充类型安全默认值。

---

## 5. 全局不变量与防回归红线

1. **SPI 纯净红线**：`datamid-spi` 禁止出现 Spring/MyBatis/JDBC/缓存/RPC 依赖，禁止出现任何金融业务术语（如 `portfolio`、`limit`、`stresstest`、`fivelevel`、`risk`）。
2. **老包清零红线**：新仓库内 `com.jixu.*`、`com.joyintech.*`、`com.cebwm.*` 引用数必须为 `0`；禁止引入 Dubbo、Hazelcast、Ehcache、Eureka、Nacos、Quartz、`WEB-INF/lib`。
3. **单向依赖红线**：`datamid-spi` ← `datamid-plugins` / `risk-ext-api` ← `risk-app`；`risk-app` 内 `platform`、`datamid`、`acl`、`features` 之间由 Spring Modulith / ArchUnit 强制单向隔离。
4. **安全与脱敏红线**：所有动态 SQL 必须经安全校验；禁止信任前端自报 `curUser`；日志严禁打印密码、Token、完整 `port_ids` 列表或 `root/data` 原始行数据。
5. **只读保护红线**：`../legacy/` 目录绝对只读；对账与冒烟测试不得污染生产数据。

---

## 6. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_1_01_TASK1_REPO_SPI_AND_GATES.md` | 4 模块骨架、`PropertiesLauncher`、`--app.role`、静态门禁、`datamid-spi` 与 `risk-ext-api` 契约 | 无（最先执行） |
| **TASK 2** | `phase_1_02_TASK2_DIALECT_AND_SQL_MODEL.md` | MySQL/ClickHouse 方言（含 `_sign` 折叠写入）、SQL 安全校验、SQL 单元/复合模型执行引擎 | 依赖 TASK 1 |
| **TASK 3** | `phase_1_03_TASK3_INFRA_AND_ETL_PLUGIN.md` | 轻量缓存（Caffeine+L1/L2/L3）与 DB 队列（`jx_acl_*`）、双源插件隔离加载器、样本 A ETL 插件 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_1_04_TASK4_ACL_FIN_AND_BATCH.md` | `acl` 出站（`fin` 双组路由/压测状态机/SSE/`fxjx_batch`）、`fin` 反向兼容入口、跑批缓存失效闭环 | 依赖 TASK 1、2、3 |
| **TASK 5** | `phase_1_05_TASK5_EXT_SMOKE_AND_RECON.md` | `./ext` 外挂包冒烟样板、金融精度自动化对账工具骨架、Phase 1 端到端垂直冒烟回归 | 依赖 TASK 1 ~ 4 |