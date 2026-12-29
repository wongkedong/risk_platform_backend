# Phase 1 — TASK 3：轻量缓存与任务队列、双源插件加载器与样本 A ETL 插件

> **所属阶段**：Phase 1（中台运行态基础设施与可插拔 ETL 闭环）
> **前置依赖**：TASK 1（SPI）、TASK 2（MySQL/ClickHouse 方言）
> **定点参考老源码（仅只读核对细节）**：
> - `../legacy/adapter/JixuCenter/JixuAdapter/src/main/java/com/jixu/adapter/service/impl/DataServiceCenter.java`（临时表行数校验与幂等合并流程）
> - `../legacy/adapter/JixuCenter/JixuAdapter/src/main/java/com/jixu/adapter/dbexe/ExeClickHouseScripts.java`（CK 目标合并与 `IS_MODIFY` 规则）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app` 中落地 **轻量模式缓存实现（Caffeine）**：严格按八段式 Key 生成、`CacheEnvelope` 包装、防击穿互斥锁（`singleflight`）、负缓存（30~60s）、L1（按 `bizDates`+`tags`/`modelRefs` 精准失效）、L2（命名空间限流全清）与 L3（`cache_epoch` 自增兜底）。
2. 通过 Flyway 新增中台/ACL 治理表（前缀 `jx_acl_*`，不改老表）：`jx_acl_task`（统一 8 态任务表）、`jx_acl_idempotency`（幂等去重表）、`jx_acl_cache_invalidation_log`（缓存失效审计表），并落地基于数据库任务表 + 隔离线程池的 **轻量任务队列实现**（`DbLocalTaskQueue`）。
3. 实现 **双源插件加载器（`DualSourcePluginManager`）**：加载 classpath 内置插件与 `./plugins/*.jar` 外部插件，对外部 JAR 启用 `child-first` 类加载隔离（`com.jxdatamid.spi.*` 与 `org.slf4j.*` 父优先）与 `pluginId` 冲突阻断。
4. 实现 **ETL 流水线编排器**（分块流式 `Reader → Processor → Writer` + 行数对账 + 检查点提交）及 **样本 A 样板 ETL 插件**（MySQL → ClickHouse `dwd_ast_info`，覆盖 171 列、非空默认值与历史拼写白名单）。

### Out-of-Scope（本 Task 严禁触碰）
- 不实现 Redis/分布式队列重型插件（留至 Phase 4）。
- 不迁移老 `adapter` 的 `adp_forms` 旧前端页面、HDFS 或邮件 Reader。
- 不实现 `fin` 与 `fxjx_batch` HTTP 适配器（留给 TASK 4）。

---

## 2. 涉及文件清单

- **新增** `risk-app/src/main/resources/db/migration/V1_0_0__init_jx_acl_tables.sql`（创建 `jx_acl_task`、`jx_acl_idempotency`、`jx_acl_cache_invalidation_log`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/cache/`（`CacheKeyBuilder.java`、`CaffeineResultCache.java`、`CacheInvalidationService.java`、`LocalDistributedLock.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/queue/`（`DbLocalTaskQueue.java`、`IsolatedExecutorConfig.java`、`TaskStateMachine.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/plugin/`（`PluginIsolatedClassLoader.java`、`DualSourcePluginManager.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/etl/EtlPipelineOrchestrator.java`
- **新增** `datamid-plugins/src/main/java/com/jxdatamid/plugin/etl/sample/`（`JdbcChunkReaderPlugin.java`、`DwdAstInfoProcessorPlugin.java`、`ClickHouseIdempotentWriterPlugin.java`）
- **新增** `datamid-plugins/src/main/resources/META-INF/services/com.jxdatamid.spi.etl.EtlReaderSpi`（及 `EtlProcessorSpi`、`EtlWriterSpi`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/cache/CaffeineResultCacheTest.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/datamid/plugin/DualSourcePluginManagerTest.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/datamid/etl/EtlPipelineOrchestratorTest.java`

---

## 3. 详细技术规格

### 3.1 八段式缓存 Key 与 L1/L2/L3 失效
- `CacheKeyBuilder` 统一生成 `{v1}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}`；`paramDigest` 为参数按 Key 字典序规范化 JSON（剔除 null/空串、日期 ISO、数值去尾零）的 SHA-256 前 16 位 hex。
- 业务代码严禁自行拼接 Key；缓存失败结果（`null` 或上游失败）仅允许走短 TTL 负缓存（默认 30s），禁止长缓存失败态。
- `CacheInvalidationService` 维护内存/索引元数据，收到失效指令时优先按 `bizDates` + `modelRefs`/`tags` 执行 L1 精准淘汰；无法定位范围时降级 L2（同命名空间 5 分钟限流防雪崩）；总线上游异常时自增 `cache_epoch`（L3），读缓存时校验 `envelope.epoch < currentEpoch` 视为未命中。

### 3.2 `jx_acl_task` 建表与状态机约束
- `jx_acl_task` 核心列：`task_id` (PK), `instance_id`, `parent_instance_id`, `queue_name`, `task_type`, `state` (8 态), `progress_percent`, `idempotency_key`, `biz_date`, `payload_json`, `result_ref_json`, `error_code`, `error_message`, `retry_count`, `max_retry`, `lock_version` (乐观锁), `lease_expire_at`, `created_at`, `updated_at`。
- `TaskStateMachine` 所有状态流转必须带 `WHERE task_id = ? AND state = ? AND lock_version = ?` CAS 更新；终态（`SUCCEEDED`/`FAILED`/`CANCELLED`/`TIMEOUT`）拒绝任何二次变更。
- `IsolatedExecutorConfig` 按队列名（`etl-streaming`、`etl-whole-task`、`fin-heavy`、`export-async`）创建独立有界线程池，禁止使用无界队列或 `CallerRunsPolicy` 反压 Web 线程。

### 3.3 双源插件隔离与冲突治理
- `DualSourcePluginManager` 先加载 classpath 内置插件，再按文件名排序扫描 `${jxdatamid.plugin-dir:./plugins}/*.jar`。
- 若外部插件 `pluginId` 与内置插件或另一外部插件重复，**阻断加载并抛出冲突异常**（打印冲突双方路径与版本），禁止静默覆盖。
- `PluginIsolatedClassLoader` 对 `java.*`、`javax.*`、`jakarta.*`、`com.jxdatamid.spi.*`、`org.slf4j.*` 走父优先，其余依赖走子优先。

### 3.4 样本 A（`DWD_AST_INFO`）ETL 流水线规则
- 读取块大小默认 `chunkSize = 10000`，严禁全量读入堆内存。
- 写入前先写 `<target>_TMP`，完成后校验 `tmpRowCount == readCount - filteredCount`；若行数不一致，立即回滚并标记任务 `FAILED`（错误码 `30002`）。
- 保留 `IS_MODIFY = 'N'` 跳过更新语义；对 `dwd_ast_info` 非 `Nullable` 列（`COL_RATE` 默认 `0`、`REPO_INITIAL_DATE`/`REPO_DUE_DATE` 默认 `1970-01-01`）与历史拼写列（`OUPON_SPECIES`、`STOCT_INVEST_NATURE`、`CHENG_TOU_ELVEL`、`CHENG_TOU_FALG`）做显式白名单映射。
- 写入成功提交后，发布 `ETL_PLUGIN_LOAD` 成功事件（携带 `affectedTables=["dwd_ast_info"]` 与 `bizDate`），自动触发 L1 缓存失效。

---

## 4. 依赖与防回归约束

- 必须通过 TASK 1 的 `ArchitectureGatesTest`（严禁在 `datamid-plugins` 引入 Spring 注解或业务域依赖）。
- Flyway 仅创建 `jx_acl_*` 新表，严禁 `DROP`/`ALTER` 任何现有 `jxd_*`/`adpt_*`/`cjc_*` 表。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3-01 | 正常 | 相同参数并发 50 线程调用 `ResultCacheSpi.getOrCompute` | 回源 `loader` 仅执行 1 次；触发对应 `bizDate` L1 失效后下次请求重新回源 |
| T3-02 | 边界 | 触发 `incrementEpoch`（L3 降级）后读取旧缓存 | 旧 `CacheEnvelope` 因 `epoch` 过期被判定未命中 |
| T3-03 | 异常/并发 | 对 `SUCCEEDED` 终态任务再次发起 `RUNNING`/`FAILED` CAS 更新 | 状态机拒绝更新并保持 `SUCCEEDED` 不变 |
| T3-04 | 异常/隔离 | 在临时 `./plugins/` 放入重复 `pluginId` 的 JAR | `DualSourcePluginManager` 阻断加载并输出冲突 JAR 路径 |
| T3-05 | 正常/幂等 | 运行样本 A（`DWD_AST_INFO`）流水线两次（含非空列缺失与历史拼写列） | 自动补全安全默认值，两次执行结果幂等，行数一致且触发 L1 缓存失效日志 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 轻量缓存、DB 任务队列、双源插件加载器与样本 A 流水线单测全部通过，Flyway 迁移脚本可在空库/基线库无报错执行。

### 可执行验收命令
```bash
mvn test -pl datamid-plugins,risk-app -Dtest="*Cache*,*Queue*,*Plugin*,*Etl*,ArchitectureGatesTest"
```