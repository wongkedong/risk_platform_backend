# Phase 1 — TASK 2：MySQL/ClickHouse 方言、SQL 安全校验与单元/复合模型引擎

> **所属阶段**：Phase 1（中台数据访问与模型执行核心）
> **前置依赖**：TASK 1（`datamid-spi`、`risk-ext-api` 与门禁已通过）
> **定点参考老源码（仅只读核对细节）**：
> - `../legacy/jxdatamid/InvestVane/src/main/java/com/jixu/datamid/datamodel/service/impl/DataSourceServiceImpl.java`（SQL 模型与复合模型组装）
> - `../legacy/jxdatamid/InvestVane/src/main/java/com/jixu/datamid/api/Util/SqlInjectionUtil.java`（注入规则参考）
> - `../legacy/service-limitmanage/fxjx_batch/src/main/java/com/joyintech/writable_ck/service/JxCkServiceImpl.java`（CK 折叠写入语义参考）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `datamid-plugins` 中实现 **MySQL 8.0 方言插件** 与 **ClickHouse 方言插件**（PostgreSQL 仅留枚举与 `UNSUPPORTED_DIALECT` 桩），并通过 `META-INF/services/` 注册 SPI。
2. 在 ClickHouse 方言插件中实现**替代 `writable_ck` 的标准折叠写入引擎**：动态探测 `system.tables` 判断是否集群引擎与是否存在分区键，自适应执行临时表写入、`_sign = -1` 折叠删除、新行插入及 `OPTIMIZE TABLE ... FINAL`。
3. 在 `risk-app` 的 `datamid` 包中实现 **SQL 安全校验器**（防注入、防多语句、表白名单）与 **数据源连接池管理器**（兼容读取 `jxd_datamodel_datasource`）。
4. 实现 **SQL 单元模型与复合模型执行引擎**：兼容读取真实 MySQL 元数据表（`jxd_datamodel_single`、`jxd_datamodel_field`、`jxd_datamodel_readinfo`、`jxd_singlemodel_params`、`jxd_datamodel_dubbo`、`jxd_dmdubbo_field`、`jxd_dubmodel_params`、`cjc_class_index_map`），支持 `{param}` 绑定、`sqlFields[*]`/`sqlFields[a,b]` 动态投影、`sql_` 前缀参数剥离及复合模型循环依赖检测。

### Out-of-Scope（本 Task 严禁触碰）
- 不实现 Oracle、DB2、GBase、GoldenDB 方言。
- 不实现缓存持久化、任务队列调度与 ETL 文件/表流水线（留给 TASK 3）。
- 不实现 `fin` Python HTTP 调用（留给 TASK 4）。
- 不修改现有 MySQL/ClickHouse 元数据表结构。

---

## 2. 涉及文件清单

- **新增** `datamid-plugins/src/main/java/com/jxdatamid/plugin/dialect/mysql/MysqlDialectPlugin.java`
- **新增** `datamid-plugins/src/main/java/com/jxdatamid/plugin/dialect/clickhouse/ClickHouseDialectPlugin.java`
- **新增** `datamid-plugins/src/main/java/com/jxdatamid/plugin/dialect/clickhouse/ClickHouseCollapseWriter.java`
- **新增** `datamid-plugins/src/main/java/com/jxdatamid/plugin/dialect/postgres/PostgresDialectStubPlugin.java`
- **新增** `datamid-plugins/src/main/resources/META-INF/services/com.jxdatamid.spi.dialect.DataSourceDialectSpi`
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/security/SqlSafetyValidator.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/datasource/DataSourceRegistry.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/model/MetadataRepository.java`（读取 `jxd_datamodel_*` 与 `cjc_class_index_map`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/model/SqlTemplateRenderer.java`（处理 `{param}`、`sqlFields[...]`、`sql_` 前缀与 `appParamList` 条件追加）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/model/SqlUnitModelExecutor.java` & `CompositeModelExecutor.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/api/ModelQueryController.java`（暴露 `POST /api/v1/platform/models/{modelCode}/query`）
- **新增** `datamid-plugins/src/test/java/com/jxdatamid/plugin/dialect/`（方言与 CK 折叠写入单测）
- **新增** `risk-app/src/test/java/com/jxrisk/app/datamid/model/`（SQL 渲染、注入拦截、循环引用检测单测）

---

## 3. 详细技术规格

### 3.1 真实 MySQL 元数据表读取契约（严格锚定 `cebrisk_2.sql`）
- `jxd_datamodel_datasource`：主键 `SEQ_NO`；`DB_URL` 为 `varchar(1024)`（兼容 `host:port` 短串与完整 JDBC URL）；凭据列 `db_pass_code` 严禁打印至日志。
- `jxd_datamodel_readinfo`：查询 SQL 列名为保留字 **`` `SQL` ``**，所有 SQL 必须加反引号转义。
- `jxd_datamodel_single`（`MODEL_CODE varchar(100)`）、`jxd_datamodel_field`、`jxd_singlemodel_params`（含 `CRITERIA_LEFT`、`CALC_METHOD`、`DEFAULT_VALUE`、`must_not_empty`）。
- 复合模型 Join 关系表锁定为 **`cjc_class_index_map`**（主键 `CLASS_INFO_ID`，字段 `INDEX_TEXT`），配合 `jxd_datamodel_dubbo`、`jxd_dmdubbo_field`、`jxd_dubmodel_params` 解析子模型与 Join 边。

### 3.2 ClickHouse 自适应折叠写入规范（锚定 `tables_202612291700.csv`）
- 写入前查询 `system.tables` 获取目标表的 `engine_full` 与 `partition_key`：
  - 若 `engine_full` 包含 `Replicated` 且配置 `jxdatamid.ck.cluster-enabled=true`，才拼接 `ON CLUSTER {clusterName}` 与 `SYSTEM SYNC REPLICA`。
  - 若 `partition_key` 为空（如当前基线 4 张表 `dwd_ast_info`、`tag_st_*` 均无分区），执行无分区 `OPTIMIZE TABLE {table} FINAL`；否则按受影响分区执行 `OPTIMIZE TABLE {table} PARTITION '{p}' FINAL`。
- 更新/删除流程：建临时表 `{table}_tmp_{timestamp}_{rand}` → JDBC `addBatch` 批量写临时表 → 对匹配主键的旧行插入 `_sign = -1` 抵消行 → `INSERT INTO {table} SELECT * FROM {tmp}` → 执行 `OPTIMIZE` → `finally` 块强制 `DROP TABLE IF EXISTS {tmp}`。

### 3.3 SQL 安全校验与模板渲染规则
- **只读查询校验**：仅放行 `SELECT`/`WITH` 开头语句；拦截 `;` 多语句堆叠、`--`/`/*` 注释及 DDL/DML 关键字（`DROP`/`ALTER`/`TRUNCATE`/`DELETE`/`UPDATE`/`INSERT`）。
- **占位符规则**：
  - `{paramName}`：强制转为 JDBC `?` 参数化绑定，严禁字符串拼接；缺省且 `must_not_empty=1` 时抛出错误码 `10001`。
  - `${paramName}`：默认禁止，仅允许显式标记为 `TRUSTED_IDENTIFIER` 且通过白名单正则 `[A-Za-z0-9_]+` 的列名/表名。
  - `sqlFields[*]` / `sqlFields[col1,col2]`：使用正则/AST 安全替换，禁止沿用老代码固定下标 `insert(6, ...)` 的脆弱逻辑。
  - `sql_` 前缀参数：入参中以 `sql_` 开头的键剥离前缀并入 SQL 参数集，空字符串值按老语义忽略；未传 `maxRows` 时默认上限 `10000` 行防爆内存。
- **复合模型循环检测**：执行前对子模型引用图做 DFS 环检测，发现环立即阻断并抛出错误码 `20004`（`MODEL_CYCLE`）。

---

## 4. 依赖与防回归约束

- **不破坏 TASK 1 门禁**：`datamid-plugins` 仅依赖 `datamid-spi` 与 MySQL/ClickHouse JDBC 驱动，严禁反向依赖 `risk-app`。
- **老表兼容**：仅对老元数据表执行只读查询（Phase 1 不提供修改老表触发器或表结构的功能）；必须兼容 `dwd_ast_info` 等表的历史拼写列名，禁止做列名自动纠错。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-01 | 正常 | MySQL 方言分页查询与元数据探测（含 `jxd_datamodel_readinfo` `` `SQL` `` 列） | 返回正确 `TabularResult`（含 `ColumnMeta` 与 `totalRows`），无 SQL 语法错 |
| T2-02 | 正常 | ClickHouse 方言在“无分区 `CollapsingMergeTree(_sign)`”下执行更新与删除 | 正确走临时表 + `_sign=-1` + 无分区 `OPTIMIZE FINAL` 并清理临时表 |
| T2-03 | 正常 | 渲染含 `{DATA_DATE}`、`{PORT_IDS}`、`sqlFields[PORT_ID,RAT]` 及 `sql_LIMIT` 的样本 B 风格 SQL | 正确参数化绑定，生成合法分页 SQL 并返回结果 |
| T2-04 | 异常/安全 | 传入含 `; DROP TABLE` 或 `1=1 --` 的 SQL/参数 | `SqlSafetyValidator` 拦截并抛出错误码 `20002` |
| T2-05 | 异常/边界 | 复合模型 A 引用 B、B 引用 A；或请求 `POSTGRESQL` 方言 | 分别抛出 `20004`（循环引用）与 `20003`（不支持方言） |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- MySQL/ClickHouse 方言、SQL 安全校验、单元与复合模型执行引擎单测全绿，且 `ArchitectureGatesTest` 无违规。

### 可执行验收命令
```bash
# 运行 TASK 2 涉及模块的全部测试与架构门禁
mvn test -pl datamid-plugins,risk-app -Dtest="*Dialect*,*Sql*,*Model*,ArchitectureGatesTest"
```