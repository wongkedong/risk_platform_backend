# TASK-0.2：`jxdatamid` 微内核边界与 SPI 契约冻结

> 执行阶段：Phase 0（只读静态分析，未修改任何老系统源码/配置，未生成任何业务实现代码）
> 前置输入：`docs/phase0/01_audit_and_decommission.md`
> 证据口径：全部契约条款基于工作区真实源码（`jxdatamid/**`、`adapter/JixuCenter/**` 等）反推；Python 算法服务、私有 jar 内部实现不在工作区，涉及处标注 `[待人工补充：未扫描到源码]`。本文档只冻结边界、模型、接口职责与验收标准，不包含任何实现代码。

---

## 1. 微内核定位与架构红线

### 1.1 `jxdatamid` 微内核定位

`jxdatamid` 重新定位为**零业务耦合、可轻量（单进程/裸机）也可重型（集群）部署的数据中台**，由三部分组成：

| 组成 | 定位 | 允许包含 | 明确不包含 |
|---|---|---|---|
| `jxdatamid-spi` | 契约冻结层（纯接口、模型、枚举、异常） | 插件元信息、执行上下文、二维结果集、任务状态机与异步回执、四大 SPI 接口定义、统一异常码 | 任何框架注解/基类/工具实现、任何业务术语字段、任何驱动/JDBC 依赖、任何老包引用 |
| `jxdatamid-kernel` | 微内核运行时（编排与默认基线实现） | SPI 注册中心/类加载器、流水线编排、任务状态机落库、轻量缓存/队列默认实现、方言路由、SQL 安全校验、元数据解析与血缘 | 具体业务域逻辑（投资风控、合规、限额、产品/组合/资产/业绩/风险标签等） |
| 插件层（内置 + 外部 JAR） | 所有可变能力的承载单元 | 方言适配（MySQL/PG/Oracle/ClickHouse/DB2/GBase/GoldenDB）、SQL/Python/异步/外部批处理模型执行适配、ETL Reader/Transform/Writer、轻/重型缓存与队列实现、指标库与数据模型元数据管理、血缘解析 | 跨插件直接类引用、把业务逻辑写回内核 |

业务侧（5 大业务域、`fin` Python 算法服务、`ycbatch` Java 限额批处理）只能通过内核暴露的**端口（Port）**调用，不得直接依赖 `jxdatamid-spi` 内部实现类，也不得反向被内核引用业务类型。

### 1.2 架构红线（可自动检查）

| 红线 | 约束内容（验收口径） |
|---|---|
| R1 零金融业务术语 | `jxdatamid-spi` 模块的类名、字段名、枚举值、常量、注释标题、配置文件、JSON Schema 中不得出现投资风控/资管业务术语（示例禁用词表：组合、产品、资产、证券、持仓、净值、收益、收益率、归因、Brinson、Campisi、合规、限额、风控、压力测试、监管、评级、债权、债券、基金、股票、交易、凭证、估值、标的、行业分类、投资经理）。允许通用数据词汇：`Metric`/`Label`（泛指标签）、`Model`、`Dataset`、`Column`、`Source`、`Sink`、`Pipeline`、`Task`、`Batch`、`Date`、`Tenant`。内核与内置通用插件按同一词表做告警级扫描，业务术语命中率必须为 0 才允许合并。 |
| R2 零重型框架依赖 | `jxdatamid-spi` 只允许依赖 JDK 17 标准库与可选 `org.slf4j:slf4j-api`；禁止 Spring/Spring Boot/Spring Cloud、MyBatis/PageHelper/Hibernate/JPA、Dubbo/Feign、Redis 客户端、Ehcache/Hazelcast、Quartz、fastjson/Jackson 等任何框架或序列化实现（序列化协议由内核定义数据形状，编解码由宿主注入）。`jxdatamid-kernel` 不得依赖旧包 `com.jixu.*`、`com.joyintech.*`（`com.joyintech.jupiter.cache.*` 内嵌源码亦不保留）。 |
| R3 构建期依赖拦截 | ① Maven `maven-enforcer-plugin` 的 `bannedDependencies` 对 `jxdatamid-spi`/`jxdatamid-kernel` 生效，禁止坐标包括 `org.springframework*`、`org.mybatis*`、`com.github.pagehelper`、`org.hibernate*`、`com.alibaba*`、`org.apache.dubbo*`、`com.hazelcast*`、`net.sf.ehcache*`、`org.ehcache*`、`redis.clients*`、`org.quartz-scheduler*`、全部 JDBC 驱动（`com.mysql*`、`org.postgresql*`、`com.clickhouse*`、`com.oracle*`、`com.ibm.db2*`）；② ArchUnit / 字节码扫描规则：spi 模块禁止出现 `@Component/@Service/@RequestMapping/@Cacheable/@Transactional` 等框架注解、禁止 `java.sql`/`javax.sql` 直接出现在 spi 接口签名中；③ 依赖白名单门禁：CI 对 `dependency:tree` 做差异白名单校验，新增依赖未在白名单即失败；④ 术语扫描门禁：对 `jxdatamid-spi` 执行禁用词正则扫描，命中即失败；⑤ 旧包依赖门禁：新模块中 `com.jixu.*`/`com.joyintech.*` 引用数必须为 0。 |
| R4 单向依赖与防腐 | 新模块依赖只能沿拓扑单向流动（见 1.3）；`fin`/`ycbatch` 内部算法与代码不动，通过各自 ACL 防腐插件接入，不得被内核或业务域直接依赖；老系统（`InvestVane`、`JixuUtil`、`JixuAdapter`）在迁移完成前只读不可被新模块 `compile` 依赖。 |
| R5 资源隔离 | 整任务聚合任务、异步导出、外部批处理调用必须运行在独立限流线程池/队列中，不允许使用无界队列或与交互式在线查询共享默认线程池（对应 Phase 0 审计第 6 节 #13）。 |

### 1.3 新后端模块单向依赖拓扑与禁止依赖矩阵

依赖方向（只允许由右向左/由下向上，`→` 表示“只能依赖”）：

```
业务域模块（5 大业务域）/ 前端 BFF
        │ 只能依赖 kernel-api（端口、DTO）
        ▼
jxdatamid-app（轻量单体装配 | 重型集群装配）
        │
        ├── jxdatamid-plugins-builtin（方言/模型/ETL/元数据/缓存/队列内置插件）
        │           │
        │           ▼
        └────► jxdatamid-kernel ◄── jxdatamid-infra-light / -heavy（可切换基础设施实现）
                    │
                    ▼
              jxdatamid-spi
```

禁止依赖矩阵（行=被检查模块，列=不可依赖对象）：

| 模块 \ 依赖对象 | `jxdatamid-spi` | `jxdatamid-kernel` | 内置/外部插件 | 轻/重型基础设施实现 | 业务域模块 | `fin`(Python)/`ycbatch` | 老系统包 `com.jixu.*`/`com.joyintech.*` | 重型框架（Spring/MyBatis/Redis 客户端/Hazelcast/Ehcache/Quartz 等） |
|---|---|---|---|---|---|---|---|---|
| `jxdatamid-spi` | — | 禁止 | 禁止 | 禁止 | 禁止 | 禁止 | 禁止 | 禁止 |
| `jxdatamid-kernel` | 允许 | — | 仅允许通过 SPI 注册表发现，禁止 `compile` 依赖具体插件实现 | 仅允许 SPI，禁止依赖具体实现类 | 禁止 | 禁止 | 禁止 | 仅宿主内允许引导依赖，内核核心逻辑禁止 |
| 插件实现 | 允许 | 允许（仅公开扩展点） | 禁止跨插件直接类引用（只允许 SPI 与共享只读库约定） | 禁止 | 禁止 | 禁止 | 禁止 | 仅插件自身打包/隔离层允许，不得泄漏到 SPI 签名 |
| 业务域模块 | 禁止直连（只经 kernel-api） | 仅允许公开端口，禁止 DAO/实体穿透 | 禁止 | 禁止 | 同域内允许 | 禁止直连，必须经 ACL 插件 | 禁止 | 业务域自身框架依赖与中台边界隔离 |
| `fin`/`ycbatch` | 禁止 | 禁止 | 禁止 | 禁止 | 禁止 | 本体内 | 老代码保留期仅自身内部 | 内部不动，仅通过 ACL 插件外部调用 |

---

## 2. 老包到新 SPI 的精确映射与剥离清单

### 2.1 `jxdatamid` 核心包映射表

| 老包/类（证据路径） | 现职责（源码证据） | 映射到的新 SPI/内核能力 | 迁移处置说明 |
|---|---|---|---|
| `datamodel/dbconn/*`（`DBMysql`、`DBPostgre`、`DBOracle`、`DBClickHouse`、`DBDb2`、`UnKnownSql`） | 各数据库 `getConnection` 拼接 JDBC URL、AES 解密口令；MySQL/PG/CK 通过 `information_schema`/`system.columns` 反查列元数据；Oracle/DB2 的 `getTableCloumns` 直接 `return null` | **4.1 多数据源与方言 SPI** 的方言实现插件（内置插件：`dialect-mysql`、`dialect-postgresql`、`dialect-oracle`、`dialect-clickhouse`、`dialect-db2`、`dialect-gbase`（补齐，见下）） | `DbTypeEnum` 中 `GBASE("5")` 无对应连接实现类（`dbconn` 下无 `DBGbase`，工厂回退 `UnKnownSql`，后者 `DriverManager.getConnection(null,null,null)` 会抛异常），必须在契约中标记为“GBase 连接与元数据能力待补实现/确认存量需求”；Oracle/DB2 元数据能力需要在方言插件补齐或明确返回“不支持元数据探测”。 |
| `datamodel/design/*`（`DateSourceInterFace`、`DateSourceAbstract`、`DbTypeFunction`） | 数据源抽象：`dbConnect(dsDto,status)` 测连通（异常置 `status=2`）、`getTableCloumnList(sql,dsDto)` 用 jsqlparser 解析 SQL 表/列、把 `{...}` 占位符替换为 `null`、执行 `sql+" limit 1"`（对 Oracle/CK 并不通用）、`SqlInjectionUtil` 校验、按 bean 类型 `getDbType()` 注册工厂（未知类型回退 `UnKnown`） | **4.1 方言 SPI**：连接管理、连通性测试、SQL 元数据探测（列名/类型/注释/长度）、SQL AST 表列解析、方言分页/限流子句由方言插件负责 | 契约必须显式覆盖“未知方言 fail-closed”而非回退到空连接；探测 SQL 必须按方言生成无副作用分页（`limit 1`/`rownum`/`fetch first`），不得直接拼接原始 SQL；`{param}` 占位符 scrub 语义保留。 |
| `datamodel/service/*`（`DataSourceService`、`DataSourceServiceImpl`） | 数据源 CRUD、AES 加解密与刷新 Python 数据源缓存（`ext_tool/clear_cache`，cache_name `data_source_cache`）；单模型与复合模型保存/更新/删除（`_md`/`_cmd` 后缀规则、字段/读/写/参数分表落库）；调用 Python `getDetialModel`/`query_model_data`/`model_to_ind_funcs`/`get_ind_class_by_mode_code`；`runSingleModel`/`runComplexModel` 组装模型配置 | **4.2 统一模型执行 SPI**（模型元数据管理 + 执行编排 + 缓存刷新钩子）与 **4.4 缓存 SPI**（`data_source_cache` 失效） | 模型 CRUD 属于“元数据插件 + 内核元数据存储”，模型运行交付给模型执行适配器；`flushPyDataModel`、`addDataSource` 的跨节点缓存失效统一走 SPI 事件/回调，不再由业务 Service 直接 `RestTemplate` 循环节点。 |
| `datamodel/dto/*`、`datamodel/dubbodto/*`、`datamodel/constant/*` | 单元模型（`SingleModelDto`/`PyParamDto`/`ModelJsonDto`/`ReadSqlDto`/`WriteDataDto`/`SqlListDto`/`ParamListDto`/`FieldListDto`）、复合模型（`DubboModelDto`/`DubFieldDto`/`DubModParamDto`/`AppJoinKeyNew`）、枚举（`DbTypeEnum`/`DataModelEnum`/`ObjectDimEnum`/`TimeDimEnum`/`ApiClassIfyEnum`） | **第 3 章统一核心数据模型**（`ModelDefinition`/`CompositeModelDefinition`/`ColumnMeta`/`ParamDefinition`）+ SPI 枚举（方言类型、模型类型 `UNIT`/`COMPOSITE`、任务类别） | 业务属性如 `dataModelType=API/ZBK/SFK` 在契约中泛化为模型分类枚举（是否业务分类由业务域配置）；`ObjectDimEnum`/`TimeDimEnum` 属于通用分组/时间维度元数据，保留为通用枚举但移除“组合/资产”具体业务映射值，改由业务域标签扩展。 |
| `bld/dbsql/*`（`DbSqlServiceImpl`、`DbSqlController`、`DbSqlEnum`、`DBTs` mapper `DBSqlMapper.xml`） | 解析 ETL 接口 SQL 字段来源/别名（仅 PlainSelect、CASE/聚合/函数/多别名分支，无法解析时以 `##01##`/`##02##` 占位），写入 `JXD_BLD_TS` 血缘表；读取 `adpt_interfacesource`/`adpt_interfacecolconfig` 元数据 | 内核**元数据与血缘插件**（SQL 解析能力 + 血缘登记），SQL 解析内核能力同时服务于 4.2 模型元数据解析 | 占位符 `##01##`/`##02##` 语义必须保留为“解析降级标记”字段，而不是静默错血缘；血缘读取依赖旧 adapter 表名，迁移期由 ACL/兼容读取插件承接。 |
| `bld/service/*`（`BldTsServiceImpl`） | 调 Python `/job/get_ind_traces` 拉取血缘并全量替换 `PYTHON` 类型血缘；按目标表/目标列递归查父节点，支持 `_*` 前缀回退匹配 | **4.2 统一模型执行 SPI**（外部/远程模型元数据提供方）+ 元数据血缘能力 | 视为“外部 Python 元数据提供方”，协议适配在 Python ACL 插件内。 |
| `api/mamage/*`（`ApiManageController`、`ApiCtrlService`、`ApiManageServiceImpl`、`ApiAsycService`、`ApiCtrlLockService`、`dto/*`） | 接口/API 配置（`CJC_VIEW.APP_PARAMS` JSON）与模型执行：`/apiManage/getPyResult` 读 `TICM-ZT` 系统参数（`API_CACHE_FLAG`/`API_CACHE_NEXT_PAGES`/`API_CACHE_FORBID`）决定缓存/预取/黑名单；按 `pyDto.cacheKey()`（排除 `curUser`/`token`）加内存锁；`@Cacheable("midApiCache")` 缓存；`getPyResultFinal` 组装 `PyParams` 并调 `query_ind_libs`/`query_ind_class`/`run_api_report`；记录 `jxd_interfacelog`（`API_CLASSIFY=API`）；提供动态参数初始化 `trendParam`、指标库参数初始化 `loadIndLibParams`/`getAllParamsByLabels`、结果导出 `downPyResult`/`downPyResultByCol`、缓存刷新 `flushApiCache` | **4.2 统一模型执行 SPI** 的“在线 Python 模型/API 执行”能力；**4.4 缓存 SPI**（`midApiCache` 命名空间、预取、锁、失效、`TICM-ZT` 参数驱动的策略配置）；**4.4 任务队列 SPI**（异步预取页、导出任务的取消/并发控制） | 内存锁 `ApiCtrlLockService` 的 `HashSet` 只适用于单进程，必须抽象为双模锁/缓存能力（轻量本地锁 vs 重型分布式锁）；`TICM-ZT` 是系统参数而非业务耦合，契约中泛化为“缓存策略配置提供方”；`downPyResult*` 的导出走统一异步导出能力，前端导出格式/金额单位换算属于业务/展示层，剥离出内核。 |
| `api/cfg/*`（`CfgParamsController`、`CfgParamsServiceImpl`） | 参数控件（`paramName`/`paramType`/`paramDict`/`paramCtrl`）CRUD、字典翻译、白名单表字段值查询（`checkInBmd` + `getPreKey` + `SqlInjectionUtil`） | 内核**元数据插件**（参数控件/动态参数定义）+ **4.1 方言 SPI** 的白名单只读查询能力 | 控件类型字典与业务字典解耦：字典值由业务域提供；表字段查询属于受控只读能力，必须统一走 4.1 的“防爆只读查询 + 表白名单”。 |
| `api/Util/*`（`SqlInjectionUtil`、`PyDataFormatterUtil`、`XssStrUtils`、`ResultUtil`） | SQL 注入关键字/注释/堆叠检测（含对象/Map 递归校验）；Python 结果格式化（金额单位换算）；XSS 字符串过滤；统一返回包装 | SQL 安全校验下沉为**内核安全能力**（4.1 前置校验）；`PyDataFormatterUtil`/`XssStrUtils`/`ResultUtil` 属于 Web/展示/业务层，不进入 SPI 或内核 | SPI 禁止携带展示格式化逻辑；防止把 `PyDataFormatterUtil` 的金额单位换算（单位 1=万/2=亿）带入内核。 |
| `api/*`（`ApiController`、`ApiServiceImpl`、`ApiPrarms`、`ViewParamsDto`） | 通用 API 调用入口/参数模型（字段类型、排序、Java 过滤、分组字段、返回条数） | **4.2 统一模型执行 SPI** 的入参契约来源（过滤/排序/分组/分页字段并入 `ExecutionContext` 与 `ModelExecutionRequest`） | `ApiPrarms` 中 `groupField`/`javaMapList` 等旧能力纳入“后过滤/二次加工”扩展点，默认由 Python/插件执行，内核不做业务过滤。 |
| `dcm/*`（`DCMonitorServiceImpl`、`DCMonitorController`、`DcmBatchCallService`、`DcmDisClusterListener`、`DcmDisJobDetailListener`、`DcmDisJobGrpListener`、`DcmDisJobListenerService`、`JobListener`、`QuartzExeGrpDisJob`、`dcm/cron/*`、`dcm/dto/*`） | 批处理任务组/任务/接口的元数据与执行：任务组实例化 `JobsDisGrp`（`UNR`→`RUN`→`END`/`EXP`/`MTP`，`classGrp` 并发分组、`grpOrderNum` 优先级）、按起止日期拆任务明细 `JobsDisDetail`；集群托管选举（`jxd_batch_cluster_listener`，10s 心跳、65s 判宕）；任务状态查询/重试/人工停止；下游批处理 HTTP 调用（IP 正则直连 vs 服务名调用，`@Retryable` 3 次/500ms）；校验规则执行结果写 ClickHouse `jobs_valid_result`/`jobs_valid_result_detail`；Quartz 触发任务组/执行计划 | **4.4 任务队列分发 SPI**（任务组/明细状态机、优先级、并发组、租约与集群托管、重试、停止）+ **4.2 统一模型执行 SPI** 的“外部批处理模型”；ClickHouse 校验结果读写走 **4.1 方言 SPI**；定时计划走 **4.4 调度能力** | 旧内存/数据库混用状态（无队列语义、启动把 `UNR/RUN` 置 `EXP`）在新契约中必须抽象为显式状态机与租约超时恢复，不再在启动时无条件置异常；下游调用地址不得再写死在业务服务，统一为外部服务端点配置。 |
| `batchSplitJob/*`（`BatchSplitJobCtrl`、`BatchSplitOptimizeJobCtrl`、`BatchSplitJobService`、`BatchSplitOptimizeJobService`、`ExecutorBatchPoolConfig`、`dto/TableInfo`） | 按参数拆下游批处理并发执行（`batchSplit.taskCnt`/`portLimit`/`batchTimeout`，线程池 8/20/queue100 + 状态查询 10/20 + optimize 5/10）；ClickHouse 表折叠：匹配分区、`OPTIMIZE TABLE ... [ON CLUSTER] FINAL`、`SYSTEM SYNC REPLICA`、数据二次校验（重复/`_sign`）；无持久化任务表，服务重启丢失进行中状态 | **4.4 任务队列 SPI**（fan-out 子任务、子任务状态回执、重启恢复）+ **4.1 方言 SPI**（ClickHouse optimize/sync/校验方言能力插件） | 任务状态需落任务表可恢复；线程池命名冲突（`optimizeJobExecutor` 复用 `BatchSplitJob-checkStatus-Thread-` 命名）与无界/固定队列参数收口为队列 SPI 的并发配额配置。 |
| `dao/mysql/*`、`dao/pg/*`、`chdao/*`（含 `sqlmap/*.xml`） | 元数据/模型/任务/日志等 MyBatis 映射；MySQL 与 PG 双份 mapper；`chdao` 走 ClickHouse 数据源（`system.tables`/`system.columns`、`to_char`、`toDate`、`jobs_valid_result` 插入） | 旧 DAO 不迁移为 SPI；其中的通用能力拆分：方言差异走 **4.1 方言 SPI**，元数据访问走“元数据存储插件”，ClickHouse 运维语句走 ClickHouse 方言插件 | 契约明确：新内核不提供 MyBatis 兼容层；`dao/mysql` 与 `dao/pg` 的方言差异（`IFNULL`/`NOW()`/`limit`/`on cluster`）必须在方言插件内按方言隔离，禁止在内核拼方言 SQL。 |
| `datamodel/controller/DataModelController`、`bld/ctrl/BldTsCtrl`、`bld/dbsql/DbSqlController`、`api/mamage/ApiManageController` 等 Controller | 组合调用 Service 暴露 HTTP 接口 | 新架构下属于**适配层/Web 层**，不是 SPI；Phase 1 拆出为业务域/中台管理端 Controller | 老 Controller 中混入的缓存参数读取、指标库参数编排、导出格式化全部按上述归属剥离。 |
| `export/*`（`ExportController`、`ExportTaskServiceImpl`、`ExportDispatchJob`、`ExportCleanupJob`、`ExportProperties`、`dto/*`） | 异步导出任务：`export_task` 表状态 `PENDING/RUNNING/CANCELLING/SUCCESS/FAILED/CANCELLED`；调度间隔 5s、取 50 条、全局并发 5、单用户 2、回调超时 600s、重试 3 次、清理 cron `0 0 2 * * ?`、保留 30 天、每批 1000；按 `paramMd5` 去重；回调字段（文件路径/大小/行数/耗时/workerNode/错误码） | **4.2 统一模型执行 SPI** 的异步重算/导出模型 + **4.3 ETL 流水线 SPI** 的写入回执 + **4.4 任务队列 SPI**（任务表/并发/超时/重试/取消/清理） | 契约以 `export_task` 的字段全集为异步回执的下限，保留并发与超时参数为可配置项。 |
| `InvestVaneCommon`（140 文件） | 投资风控/合规/指标树业务 + 少量通用工具（详见 2.3 剥离清单） | 无整体映射；仅 `util/FieldConvert`（字段驼峰转换）、`util/LambdaMerge`（按 key 合并列表）可提取为通用工具；其余全部归业务域 | 新内核不得依赖 `InvestVaneCommon`；`InvestVaneCommonApp`（未部署的第二启动类）列入清理候选。 |

### 2.2 `adapter` 核心包映射表

| 老包/类（证据路径） | 现职责（源码证据） | 映射到的新 SPI/内核能力 | 迁移处置说明 |
|---|---|---|---|
| `reader/ReadDataFile`、`ReadFileBasic` 及 `ReadCSVFile`/`ReadTxtFile`/`ReadExcelFile`/`ReadXMLFile`/`ReadGZFile`/`ReadGZCSVFile`/`ReadDbfFile`/`ReadHengshengTA`（`hengshengTA=8`） | 文件源读取：路径/文件名日期公式解析（`yyyyMMdd` 等）、通配符匹配、多文件开关、起始行/结束符/分隔符、字符编码、按批读取、行数计数；`preFilterLine` 逐行加入 `fileContainer` | **4.3 ETL 插件流水线 SPI 的源端读取（分块流式）**：内置 Reader 插件（格式 `csv/txt/excel/xml/gz/gzcsv/dbf/ta`） | 所有 Reader 必须声明“分块游标 + 列元数据 + 重复读游标”能力；旧文件级状态字段（`tableStartLine`/`tableEndLine`/`tableSpilitChar`/`enCodeType`）进入 Reader 配置模型。 |
| `reader/ReadDBAbstract` 及 `ReadDBMySQL`/`ReadDBPgSql`/`ReadDBOracle`/`ReadDBDB2`/`ReadDBGbase`/`ReadDBGoldenDB`/`ReadDBClickHouse` | 数据库源读取：按方言生成分段 SQL（`createPeriodSQL`，如 MySQL 为 `select * from (select row__.* from(原SQL) row__) where limit ?,?`）；`fetchSize=10000`、每页 `onePageRecords=10000`；`PreparedStatement` 流式取数；取数前查总量和周期最大值、取数后再校验总量与最大值一致（不一致抛错重试至 `acceptFailedNum=3`）；特殊路径：`tb2tb`（SQL 含 insert 且配置目标表先写 `<target>_TMP`）、`upIsertSqls`（无目标表且 SQL 为 insert/update/alter/drop/optimize/delete/create/truncate 时按 `;` 拆分直接执行 DDL/DML）；SQL 参数解析见 4.3 | **4.1 方言 SPI**（分页、连接、元数据）+ **4.3 源端读取 SPI**（分块游标、前后一致性校验、特殊整任务路径）；`tb2tb`/`upIsertSqls` 归入**整任务逃生舱** | 契约必须修复旧实现缺陷：`ReadDBMySQL.createPeriodSQL` 生成 `where limit ?,?` 非法语法；`fetchSqlParams` 对 `{param}` 前的 `$` 判断使用 `substring(param_start-1,param_start)` 存在越界风险；`getSourceTableColumnNames` 对冒号参数直接替换为 `null` 仅为探测用途。契约要求方言插件提供经验证的分页 SQL 生成规则与占位符解析器。 |
| `reader/filetsf/*`（`FilesTransferBasic`、`JxHdfsService`、`JxHdfsUpload`、`JxHdfsDownload`） | HDFS 上传/下载/列举/读写；源码中 `@Component` 与类体全部被注释，依赖也注释 | **不进入 Phase 1 必需 SPI**；保留为“未实现/已注释插件”或按需重新作为源端 Reader 插件 | 标记为 `[待人工补充：是否仍有 HDFS 存量交换需求]`，未确认前不实现、不删除需求记录。 |
| `reader/mail/*`（`ReadMailService`、`ReciveIMAPmail`、`EmailInfo`、`MailMessage`、`MailReceiveInfo`、`DocInfo`） | 通过 IMAP/POP 接收邮件并解析附件/文档，`MAIL_DOWN=61` 为文件源类型 | **4.3 源端读取 SPI** 的“邮件源 Reader 插件”（内置插件，按需启用） | 属于通用外部源接入能力，不进内核；凭据通过安全配置引用注入（禁止明文落库/落配置）。 |
| `func/validate/*`（`ValidateDate`、`ValidateInteger`、`ValidateNumber`、`ValidateNegativeNum`、`ValidatePositiveNum`、`ValidateNonZero`） | `getFuncType()=baseType(1)`，实现 `validateFiled(Object)` 逐字段校验；失败时 `genMsg` 记录列号/列值/功能名并中止，不计入业务过滤数 | **4.3 变换链 SPI**：`VALIDATE` 类型插件，**行级流式** | 契约定义校验失败 = 整任务失败（与旧逻辑一致），不得静默丢弃；需要错误明细定位字段（列号、列名、原值、插件 ID）。 |
| `func/advance/*`（约 48 个：`CalFuncABS`/`CalFuncRound`/`CalFuncADivideB`/`CalFuncAPlusB`/`CalFuncNextBusinessDate`/`CalFuncNextNDate`/`CalFuncExeScript`/`CalFuncSystemTime`/`CalFuncSetValue`/`CalKeyValueMap`/`CalSubString`/`String2DateConvert` 等） | `getFuncType()=advanceType(2)`，`calFunc(inputValue, colcfgMap)` 用 `[列名]` 取本行前序列值，返回新列值；`CalFuncExeScript` 用 `javax.script` 执行 JavaScript/Python 风格脚本；`CalFuncNextBusinessDate` 依赖 `HolidayLSDao` 节假日表；`CalFuncGetUid`/`GenDataKeySeq` 调数据库序列函数；`CalFuncSystemTime` 取系统时间 | **4.3 变换链 SPI**：`TRANSFORM` 类型插件，**行级流式**；涉及节假日/序列/系统时间的调用声明为“行级外部依赖能力” | `advance` 只依赖本行已生成列，天然流式；但脚本执行属于高风险能力（安全沙箱/白名单/超时必需，Phase 1 可先不迁 `CalFuncExeScript` 并列出替代规则）。 |
| `func/filter/*`（`FilterEqual`/`FilterNotEquql`/`FilterGreaterThan`/`FilterLessThan`/`FilterGreaterSysDate`/`FilterMatchChar`/`FilterExistInTableCache` 等） | `getFuncType()=filterType(3)`，`filterField(field, compareField, initGlobalValHM)` 返回 true=保留；`FilterExistInTableCache` 以 `字段1,字段2|表名` 查库并缓存在 `cfgGlobalMap`（跨批次共享，任务结束/失败时由 `cleanFilterCache` 清理）；`FilterGreaterSysDate` 依赖平台日/系统时间 | **4.3 变换链 SPI**：`FILTER` 类型插件，行级流式；带 `cfgGlobalMap` 的为“任务级状态插件” | 契约要求声明状态作用域 `ROW`/`TASK`；旧 `cfgGlobalMap` 为静态的 `HashMap`（并发任务共享实例存在线程安全问题），契约强制按任务上下文隔离状态。 |
| `func/global/GlobalSetValue` | `getFuncType()=globalType(6)`：若 `A.compareTo(B)==0` 返回 `C` 写入任务全局变量，后续行均可读取；无匹配返回 `null` 不覆盖 | **4.3 变换链 SPI**：`GLOBAL_VAR` 类型插件，行级求值但写任务级可变状态 | 契约声明“有序单遍 + 任务级状态”，禁止把 `global` 用于跨分块并行无序聚合；需要单任务内可见性与重置边界。 |
| `func/group/*`（`GroupBasic` + `GroupSum`、`GroupAverage`、`GroupFirst`、`GroupLast`、`GroupMax`、`GroupMin`、`GroupSumBigDecimal`） | `GroupBasic.getFuncType()=groupType(4)` 实现 `genGroupNewSourceData(sourceHMList, funcParams, groupFuncClassList)`：`funcParams` 取 `|` 后半按 `,` 分组件分组 key，对**整个 `sourceHMList`** 分组；组内逐列调用 `groupAdvanceType(5)` 插件的 `groupCal(key, groupRows)`；分组后剩余列由 `InterfaceFieldsService.genAdvanceMsg` 递归继续处理 | **4.3 变换链 SPI 的“整任务逃生舱”**（全量聚合类插件），必须显式声明 `scope=BATCH` 兼容模式或 `scope=TASK` 整任务语义（见 4.3） | 旧语义中 `sourceHMList` 是**单次读取块**（默认 10000 行）；分块读取时旧实现事实上只在块内聚合；若不声明逃生舱而按分片并行执行，会改变结果。契约必须同时支持“兼容旧块内语义”和“正确整任务语义”，并在迁移时由任务配置显式选定。 |
| `func/params/*`（`ParamsSetValue`、`ParamsDateAfterNDays`/`NMonths`/`NYears`/`NBusinessDays`、`ParamsFetchLastMaxData`、`ParamsOutTransfer`、`MergeDeleteKey`、`MergeMatchKey`） | `paramsType(9)` SQL 参数赋值（一次取数调用内求值，可返回数组/List 以生成行转列子查询）、`paramsCycleType(12)` 取上次成功执行的最大值（`InterfaceParamsLastMax`，首次按类型返回 `19900101`/`-9999999`/空串）、`paramsOut(13)` 取任务外部入参并支持 `funcParam:default` 默认值；`mergeKey(10)`/`mergeDelKey(11)`/`mergeKeyNullEnable(14)` 不是函数而是目标写入键标记 | **4.3 变换链 SPI** 的“任务参数解析器”与“幂等写入键声明”；`paramsCycleType` 关联**任务检查点 SPI**；`mergeKey/mergeDelKey/mergeKeyNullEnable` 归入 **Sink 幂等键配置**，不属于变换函数 | 参数求值时机必须冻结：SQL 参数在读取/执行语句前求值（一次或按参数表增量），不允许在行循环里重复求；`ParamsFetchLastMaxData` 的读写属于任务级检查点，须由内核在任务成功结束后原子提交。 |
| `writer/*`（`WriteFileBasic`、`WriteCSVFile`、`WriteExcelFile`、`WriteXmlFile`、`WriteXmlFileYouChuFLWJ`/`Temp`、`WriteHengshengTA`、`WriteOtherFile`、`WriteSftpFile`） | 导出文件写入：按路径公式解析、文件名序列（`ExpFileSeqService`）、编码、分隔符/标题/结束符、无数据是否生成文件、多格式（CSV/Excel/XML/TA/TXT/XML 模板/SFTP 上传）、失败清理 | **4.3 变换链 SPI 的写入端（Sink）**：文件类 Sink 插件 | 契约定义幂等写入语义：文件重试须先写临时文件再原子重命名替换，避免旧实现 `createNewFile()` 已存在即失败导致重试不可重入。 |
| `dbexe/*`（`ExecuteDBScripts`、`ExecuteDBAbstract`、`ExeMySQLScripts`、`ExeOracleScripts`、`ExePgSqlScripts`、`ExeDB2Scripts`、`ExeGbaseScripts`、`ExeGoldenDBScripts`、`ExeClickHouseScripts`） | 目标库写入：初始化批量连接/语句（`ConContainer`）、`loadSqlData`（本地文件走库自带 load）、`execute`/`executeBatch`（按 `@##@字段@&@` 模板拼 SQLBody、参数化/批量 10000 条/批）、目标表列解析（从 `insert (cols)` 提取或查目标列）、`mergeTmp2Target`（校验 `_TMP` 行数与 `totalRecords-filtered` 一致，不一致任务失败；`getMergeDeleteNums` + `exeMergerDeleteData` 先按 `mergeDelKey` 删；`exeMergerData` 按 `mergeKey`/`mergeKeyNullEnable` 更新（`IFNULL(SOURCE,TARGET)` 保留非空旧值）再 `insert ... where not exists` 插入；`IS_MODIFY` 人工修改行跳过更新；`zipFields` 走 `zipData2Target` 拉链表；`delTargetOnly` 只删不插；`tmpCheckFlag=false` 跳过数量校验；ClickHouse 额外 `CollapsingMergeTree` 折叠、`ckUpCols` 自定义更新列、临时表 `optimize final`；行数对不上回滚并报错）；`saveMaxCycleRmRunFlag` 成功后保存周期最大值并删除 `AdapterUniqueRun` | **4.1 方言 SPI**（方言写入与临时表合并策略）+ **4.3 写入端 SPI**（幂等合并、数量校验、事务回滚、检查点提交） | 必须原样保留的业务语义：`mergeKeyNullEnable`（键为 null 也可匹配）、`mergeDelKey` 先删后并、`IS_MODIFY='N'` 跳过更新、`tmpCheckFlag`、拉链表、ClickHouse `_sign` 折叠。契约要求方言插件只负责生成方言 DDL/DML，合并决策由内核 Sink 流程统一调度。 |
| `control/*`（`AdapterController`、`AdapterInterfaceController`、`ExportController`、`DataSourceCtrl`、`ExecuteJixuAdapterController`、`ConfigAdptServiceImpl`、`AdapterControlServiceImpl`、`ExecuteJixuAdapterImpl`、`AutoJobAction`、`DataSourceServiceImpl`、`ExpFileSeqServiceImpl`） | 配置管理 HTTP/旧 Thymeleaf 后台；手动/异步执行适配器（`ExecuteJixuAdapter`：`executeAdapter`、`executeAdapterJob` 生成 `instanceId` 异步提交 `taskExecutor`、`getInstanceResult` 轮询 `interface_log`、`stopJob` 写 `MTP` 停止标记）；`AutoJobAction` 由 RAM Quartz 触发自动任务；`DataSourceCtrl` 连接测试与 dbsource 配置 | 管理端 Controller 属于新体系 Web 层；执行入口归入 **4.3 流水线触发端口** 与 **4.4 队列/调度 SPI**；数据源配置归入 **4.2 元数据管理** + **4.1 连接管理** | `ExecuteJixuAdapterController` 因不走 `.do` 拦截器存在鉴权绕过（审计第 5.1 节），新体系中统一鉴权后仅暴露受保护 API；旧 Quartz RAMJobStore 自恢复逻辑由队列 SPI 配置化调度替代。 |
| `model/*`（`InterfaceSource` 在 `JixuUtil/com.jixu.common.pojo`、`ExpInterfaceSourceDto`、`MergeKeys`、`MergeParams`、`ParamsSet`、`JobStatusDto`、`SQLPageOrder`、`VouchersBean`、`ColCfgModel`、`SecPriceMiss`） | 任务定义与参数容器：`InterfaceSource` 包含源/目标/通道/文件/目的地/调度/校验等 40+ 字段；`ExpInterfaceSourceDto` 为导出定义；`MergeParams` 聚合写入上下文；`ParamsSet` 常量 key；`JobStatusDto` 任务状态展示；`SQLPageOrder` 分页 SQL 与参数 | **第 3 章统一核心模型**（`TaskDefinition` + `ExecutionContext` + 异步回执）+ 4.3 插件配置模型 | 契约要求把 `InterfaceSource`/`ExpInterfaceSourceDto` 全部字段纳入 `TaskDefinition` 规格表（分源、变换、目标、调度、通知、校验、生命周期七组），不得丢字段。 |
| `msg/*`（`AdapterMsg`、`BasicDataSetMsg`、`DatasourcecfgMsg`、`DataSourceMsg`、`ExecuteSQLMsg`、`ExpInterfaceSourceCfgMsg`、`HolidaysOperate`、`InterfaceSourceCfgMsg`、`UnionDataSetMsg`、`MsgExecuteService`） | 消息驱动的配置/数据执行器：解析文本消息（逗号分隔/JSON 头）、按 `data/*.json` 表单模板校验字段数、在同一个事务里执行配置写库或数据 SQL（`ExecuteSQLMsg`）、记录 `MsgLog`；`HolidaysOperate` 维护节假日；但 `msgFields()` 用资源路径拼 `data/{form}.json`，属于旧部署形态 | 配置类消息转化为**元数据管理插件/新管理端服务**；`ExecuteSQLMsg` 属于 4.1 方言写入的“DML 脚本执行能力”；数据类消息属于“旧式流水线消息适配器” | 不进入 SPI；表单模板 `adp_forms` JSON 随旧管理端下线（审计第 1 节）；契约只要求保留其配置语义字段（如 `EXECUTESQLMSG` 的 `SQLBody`、`@##@field@&@` 占位符），由新配置模型替代。 |
| `service/**`（`DataServiceCenter`、`InterfaceAssembleMsg`、`InterfaceFieldsService`、`DataInterfaceService`、`ExecuteJobTask`/`ExecuteReturnJobTask`、`ExecuateChildTask`、`AfterCallClasses*`、`export/ExpAssembleOutput`、`export/ExportDataSource`、`export/ExportDataServiceImpl`、`AdapterComFunction`） | 流水线编排核心：`DataServiceCenter.importData` 循环读取批次→`interfaceAssembleMsg.genMsg`→`executeSQL` 写入 tmp 表→`mergeTmp2Target`→提交/回滚→校验最大周期标记→子适配器链（`dependency`/`depNoDataGoFlag`）→文件备份/移动→前后置自定义类（`customBeforeExecute`/`customAfterExecute`）→`afterCallClass` 异步下游回调；`DataInterfaceService` 以 Spring Bean 扫描注册所有 `AdditionFunc`（以简单类名为 key）；`ExpAssembleOutput` 复用同一套字段加工链做导出查询并写文件/DB；`AdapterComFunction` 提供全局变量、自定义类执行、方言 Bean 分发、SQL 查询辅助 | **4.3 流水线编排内核能力**（读取-变换-写入三段编排、任务级上下文、错误码、子任务依赖链、回调）+ **插件注册中心**（替代 `DataInterfaceService` 简单类名注册） | 这是 adapter 最有价值的通用编排能力，必须成为内核标准流水线；但 Spring bean 自动扫描和“简单类名作为功能键”必须替换为显式 `PluginDescriptor` 命名空间；`AfterCallClassesAutoBondService`/`JsonToDownstreamService` 等属于业务下游回调，剥离到业务域插件。 |

### 2.3 `InvestVaneCommon` 中必须剥离回业务域的业务类清单

> 结论：`InvestVaneCommon` 整体**不得**成为新内核或 `jxdatamid-spi` 的依赖；以下类均为投资风控/组合分析/合规业务逻辑，必须剥离回对应业务域（或按需下沉为业务域私有库），仅 `util/FieldConvert`、`util/LambdaMerge` 可评估提取为通用工具。

| 分类 | 类清单（证据：`jxdatamid/InvestVaneCommon/src/main/java/com/jixu/investvane/**`） | 业务逻辑证据 | 剥离目标 |
|---|---|---|---|
| 合规监督域（`cpl/**`） | `cpl.center.CplServiceCenter`（日志“合规监督开始”）、`CplCenterIndexService`、`CplCenterSqlService`、`CplCenterClassService`、`CplCallFuncDispatch`；`cpl.result.service.CplResultService/Impl`、`cpl.resultindex.service.CplResulIndexService/Impl`；`cpl.ruleimpl.CplRuleAbstract` 及 `CplRIncludeThan`/`CplRLessThan`/`CplRMoreThan`/`CplRNotIncludeThan`/`CplRNotLessThan`/`CplRNotMoreThan`/`CplRNumEquals`/`CplRNumNotEquals`、`CplRuleService`；`cpl.type.CplIndexRule`/`TreePeriodType`；`cpl.vo.CplCfgVO`/`CplCfgIndexVO`/`CplResultVO`/`CplResultDetailsVO`/`CplResulIndexVO`；`dao.CplCfgDao`/`CplCfgIndexDao`/`CplCfgLogicDao`/`CplCfgPortDao`/`CplResultDao`/`CplResulIndexDao` | 合规规则配置、按组合聚合/非聚合执行合规判定、合规结果与明细落库（`prodAggFlag`、`CPL_TYPE_INDEX/SQL/CLAZZ`） | 合规监督业务域 |
| 投资组合/资产/业绩/风险标签 DTO（`dto/Tag*`） | `TagAccountingInfoDto`(会计核算)、`TagHoldingDailyDto`(持仓日)、`TagPtlCampisiBondDto`/`TagPtlCampisiTradeDto`/`TagTradeBondCampisiDto`(Campisi 归因)、`TagPtlFinDailyDto`/`TagPtlInfoDto`/`TagPtlReturnDailyDto`/`TagPtlRiskDailyDto`、`TagPtlPerformanceDto`/`TagPtlPerformanceBrinsonDto`/`TagPtlPerformanceRankDto`/`TagPtlSectorBrinsonDto`(业绩归因与排名) | 字段如“资产总收益/净资产收益/基准利率效应贡献/品种选择策略贡献/个券利差浮盈/内部交易价格偏离”等，强业务语义 | 投研/组合业绩与风险业务域 |
| 业务实体与持久化（`entity/**`、`dao/**`、`service/**`） | `entity`：`AssetInfo`、`MarketInfo`、`ProdIndex`、`ProdInfo`、`ReturnRate`、`SecPosition`、`Tran`、`VaneBasicEntity`；`dao`：`AssetInfoRepository`、`MarketInfoRepository`、`ProdIndexRepository`、`ProdInfoRepository`、`ReturnRateRepository`、`SecPositionRepository`、`TranRepository`、`ExchangeRateDao`、`LabelCfgDao`、`LabelSatFieldDao`；`service`：`FxRateService`/`FxRateServiceImpl`（`@Cacheable("exchangeRateData", key=currency+'_'+priceDate)` 汇率缓存）、`LabelCfgService/Impl`、`LabelSatFieldService/Impl` | 证券/产品/资产行情/持仓/交易/汇率/标签配置均属业务主数据；汇率缓存属基础配置域而非通用缓存实现 | 基础配置域/业务域；缓存仅复用 4.4 抽象 |
| 业务常量与类型（`constant/**`、`data/type/**`） | `constant.Constants`（债券买入 `BS_B="F01"`、份额结转等）、`constant.FinprodType`（债券 `A01`/基金 `A04`/正回购 `A02`/逆回购 `A03`、小数精度常量）；`data.type.*`（`AggFieldType`、`AlgoField`、`AlgoFieldParams`、`ConditionType`、`FieldAlgoParams`、`FieldFormatBean`、`FieldT2bAlgoParams`、`LabelType`、`Row2ColParams`、`StreamAggMidSto`、`StreamAggParams`、`StreamMaxReturnBean`、`TreeAlgoBean`、`TreeNode`） | 金融产品分类、交易方向、指标聚合与行转列业务流程模型 | 业务域私有模型（其中 `TreeNode` 等纯数据结构可在通用聚合能力重设计时再讨论） |
| 指标聚合/标签算法（`data/algo/**`、`data/labelhandle/**`、`data/center/**`） | `data.algo.group.*`（`CalNodeFieldAvg`/`FirstLine`/`Sum`/`WeightAvg`/`SumDivide`/`CustomExp`）；`data.algo.stream.*`（流式聚合 `StreamAggAvgField`/`StreamAggSumField`/`StreamAggVarianceField`/`StreamAggMaxReturn`/`StreamAggCtmExpField`）；`data.algo.t2b.*`（`CalNodeFieldChildPercent`）；`data.algo.row.CalNodeCustomExp`；`data.labelhandle.*`（`GroupByDataRangeLeft/Right`、`LabelHandleService`）；`data.center.*`（`DataServiceCenter`、`TreeTableConvert`、`LabelData`、`TreeMapData`） | 组合持仓分析/指标树节点汇总/指标标签增强分组，强依赖 `Tag*`/`Label*`/业务类；虽然算法本身具有通用性，但当前实现与实体强绑定，不属于中台内核 | 指标计算/组合分析业务域；未来如要抽通用聚合算子，应以业务无关类型重建为独立通用插件，不得直接搬旧代码 |
| 指标树异步查询框架（`frame/**`、`util/TreeParams`/`ViewType`/`LabelColumn*`、`vo/**`） | `frame.InvestAsyncTimeEngine`（`@Cacheable("treeNodeListCache")`/`"treeNodeTimeSeqCache"`、分类前缀 `CALSS`、`VaneProdLabelVO`）、`InvestAsyncPeriodEngine`、`InvestAsyncStreamEngine`（组合分类/产品分类映射、持仓按券聚合流式归约）、`InvestAsyncTimeNodesLazy`、`InvestAsyncTimeSeqDataLazy`、`TreePeriodDataService`、`TreeTimeSeqService` 及 `Iae*Params`；`util.TreeParams`/`ViewType`/`LabelColumn`/`LabelColumnData`；`vo.ExchangeRateVo`/`VaneAssetLabelVO`/`VaneProdLabelVO`/`ClassInfoVO`/`CustomFieldVO`/`LabelCfgVO`/`LabelSatFieldVO`/`BaseVO`/`BaseMsgVO` | 指标树节点懒加载/时序查询/分类组合映射属于投资分析业务查询模式；可复用的只是“分页查询+异步预取”的思想，不是代码本身 | 对应业务域；若未来需要通用异步查询框架，由内核重新抽象，不保留此包 |
| 旧入口（`com.jixustart.InvestVaneCommonApp`） | 未部署的第二 Spring Boot 启动类，`@EnableFeignClients(basePackages = "com.jixu.batch.could.client")` 指向空/不存在包，应用配置为 Oracle 默认配置 | 无有效运行链路 | 清理候选（经人工确认流水线后删除） |
| 可提取的通用工具（不进业务域） | `util.FieldConvert`（数据库字段名转驼峰）、`util.LambdaMerge`（按多 key 合并两个 `Map` 列表） | 无业务语义、无业务实体依赖 | 可抽取至通用工具库（非 SPI）供新体系使用；其余 `util/PythonParams` 属于旧 API 协议 DTO，随 Python ACL 插件重做 |

---

## 3. 统一核心数据模型规范

> 以下均为规格定义（字段表），不包含实现代码；所有模型位于 `jxdatamid-spi`，严禁出现第 1 章禁用业务词。

### 3.1 插件元信息 `PluginDescriptor`

| 字段 | 类型 | 必填 | 约束与说明 |
|---|---|---|---|
| `pluginId` | String | 是 | 全局唯一标识，格式 `namespace:name`（如 `jxdatamid.dialect:mysql`、`jxdatamid.etl:reader-db`）；命名空间禁止与内置保留命名空间冲突 |
| `pluginName` | String | 是 | 展示名称（通用词） |
| `pluginVersion` | String(SemVer) | 是 | 语义化版本，冲突治理与升级判断依据 |
| `spiVersion` | String | 是 | 所实现的 SPI 契约版本（如 `1.0`），不兼容版本拒绝加载 |
| `pluginKind` | Enum | 是 | `DIALECT`/`MODEL_EXECUTOR`/`SOURCE_READER`/`TRANSFORM`/`SINK_WRITER`/`CACHE`/`QUEUE`/`METADATA_STORE`/`LINEAGE`/`INFRA_LOCK`/`OTHER` |
| `provider` | String | 是 | 提供方（内置 `builtin` 或组织名） |
| `entryPoint` | String | 是 | 插件入口类全限定名（必须是 SPI 接口实现类，无框架注解要求） |
| `sourceType` | Enum | 是 | `BUILTIN`（内核 classpath）/`EXTERNAL_JAR`（外部插件目录），由发现机制填充 |
| `artifactLocation` | String | 否 | 外部 JAR 路径/校验定位信息 |
| `checksum` | String | 外部必填 | SHA-256 等完整性校验值 |
| `priority` | Integer | 否 | 同能力多实现时的选择优先级（默认 0，大者优先；内部路由可由任务显式指定 id，优先级仅作缺省） |
| `requires` | List<Require> | 否 | 依赖的插件 id 及版本范围；依赖缺失则 `VALIDATED` 失败 |
| `capabilities` | Map<String,Object> | 否 | 能力声明键值（如 `{streaming:true, scrollable:true}`、方言名、支持的分页/合并特性、缓存强一致性标志） |
| `configSchema` | String/Ref | 否 | 配置 JSON Schema 引用或结构化字段表（类型/是否必填/默认值/敏感标记） |
| `isolationPolicy` | Enum | 否 | 类加载隔离模式：`SHARED_SPI`（默认，子优先加载插件私有包）/`ISOLATED`（完整隔离）/`TRUSTED_BUILTIN` |
| `enabled` | Boolean | 是（默认 true） | 是否参与加载；disabled 插件仍在发现清单但不可用 |
| `description` | String | 否 | 通用描述（不含业务术语） |
| `conflictKey` | String | 派生 | 冲突判定键：同 `pluginKind` 下声明的“能力唯一键”（如方言 code、transform 类型+功能名、reader 格式 code）不得重复 |

### 3.2 统一执行上下文 `ExecutionContext`

| 分组 | 字段 | 类型 | 必填 | 来源/旧字段映射与说明 |
|---|---|---|---|---|
| 链路与标识 | `traceId` | String | 是 | 新体系 trace 链路标识 |
| | `taskId` | String | 是 | 任务主键（异步导出 `export_task.TASK_ID` / 任务组/适配器执行任务 id） |
| | `instanceId` | String | 是 | 本次执行实例 id（旧 `instanceId`/`grpInstanceId`/`validInstanceId`/`batchSplit` 生成 id） |
| | `parentInstanceId` | String | 否 | 父任务/拆分任务父实例（batchSplit、子适配器链） |
| | `taskType` | Enum | 是 | `SQL_MODEL`/`PYTHON_API`/`EXPORT`/`ETL_IMPORT`/`ETL_EXPORT`/`BATCH_JOB`/`BATCH_SPLIT`/`VALIDATION` 等 |
| 日期与批次 | `exeDate` | Date | 是 | 业务执行日（旧 `asOfDate`/`ledgerDate`/`DataCounter.outParamsMap.exeDate`/`JobDto.executeDate`） |
| | `platformDate` | Date | 否 | 平台日（旧 `Global_SysPtlDate`、`DMCK` 平台日 `IPlatformDate.getSysDate()`、`dmClassInfoDao.getSysDate()`） |
| | `dateRange.start` / `dateRange.end` | Date | 否 | 日期范围（旧 `startDate`/`endDate`、`dateRange`、`lastStartNDays` 提前 N 日） |
| | `batchNo` / `batchSeq` | String/Integer | 否 | 批次号/批次序号（旧 `jobs_dis_detail` 拆分序列、分批调度序号、多文件批次序号） |
| | `lastNDays` | Integer | 否 | 旧 `JobPlanParams.lastStartNDays` 起始日提前天数 |
| | `timezone` | String | 否 | 默认 `GMT+8`（旧 Jackson `timezone="GMT+8"`、`DateUtil` 约定） |
| | `holidayCalendarId` | String | 否 | 节假日日历标识（旧 `holidaySD`/`HolidayLSDao`、`InterfaceSource.holiday`） |
| 租户/组织/用户 | `tenantId` | String | 否 | 预留统一租户键：旧系统无独立租户列，缺省由 `sysId`（如 `TICM-ZT`/`GD-ZHFX`）+ 机构 `orgCode` 组合派生；明确记录该映射规则 |
| | `sysId` | String | 否 | 系统编号（旧 `SysParams.sysId`、权限菜单 `sysid`、`JXD_BLD_TS.SYS_CODE`） |
| | `orgCode` | String | 否 | 组织/机构代码（旧 `CurUserDto.orgCode`、`CREATE_DEPT`） |
| | `operator.userId` / `userName` / `realName` / `orgCode` | String | 否 | 执行人（旧 `CurUserDto`、`userID`、`exeUser`；契约明确禁止信任前端自报身份，必须由认证上下文注入） |
| | `authorKey` | String | 否 | 旧 `PyParamsDto.authorKey` 数据权限/作者标识 |
| 动态参数与查询 | `params` | Map<String,Object> | 否 | 模型/任务输入参数（旧 `GetPyParamsDto.param`、`PyParamsDto.param`/`paramMaps`、`outParams`、`Models` 参数） |
| | `sqlParams` | Map<String,Object> | 否 | 以 `sql_` 前缀命名的 SQL 绑定参数；约定：调用方可用前缀键传入，内核去除前缀后合并到 `params`（旧 `CommConstant.SQL_PRIX="sql_"` 语义），空字符串值按旧逻辑忽略 |
| | `outParams` | Map<String,Object> | 否 | 外部调度入参（旧 `DataCounter.outParamsMap`、`jobs_dis_grp.JOB_GRP_PARAMS`、`paramsOut(13)`） |
| | `expressionCols` | List<ExpressionColumn> | 否 | 自定义表达式列（旧 `PyParamsDto.expressionCols`、`cstLabelsDto`） |
| | `monitorList` | List<MonitorConfig> | 否 | 监控/阈值配置（旧 `PyParamsDto.monitorList`、`MonitorCfgDto`） |
| | `selectedFields` | List<String> | 否 | 动态投影字段（旧 `PyParamsDto.selectedFields`、`sqlFields[...]`） |
| | `orderBy` | String/List | 否 | 排序（旧 `PyParamsDto.orderBy`、`sortByList`、`sortField/sortOrder`） |
| | `filters` / `groupFields` | Map/List | 否 | 旧 `ApiPrarms.javaMapList`/`filterList`、`groupField`、`filters` |
| | `startRow` / `rowNum` / `page` / `pageLength` | Integer | 否 | 分页（旧 `PyParamsDto.startrow/rownum`，转给 Python 时映射 `page=startrow`、`length=rownum`；PageHelper 场景 `pageIndex/pageSize`） |
| | `columns` | List<ColumnSpec> | 否 | 前端输出列映射（旧 `PyParamsDto.columns`，用于导出/展示列映射） |
| | `apiCallType` | Enum | 否 | `API`/`CST_RPT`（旧 `ApiCallTypeEnum.CST_RPT` 触发 `/ext_tool/run_api_report`） |
| | `apiName` / `resource` | String | 否 | API 资源名/模型编码（旧 `PyParamsDto.resource`、`PyParamsDto.apiName`、`modelCode`） |
| | `appType` | Enum | 否 | 模型执行分支：`DATAMODEL` 指标库/`PYTHON` 算法库/`CST_RPT` 自定义报告（旧字符串 `"DATAMODEL"/"PYTHON"`） |
| | `dataSourceIds` | List<String> | 否 | 涉及的数据源 id（读写分离：`readDataSourceId`/`writeDataSourceId`） |
| | `serverEndpointOverride` | String | 否 | 指定远程算法节点（旧 `ApiManageDto2.cstFinServers`、`jixu.res.distEnabled` 选节点） |
| | `dataHierarchy` | Boolean | 否 | 旧 `config.dataHierarchy` 参数（portal 树层级开关；datamid 直连调用移除部分控制参数） |
| | `cacheFlag` / `cacheForbid` / `nextPages` | Boolean/List/Integer | 否 | 旧 `TICM-ZT` 参数 `API_CACHE_FLAG`/`API_CACHE_FORBID`/`API_CACHE_NEXT_PAGES` 解析后的策略结果 |
| 资源与限流 | `maxRows` | Long | 否 | 单次查询最大行数（防爆上限，未配置使用全局默认上限） |
| | `queryTimeoutMs` | Long | 否 | SQL/远程调用超时（旧 `batchReadTimeOut`/`batchConnTimeOut`、`socket_timeout=300000` 等统一收口） |
| | `fetchSize` | Integer | 否 | 流式抓取大小（旧 `10000`） |
| | `chunkSize` | Integer | 否 | 流水线读取块大小（旧 `onePageRecords=10000`） |
| | `maxMemoryMb` / `spillDir` | Integer/String | 否 | 整任务物化内存预算与溢写目录（见 4.3 逃生舱） |
| | `retryPolicy` | Object | 否 | 最大重试次数/间隔/退避（旧 `@Retryable` 3 次 500ms、日志重试 `failedRetryTimes`、导出重试 3） |
| | `concurrencyKey` | String | 否 | 并发归属键（全局/单用户/任务组/任务分类并发限流） |
| | `async` / `callbackUrl` | Boolean/String | 否 | 是否异步提交与回调地址（旧导出回调/Python 异步导出） |
| | `cancelRequested` | Boolean | 否 | 协作式取消标记（旧 `Thread.interrupted()` 检测、`MTP` 停止标记、`CANCELLING`） |
| | `prefix` / `attributes` | Map<String,Object> | 否 | 扩展属性（插件私有配置以命名空间隔离，契约不允许直接塞业务对象） |

### 3.3 统一带列元数据的二维结果集 `TabularResult`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `columns` | List<ColumnMeta> | 是 | 列元数据有序列表，见下表 |
| `rows` | List<List<Object>>（或列名键值行） | 是 | 统一行模型：按 `columns` 顺序或按列名取值，二者择一固定并在 SPI 契约中明确；值类型遵循 `ColumnMeta.canonicalType`，可空 |
| `totalRecords` | Long | 是（若未知则 -1） | 总行数（旧 `DataCounter.totalRecords`、`PyResultData.total/records`、PageHelper `total`） |
| `fetchedRecords` | Long | 是 | 本批/已取行数（旧 `DataCounter.fetchRecords`） |
| `page` | PageInfo | 否 | `{startRow, rowNum, pageIndex, pageSize, totalPages, hasMore}` |
| `cursor` / `continuationToken` | String | 否 | 分块流式游标（Reader / 分页查询后续块），无状态任务由调用方回传 |
| `warnings` | List<Warning> | 否 | 非阻塞告警（类型转换、解析降级 `##01##`/`##02##`、截断等） |
| `partial` / `complete` | Boolean | 是 | 是否为部分结果（流式块必须为 partial） |
| `executionLogs` / `metrics` | Map | 否 | 执行日志摘要/耗时/扫描行数（旧 `jxd_interfacelog`、`dataCount` 可映射） |

`ColumnMeta` 规格：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `index` | Integer | 是 | 列序号（1 起） |
| `name` | String | 是 | 列标识/数据库列 label（旧 `DataReadResult.dataHeader`、`ResultSetMetaData.getColumnLabel`、`FieldListDto.key`） |
| `label` | String | 否 | 展示名（旧 `FieldListDto.label`、`ind_name_list.ind_name`） |
| `alias` | String | 否 | 别名（旧 `FieldListDto.alias`、SQL `AS` 别名） |
| `sourceTable` / `sourceColumn` | String | 否 | 来源表/来源列（旧 `TableFieldDto.srcTb/srcField`、血缘需要） |
| `canonicalType` | Enum | 是 | 统一归一类型：`STRING`/`NUMBER`/`DECIMAL`/`DATE`/`DATETIME`/`BOOLEAN`/`BINARY`/`UNKNOWN`（旧 `DateSourceAbstract` 归一 `"String"/"Date"/"Number"`） |
| `dbTypeRaw` | String | 否 | 方言原始类型名（旧 `TableDescDto.dataType`，如 `varchar(64)`/`Nullable(String)`） |
| `precision` / `scale` | Integer | 否 | 数值精度/小数位（旧 `dataLength`/`BIGDECIMAL_DIGIT` 等由业务域处理金额精度，元数据保留） |
| `length` | Integer | 否 | 字符/字节长度（旧 `character_maximum_length`） |
| `nullable` | Boolean | 否 | 是否可空 |
| `comments` | String | 否 | 注释（旧 `TableDescDto.comments`） |
| `format` | String | 否 | 展示格式提示（旧 `labelDateFormat`/`labelNumberFormat1/2`），仅元数据透传 |
| `hidden` | Boolean | 否 | 是否隐藏（旧 `FieldListDto.hide`） |
| `extensions` | Map | 否 | 插件扩展属性（不得出现业务术语） |

### 3.4 统一任务状态机枚举与异步回执结构

**统一任务状态 `TaskState`**（映射旧枚举，禁止改造旧枚举前先冻结映射）：

| 统一状态 | 语义 | 旧状态映射（证据） | 是否终态 |
|---|---|---|---|
| `PENDING` | 待调度/等待执行 | `JobStatusEnum.UNR("UNR","等待执行")`、`ExportTaskStatusEnum.PENDING("PENDING","待调度")`、`JobsType.UNR` | 否 |
| `RUNNING` | 执行中 | `JobStatusEnum.RUN("RUN","执行中")`、`ExportTaskStatusEnum.RUNNING`、`JobsType.RUN`、`AdapterRunStatus.running=2` | 否 |
| `CANCELLING` | 取消中（已发取消、等待收敛） | `ExportTaskStatusEnum.CANCELLING("CANCELLING","取消中")` | 否 |
| `SUCCEEDED` | 正常结束/成功 | `JobStatusEnum.END`、`ExportTaskStatusEnum.SUCCESS`、`JobsType.END`、`AdapterRunStatus.stop=1` + `resultFlag=true` | 是 |
| `FAILED` | 异常结束/失败 | `JobStatusEnum.EXP("EXP","异常结束")`、`ExportTaskStatusEnum.FAILED`、`JobsType.EXP`、`AdapterRunStatus.stop` + `resultFlag=false` | 是 |
| `CANCELLED` | 人工停止/已取消 | `JobStatusEnum.MTP("MTP","人工停止")`、`ExportTaskStatusEnum.CANCELLED("CANCELLED","已取消")`、`JobsType.MTP` | 是 |
| `TIMEOUT` | 超时（导出回调 600s 超时、批处理超时 `batchTimeout`） | 旧实现将超时计入失败/重试，统一状态新增显式超时，重试后仍失败则落 `FAILED`（`errorCode=TIMEOUT`） | 是 |
| `FORCED` | 强制执行（旧 `FCR("FCR","强制执行")` 调度优先级标志） | 不作为终态，映射为调度属性 `forced=true` 叠加在 `PENDING/RUNNING` 上；保留旧值兼容读取 | 不适用 |

状态迁移规则：

| 当前状态 | 允许迁移到 | 触发条件/约束 |
|---|---|---|
| `PENDING` | `RUNNING` / `CANCELLED` / `FAILED` | 认领成功→`RUNNING`；取消/校验失败→终态；`forced` 仅提高调度优先级 |
| `RUNNING` | `SUCCEEDED` / `FAILED` / `CANCELLING` / `TIMEOUT` | 回调/完成报告成功；失败达到重试上限；收到取消请求→先 `CANCELLING` 等待协作停止；心跳超时或回调超时→`TIMEOUT`（可重试则回到 `PENDING/RUNNING` 并累加 `retryCount`，超过上限转 `FAILED`） |
| `CANCELLING` | `CANCELLED` / `FAILED` | 任务停止确认→`CANCELLED`；停止过程异常→`FAILED`（记录 `errorCode`） |
| 终态（`SUCCEEDED`/`FAILED`/`CANCELLED`/`TIMEOUT` 终审后） | 不允许回退 | 终态写入后不可变；重跑必须创建新 `taskId`/`instanceId`（旧 `export_task` 通过新任务 id + `paramMd5` 去重） |

**异步回执 `AsyncReceipt`**（覆盖旧 `export_task`、`JobContainer`、`JobDisEtlConfigDto`、`InterfaceLog`、`InterfaceLog` 返回/`JobStatusDto` 的全部对外字段）：

| 字段 | 类型 | 必填 | 旧字段映射/说明 |
|---|---|---|---|
| `taskId` | String | 是 | `export_task.TASK_ID`、任务表主键 |
| `instanceId` | String | 是 | `instanceid`（ExecuteJixuAdapter、JobResult、batchSplit、alias `grpInstanceId`、`validInstanceId`） |
| `parentInstanceId` | String | 否 | 父子任务/子适配器/子拆分关系 |
| `taskType` | Enum | 是 | 与 `ExecutionContext.taskType` 一致 |
| `state` | Enum(`TaskState`) | 是 | 统一状态；`stateLabel` 可选中文标签（由展示层映射，不写死在 SPI） |
| `progress` | Object | 否 | `{current, total, percent}`；旧 `rowsRead`/`successNum`/`totalNum` 可折算 |
| `retryCount` | Integer | 否 | 旧 `export_task.retryCount`、日志 `executedTimes` |
| `maxRetry` | Integer | 否 | `export_max_retry_count=3`、`failedRetryTimes` |
| `workerNode` | String | 否 | 执行节点/主机（旧 `export_task.workerNode`、`exeSrvUrl`） |
| `submittedAt` / `startedAt` / `finishedAt` | Instant/Date | 是/否/否 | 旧 `createTime`/`startTime`/`endTime`、`InterfaceLog` 起止时间 |
| `callbackUrl` | String | 否 | 异步回调地址 |
| `resultRef` | ResultRef | 否 | 导出结果引用：`{filePath(resultFile), fileName, fileType, fileByteSize, totalRows, exportDurationMs, downloadTime, downloadUrl}` 对应旧 `export_task`/`ExportStatusUpdateRequestDto` 全部字段 |
| `counts` | Counts | 否 | `{readNum, successNum, failedNum, totalNum, insertNum, deleteNum}` 对应 `InterfaceLog`/`JobResult` 字段 |
| `error` | ErrorInfo | 否 | `{code, message, detail, retryable}`；旧 `errorCode/errorMessage`、`ApiErrEnum`（1000-1301）、`MsgError` |
| `paramHash` | String | 否 | 旧 `export_task.PARAM_MD5` 去重键 |
| `cancelable` | Boolean | 否 | 是否支持取消；配合 `ExecutionContext.cancelRequested` |
| `extensions` | Map | 否 | 扩展（业务域自定义字段，不得污染核心字段语义） |

---

## 4. 四大核心 SPI 契约规范

### 4.1 多数据源与方言 SPI（`DataSourceDialectSpi`）

**职责**：统一多数据源连接生命周期、连通性测试、受控元数据探测、只读分页防爆查询、多库批量写入与方言 DDL/DML 生成；所有数据库方言差异只存在于该 SPI 的插件实现中，内核不拼方言 SQL。

**方法能力（行为契约，不写代码签名）**：

| 能力 | 行为约束 | 入参要点 | 出参要点 |
|---|---|---|---|
| 连接管理 | 按数据源定义创建/复用/关闭连接；连接参数 `driver/url/database/user/secretRef/连接池上限(maxconnections/maxshared/mincached)`；凭据必须以密文引用解析，禁止明文返回或日志打印；支持`只读连接`与`读写连接`分离 | `DataSourceDefinition`（来源旧 `jxd_datamodel_datasource`：`DB_TYPE/DB_URL/DATA_BASE/DB_USER/DB_PASS_CODE/MAXCONNE/MAXSHARE/MINCACHE`） | `ConnectionHandle`（不向 SPI 外泄漏 JDBC 对象；或仅由方言内部持有） |
| 连通性测试 | 真实建立连接并执行最小探活（旧 `dbConnect` 异常 `status=2`）；返回统一状态 `OK/UNREACHABLE/AUTH_FAILED/DRIVER_MISSING/UNSUPPORTED`，支持超时 | `DataSourceDefinition` + `timeoutMs` | `ConnectivityResult{status, latencyMs, dialectDetected, message}` |
| 元数据探测 | 对给定 SQL/表给出列元数据（列名、注释、类型、长度），必须按方言生成无副作用的探测查询（禁止无条件 `sql + " limit 1"` 这类跨方言错误写法；MySQL/PG/CK 查系统表，Oracle/DB2 若未实现须返回 `NOT_SUPPORTED` 而非 `null`）；执行前做受控 SQL 校验；SQL 中 `{param}` 占位符在探测阶段替换为安全 `null` | `ProbeRequest{sqlOrTable, dataSourceId, ctx}` | `List<ColumnMeta>`（复用 3.3）+ `warnings` |
| 只读分页防爆查询 | 只允许 `SELECT/WITH` 类只读语句（拒绝 DDL/DML/多语句/注释注入）；强制注入方言正确的行数上限/分页（支持 `limit/offset`、`rownum`、`fetch first`、CK `LIMIT`）；必须设置查询超时、fetchSize、最大返回行数 `maxRows`；支持流式游标分块；表名必须通过白名单校验（旧 `checkInBmd>0` 语义）后才允许动态拼表，排序/过滤字段需通过 SQL 安全检查 | `ReadQueryRequest{sql, params, page{startRow,rowNum}, maxRows, fetchSize, whitelistEnabled, tableNames}` | `TabularResult`（含 `columns` 与 `cursor`） |
| 多库批量写入 | ①生成方言批量 INSERT/UPSERT/DELETE/UPDATE 语句；②管理 `<target>_TMP` 等临时表/暂存表生命周期；③按 Sink 提供的键与策略执行方言合并（见 4.3）；④分批提交（默认每批 10000，可配），失败可回滚或整批失败；⑤方言写后行数对账；⑥事务/提交/回滚语义显式提供 | `BatchWriteRequest{sqlTemplate/batchRows, targetTable, keys, mergeStrategy, batchSize, transactionPolicy}` | `BatchWriteResult{affectedRows, insertedRows, updatedRows, deletedRows, error}` |
| 方言运维能力 | ClickHouse：`OPTIMIZE TABLE ... FINAL`（支持 `ON CLUSTER`/`PARTITION`）、`SYSTEM SYNC REPLICA`、`_sign` 折叠与临时表合并、表分区/副本校验；其他方言：对应 upsert/merge 语句 | `DialectCommand`（命名能力 + 参数） | `CommandResult`（可取消/超时） |
| SQL 安全检查 | 提供统一 `validateQuery`：拒绝 `;` 多语句、注释、`--`、`/*`、关键字堆叠（复用旧 `SqlInjectionUtil` 的规则并升级为方言感知）；对标识符（表名/列名）走白名单/引用符校验 | SQL + 参数 | `SafetyVerdict{PASS/REJECT(reason)}` |

**方言与旧代码映射**：

| 统一方言枚举 | 旧标识 | 证据 | 状态 |
|---|---|---|---|
| `MYSQL` | `DbTypeEnum.MYSQL("1")` / `InterfaceConfig.mysql=12` | `datamodel/constant/DbTypeEnum.java`、`JixuAdapter/.../ReadDBMySQL`、`ExeMySQLScripts` | 必需，内置插件 |
| `POSTGRESQL` | `DbTypeEnum.PSTS("4")` / `PGSQL=18` | `DBPostgre`、`ReadDBPgSql`、`ExePgSqlScripts` | 必需（真实 test 环境） |
| `ORACLE` | `DbTypeEnum.ORCAL("2")` / `oracle=11` | `DBOracle`、`ReadDBOracle`、`ExeOracleScripts` | 可保留（历史客户待确认；元数据能力需补齐或 `NOT_SUPPORTED`） |
| `CLICKHOUSE` | `DbTypeEnum.CH("3")` / `CLICK_HOUSE=16` | `DBClickHouse`、`ReadDBClickHouse`、`ExeClickHouseScripts` | 必需（双写/校验/折叠语义） |
| `GBASE` | `DbTypeEnum.GBASE("5")` / `GBASE=25` | `ReadDBGbase`、`ExeGbaseScripts`、`DBDb2`（无 `DBGbase` 连接类） | `[待人工补充：是否有存量 GBase 需求]`；无实现时显式 `UNSUPPORTED`，不得静默回退 |
| `DB2` | `DbTypeEnum.DB2("7")` / `db2=14` | `DBDb2`、`ReadDBDB2`、`ExeDB2Scripts`、`WEB-INF/lib/db2jcc4-1.0.jar` | 同上，按需确认；驱动不得放入 SPI |
| `GOLDENDB` | `GOLDEN_DB=17` | `ReadDBGoldenDB`、`ExeGoldenDBScripts` | 按需确认 |
| `SQLSERVER`(`13`)/`ACCESS`(`15`)/`IGNITE`(`19`) | `InterfaceConfig` 中有枚举选项但无 `Read*/Exe*` 实现 | `InterfaceConfig.java` | 新契约明确“不支持”，前端选项同步收敛 |

**异常契约**：`DataSourceException` 统一错误类型枚举 `CONNECT_FAILED/AUTH_FAILED/DRIVER_MISSING/SQL_REJECTED(安全校验)/TABLE_NOT_WHITELISTED/UNSUPPORTED_DIALECT/QUERY_TIMEOUT/EXECUTION_FAILED/ROW_COUNT_MISMATCH/COMMIT_FAILED`；每类携带 `retryable` 标志。**幂等约束**：只读查询天然可重试；连通性/元数据探测无副作用；写入必须结合 Sink 幂等键（4.3），方言层禁止隐式重试非幂等 DML；DDL 类操作必须走显式“运维命令”并经审批/配置开关。

---

### 4.2 统一模型执行 SPI（`ModelExecutionSpi`）

**职责**：统一收口老系统五类模型/数据执行形态：① SQL 单元模型（含复合模型嵌套）；② 在线 Python 模型/API；③ 异步重算模型（异步导出/重算任务）；④ 外部批处理（`ycbatch`/adapter/dcm 下游任务）；⑤ 模型元数据刷新与缓存失效。统一输出 3.3 `TabularResult`，统一错误 `ApiErrEnum` 语义。

**模型类型与执行适配器**：

| 模型类型 | 旧实现证据 | 执行适配器 | 执行形态 |
|---|---|---|---|
| `SQL_UNIT_MODEL`（单元数据模型） | `datamodel/service/impl/DataSourceServiceImpl`（`jxd_datamodel_single/field/readInfo/writeInfo`、`jxd_singlemodel_params`）；执行走 Python `/robot_tool/query_model_data` | SQL 模型执行器（元数据解析+参数绑定+远程 SQL 渲染执行+结果归一） | 同步查询，可流式/分页 |
| `SQL_COMPOSITE_MODEL`（复合模型） | `jxd_datamodel_dubbo`、`jxd_dmdubbo_field`、`jxd_dubmodel_params`、`jxd_model_index_map`（`AppJoinKeyNew`）；`runComplexModel` 组装 `dataModelList` | 复合模型执行器（子模型解析、Join 拓扑、字段映射、嵌套调用） | 同步查询（可递归/嵌套） |
| `PYTHON_API_MODEL`（在线 Python 模型/API） | `api/mamage/ApiManageServiceImpl`、`ApiCtrlService`、`ApiAsycService`、`PyClient` | Python API 执行器（ACL） | 同步 + 缓存 + 异步预取 |
| `ASYNC_RECALC_MODEL`（异步重算/导出） | `export/ExportTaskServiceImpl`、`ExportDispatchJob`、`ExportController`；`batchSplitJob/BatchSplitJobService` | 异步任务执行器 + 队列 SPI | 异步提交 + 回执 |
| `EXTERNAL_BATCH`（外部批处理） | `dcm/DcmBatchCallService`、`DCMonitorServiceImpl.exeDisJobGroup`、`ExecuteJixuAdapterImpl` | 外部批处理适配器（HTTP 调用/轮询/停止/重试） | 异步提交 + 状态轮询 |

**SQL 单元模型支持的动态参数语法、占位符、条件拼接与嵌套（重点核查，字段全覆盖）**：

| 语法/能力 | 老系统证据（精确到类/行） | SPI 契约要求 |
|---|---|---|
| 表名直填简写 | `DateSourceAbstract.getTableCloumnList`：`if (!sql.contains(" ")) sql = "select * from " + sql` | 元数据探测解析仅对纯表名做默认 `select *`；执行 SQL 不做隐式改写（除非模型配置显式标记） |
| `{paramName}` 命名占位符 | `DateSourceAbstract` 探测时把 `{...}` 替换为 `null`；`DataWareServiceImpl.getTableSqlParams` 抽取 `{xxx}` 生成参数清单；`ReadDBAbstract.fetchSqlParams` 将 `{param}` 替换为 `?` 绑定参数，`${param}` 做字面替换 | 契约定义占位符解析器：`{name}` = 绑定参数（按方言参数化，禁止字符串拼接）；`${name}` = 受控字面量替换，仅允许声明为 `IDENTIFIER/TRUSTED_LITERAL` 的参数，默认禁止，防止注入；未匹配参数必须报错（旧实现抛 `InterfaceException("没有找到匹配的SQL参数: ...")`），不得静默保留 |
| `sqlFields[a,b]` / `sqlFields[*]` 动态投影占位符 | `DataSourceServiceImpl.getDetialModel`：若 readInfo.sql 不含 `sqlFields` 则在 `from` 前插入 `sqlFields[ ]`、在位置 6（`select` 后）插入 `sqlFields[ `；`ApiManageServiceImpl.genIndLibSqlMap`：`selectHeader+" sqlFields["+selectFields+"] "+selectBody`（注释 `select sqlFields[*] from TableA`） | 契约必须支持该投影语法：解析 `sqlFields[*]`（全部字段）与 `sqlFields[a,b]`（指定列，来自 `ExecutionContext.selectedFields`）；由模型元数据插件做稳健 AST 解析，不再依赖固定下标 `insert(6, ...)` 与仅含 `select` 的 SQL；空 SQL/非 `select` 开头必须给出可定位错误 `API_1301` 同等语义 |
| `sql_` 前缀参数 | `CommConstant.SQL_PRIX = "sql_"`；`DataSourceServiceImpl.getModelResult`：遍历 `gpDto.param`，空串值移除，键含 `sql_` 则去前缀后放入 `param`，并默认加入 `limit=10`；`ApiManageServiceImpl.trendParam` 对 `sql_` 前缀参数剥离后返回 | 契约规定输入参数与 SQL 绑定参数的命名空间：接受 `sql_xxx` 作为 SQL 参数入口并归一为 `params.xxx`；空串参数按旧规则丢弃（若 `mustNotEmpty=true` 则按参数定义报错）；默认行限制 `limit` 仅作为“未配置 maxRows 时的缺省防爆值”，可被 `ExecutionContext.maxRows` 覆盖，不得在契约外隐式改业务语义 |
| 条件拼接（追加条件） | `ParamListDto`: `param/paramType/criteriaLeft/calcMethod/defaultValue/mustNotEmpty/desc`；`PyParamDto.supportAppendCriteria`；`DataSourceServiceImpl.getDetialModel` 当 `supportAppendCriteria` 非空时把 `mdParamList` 写入 `ModelJsonDto.appParamList`（供 Python 追加 SQL 过滤）；`ApiManageServiceImpl.loadIndLibParams` 依字段名含 `START`→`calcMethod="<="`, `END`→`">="`, 其余 `"="`，日期类型统一规则；`dwd_ast_info`/`dwd_ptl_info` 的 `START_DATE/END_DATE` 重命名为 `DATA_DATE_END`/`DATA_DATE_START` 并交换语义 | 契约参数规格必须包含 `criteriaLeft`（左表达式/列）、`calcMethod`（操作符，至少支持 `=`、`<`、`<=`、`>`、`>=`、`<>`、`LIKE`、`IN`、`BETWEEN`）、`defaultValue`（缺省值）、`mustNotEmpty`（缺省或空时报错 `API_1301` 级参数错误）、`paramType`（控件类型）；拼接结果由模型执行器交给方言/渲染插件按参数化方式生成，禁止字符串拼接；旧日期范围重命名规则作为“参数别名映射”配置在业务域，不写死内核；`appParamList` 在“追加查询”模式下必填 |
| 参数控件/静态动态标记 | `SqlParamDto.labelDynamic("0"/"1")`：`genParamsMapForClass` 中 `labelDynamic=="1"` → `required=true`；`ParamsCtrlEnum`/`ParamsCtrlSpecEnum` 控件类型；`genIndLibTbParams` 按表名归属参数 | 参数定义增加 `required`、`dynamic`（静态/动态）、`controlType`、`sourceTable` 字段；参数求值按“任务参数解析器”插件执行，契约保留 `DATE_WIDTH` 日期范围派生 `START_DATE/END_DATE` 语义为通用能力 |
| 模型配置/层级参数 | `ApiManageServiceImpl.genPyResultJson`：`apiCallType=CST_RPT` 走自定义报告；`appType=PYTHON` 算法库走 `query_ind_class`，否则走 `query_ind_libs`；`reSetDataHierarchy` 把 `config.dataHierarchy` 注入 `param`；直连中台调用时从 `param` 移除 `condition/asset_tree/port_tree/showPortTree/showAssetTree/showPort/returnDetail/showGroupField/filters`；`addSortFields` 从 `sortField/sortOrder` 生成 `sortByList`；`addMonitorFields` 把监控配置转入 `appFields[].monitorList` 并清空 `monitorList`；`genParamsMapForClass` 为算法库生成虚拟指标库 `default_ind_lib` 的 `paramsMap` | 契约将上述参数转换固化为“执行前参数编排”插件的可配置步骤；`ExecutionContext` 必须覆盖 `apiCallType/appType/serverEndpointOverride/dataHierarchy/selectedFields/orderBy/filters/monitorList/expressionCols/columns` 等全部字段；`sortField/sortOrder→sortByList`、`dataHierarchy` 注入属于通用参数编排能力，业务特定移除项（`port_tree` 等业务树开关）归业务域/调用方处理，不进入 SPI 契约 |
| 嵌套模型调用（复合模型） | `DataSourceServiceImpl.runComplexModel`：查 `jxd_datamodel_dubbo` 基本信息、`jxd_dmdubbo_field` 字段（`SINGLE_MODEL_CODE` 去重得到子单元模型列表，`DubFieldDto.sourceMd` 为 Python 需要字段）、`jxd_dubmodel_params` 参数、`jxd_model_index_map.INDEX_TEXT` 解析为 `List<AppJoinKeyNew>`（`indexInfo/indexInfo2/appJoinKey/appJoinKey2/joinType`）；`mode_codes` 指定待执行模型编码，逐个执行/组装；`getDetialModel` 可返回全量模型配置给 Python `model_to_ind_funcs`；`getDataModelRelatedList` 依赖模型被 API/ZBK/SFK 引用的关系 | 契约定义 `CompositeModelDefinition`：主模型 + 子模型引用（`childModelCodes`/`dataModelList`）+ Join 关系（`JoinEdge{leftRef, rightRef, leftKeys[], rightKeys[], joinType}`）+ 字段映射（`sourceModelCode`、`key/alias/label/type/desc/hide`）+ 参数集（`key/param/calcMethod/paramType`）；嵌套执行必须支持递归依赖解析、循环引用检测（阻断并报 `MODEL_CYCLE`）、子模型缓存键隔离、子模型失败向上传播；对 `model_to_ind_funcs` / `get_ind_class_by_mode_code` 等远程刷新调用以模型引用关系为失效单元 |
| 结果与写入字典 | `WriteDataDto.tablesDict`（存储为 `jxd_datamodel_writeInfo.TABLE_DICT` JSON）：`SqlListDto{table, keys[], operation[], upsert/insert/update/delete}`，其中 `ListSqlDto{sql_list[]}`；`jxd_datamodel_writeInfo` 另存 `DATASOURCE_ID/DBTYPE` | 契约输出 `WritePlan{targetDataSourceId, dialect, tableOpers[]{table, keys[], operations[], upsert/insert/update/delete sqlList[]}}`；写模型的执行幂等由 keys + 4.1 批量写入保证 |
| 元数据刷新/缓存联动 | `DataSourceServiceImpl.flushPyDataModel` 调各 Python 节点 `/robot_tool/model_to_ind_funcs`；`addDataSource` 调 `/ext_tool/clear_cache`（`cache_name_list:["data_source_cache"]`）；`callPyGenModel` 同刷新；`ApiAsycService.flushApiCache` `@CacheEvict(midApiCache, allEntries=true)` | 契约以 `ModelLifecycleHook`（保存/更新/删除/数据源变更）触发：①PEP 远程元数据刷新（Python 节点列表来自配置/服务发现适配）；②缓存命名空间失效（`data_source_cache`/`midApiCache`）；刷新失败必须返回告警而非吞掉（旧实现仅日志），且对模型执行设置“元数据版本号”校验避免读到旧结构 |
| 参数与安全边界 | `genPyResultJson` 中参数与字段映射，`SqlInjectionUtil` 校验 | 契约要求所有参数化绑定；`{param}`/`:param` 禁止直接字符串拼接，`${}` 需显式 `TRUSTED_LITERAL` 标记并做白名单；`selectedFields` 进入 `sqlFields[]` 前要校验为合法列标识符 |

**在线 Python 模型的契约细节（覆盖 `api` 包真实行为）**：

| 约定项 | 内容 |
|---|---|
| 入口与路由 | `ExecutionContext.apiName/resource` 对应旧 `CJC_VIEW.APP_NAME`（`apiManageDao.loadApiByViewName`）；资源为空时 `config` 由调用方直接提供（旧 `pyDto.getResource()==null` 分支）；`appType=="PYTHON"` → 调 `/robot_tool/query_ind_class`（算法库），否则调 `/robot_tool/query_ind_libs`（指标库）；`apiCallType=="CST_RPT"` → `/ext_tool/run_api_report`；`serverEndpointOverride`（旧 `cstFinServers`）直连指定节点，否则按配置节点轮询/服务发现（旧 `resDistInf.getServerIp`/`getCstServerIp`，新体系由外部节点配置供给） |
| 受控参数编排 | ①`startrow/rownum` → Python `param` 中 `page=startrow`、`length=rownum`（仅当 `rownum!=0`）；②`addSortFields` 依据 `sortField/sortOrder` 匹配 `appFields` 生成 `sortByList`；③`addMonitorFields` 将 `monitorList` 转移到对应 `appFields` 监控配置；④`appParamList` 参数名按 `name`/`param` 映射重写；⑤`paramsMap` 参数匹配 `key2` 并处理 `name` 中的 `库.字段`；⑥`expressionCols`/自定义指标传递；⑦`dataHierarchy` 注入 `param`；⑧直连中台调用时移除 `condition/asset_tree/...` 等展示控制参数（业务域配置项）；⑨算法库场景生成虚拟源 `default_ind_lib` 并设置 `indClassName=appApi`；⑩`API_1200`（视图不存在）、`API_1201/1202/1203`（配置缺 `appFields/appGroupList/sortByList`）、`API_1300`（执行参数缺失）、`API_1301`（解析异常）必须保留为对应错误码 |
| 缓存策略（由 `TICM-ZT` 系统参数驱动） | `API_CACHE_FLAG`（`ON` 开启）；`API_CACHE_NEXT_PAGES`（预取后续页数）；`API_CACHE_FORBID`（逗号分隔的不过缓存 API 白名单）；缓存键 = `PyParamsDto.cacheKey()`（序列化请求并排除 `curUser/token`）；缓存实现 = 4.4 缓存 SPI，命名空间 `midApiCache`；缓存条件 = 结果非空且 `status==true`；不加缓存时直接走 `getPyResultFinal`；缓存开启时须加 `cacheKey` 级并发锁（旧实现线程内 `HashSet` + 100ms 轮询、上限约 1000s，仅单进程有效；契约要求双模锁 SPI，重模式下分布式锁，锁等待超时与失败降级显式配置）；`startrow>0` 时预取 `nextCachePage` 个后续页并写缓存（异步预取任务纳入 4.4 队列）；`flushApiCache` 全量失效；旧问题记录：`ApiAsycService.flushApiCache` 的 `@CacheEvict` 与内部调用边界需在新契约中改为显式缓存 SPI 失效操作 |
| 结果与观测 | 输出统一映射自 `PyResultData`（`code/message/status/total/records/root/data/ind_name_list/msg_list/dataCount/customer_fields/group_total`）→ `TabularResult`（`rows` 对应 `root` 或 `data`；列元数据来源于 `ind_name_list`：`ind_code/ind_name`；`dataCount=records`；失败时对外保留“请求完成，API执行出错”并剥离 `msg_list` 细节到日志，与旧 `getPyResultFinal` 行为一致）；每次执行落执行日志（旧 `jxd_interfacelog` 字段 `requestMsg/startTime/endTime/exeUser/readNum/curstatus/errorMsg/sourceId/classIfy=API`），新契约要求日志写入作为可选观测钩子（不阻塞主路径） |
| 异步预取/导出 | `ApiAsycService.getPyResult` 异步预取逐页（`startrow+roundNum`），同 `cacheKey` 加锁；`downPyResult/downPyResultByCol` 的同步下载在新体系中可映射为“导出任务”（`ASYNC`）或直接结果流输出，金额单位（`unit=1` 万、`unit=2` 亿）与 `labelTypesMap` 换算属于业务/展示层，不进入 SPI |

**异步重算/导出模型契约**：

| 约定项 | 内容（字段/参数全覆盖） |
|---|---|
| 任务字段 | 覆盖旧 `ExportTaskDto`/`export_task`：`taskId, functionName, functionCode, userId, userName, fileType, businessParams, viewParams, paramMd5, status, retryCount, workerNode, reusltFile(保持旧拼写兼容读), fileName, fileByteSize, fileSize, totalRows, exportDurationMs, downloadTime, createdTime/updateTime`；统一映射见 3.4/4.4 |
| 调度与并发 | `dispatchIntervalMs=5000`、`dispatchFetchSize=50`、`globalConcurrency=5`、`perUserConcurrency=2`、`callbackTimeoutSeconds=600`、`maxRetryCount=3`、`cleanupCron="0 0 2 * * ?"`、`cleanupBatchSize=1000`、`cleanupRetentionDays=30`、`connectTimeoutMs=3000`、`readTimeoutMs=10000`、`downloadReadTimeoutMs=0` |
| 执行语义 | 提交时按 `userId+functionCode+paramMd5` 去重（旧 `DuplicateExportTaskException`/唯一索引）；认领→提交 Python 节点→等待回调更新状态；超时按原节点重试；取消→`CANCELLING`→`CANCELLED`；清理任务删除过期记录并调用 Python `cleanupExportTask` 清理文件；节点列表由配置/服务发现插件提供（替代旧 `ExportPyClient` 轮询 Eureka `EXPORT_PYSERVICE`） |
| 拆分重算 | `batchSplitJob` 按 `taskCnt/portLimit` 拆分下游批处理并发提交（`batchTimeout`、`syncReplicaTimes`、`optimizeForce/optimizeType/checkOptimize`、`ckClusterEnabled`/`clusterName`），子任务回执进入同一任务状态机/回执结构；ClickHouse 折叠通过 4.1 方言运维能力执行 |
| 幂等约束 | 同一 `taskId`/`paramMd5` 不得重复执行产出；重试需保证 Python 侧/文件系统临时文件可覆盖；回调更新状态使用状态机 CAS（终态不可被迟到回调覆盖）；清理可重复执行 |

**外部批处理模型契约**：覆盖旧 `dcm/DcmBatchCallService`（`executeBatchJob/getBatchJob/stopBatchJob/getJobList`；目标地址判断：IP 正则直连 vs 服务名路由；`@Retryable` 3 次 500ms）与 `fxjx_batch` `/sysBatchApi/{exeJixuAdapterAsync,fetchJobStatus,getJobList,health}`、`ExecuteJixuAdapterImpl.executeAdapterJob/getInstanceResult/stopJob`。契约输入 `{jobApiUrl, jobId, paramsMap, instanceId}`；输出 `AsyncReceipt`；超时/重试/停止/状态轮询语义明确；地址与鉴权由配置/安全插件提供，禁止硬编码 IP（审计第 6 节 #9）。

**异常与幂等总则**：①所有错误映射统一错误码：`MODEL_NOT_FOUND(API_1200 同义)`、`MODEL_CONFIG_INVALID(1201/1202/1203)`、`PARAMS_INVALID(1300/1301)`、`UPSTREAM_TIMEOUT`、`UPSTREAM_ERROR`、`INJECTION_REJECTED`、`CACHE_UNAVAILABLE(可降级)`、`TASK_CONFLICT(重复导出/重复模型)`、`UNSUPPORTED_DIALECT`；②同步只读执行幂等可重试；写入/异步执行必须携带 `taskId`/幂等键；③所有模型执行结果遵循 3.3，所有异步任务遵循 3.4。

---

### 4.3 ETL 插件流水线 SPI（`EtlPipelineSpi`）

**职责**：统一收口老 `adapter` 的“源端读取（分块流式）—校验过滤加工链—目标幂等写入—任务级编排”能力，并单独为全局聚合类需求提供**整任务逃生舱**契约。

#### 4.3.1 源端读取 SPI（`SourceReaderSpi`）

| 约定项 | 内容（覆盖旧 `ReadDataFile`/`ReadFileBasic`/`ReadDBAbstract` 语义） |
|---|---|
| 能力声明 | 插件声明 `supportedFormat`（`DB_MYSQL/DB_ORACLE/DB_PG/DB_DB2/DB_CLICKHOUSE/DB_GBASE/DB_GOLDENDB/FILE_CSV/FILE_TXT/FILE_EXCEL/FILE_XML/FILE_GZ/FILE_GZCSV/FILE_DBF/FILE_TA/MAIL/FTP/SFTP/HDFS_KAFKA...`）、`streaming=true`、`scrollable=true`、`multiFileSupported=true`、`localLoadSupported` |
| 分块流式读取 | 输入 `ReadRequest{sourceConfig, params(from ExecutionContext/参数解析器), chunkSize, cursor, startRow, maxRows}`；输出 `ReadChunk{columns, rows, totalRecords, fetchedRecords, cursor, allDataReady, warnings}`；分块默认大小 `onePageRecords=10000`，JDBC 侧 `fetchSize=10000`、`ResultSet.TYPE_FORWARD_ONLY/CONCUR_READ_ONLY`（旧 `ReadDBAbstract` 行为）；多文件模式按文件顺序逐文件处理并回传已读文件集合（旧 `readedFiles`/`allDataReadyFlag`） |
| 读取前校验与一致性 | 数据库源：取数前查总量与周期最大值（`getMaxValue` 依赖 `paramsCycleType` 配置列），取完最后一个分块后重新查总量与最大值并比对，不一致任务失败可重试（旧 `acceptFailedNum=3`、1s 间隔）；总量 `totalRecords - totalfilternum` 与 `_TMP` 行数核对规则保留；文件源：起始行 `tableStartLine`、结束符 `tableEndChar`、分隔符 `tableSpilitChar`、编码 `enCodeType`、通配符匹配、`.OK` 文件检查（`okCheckFlag/okChars/okWaitTime`）、多文件名日期公式 `yyyyMMdd`/`exeDate` 解析、备份移动（`backupFlag/backupPath`） |
| 参数与探测 | 支持 `:param`、`{param}`、`${param}` 占位符（详见 4.2/下方参数求值说明）：`{param}` 绑定 `?`；`${param}` 仅受控字面量替换；`:param` 参数值来自任务参数解析器（`paramsType/paramsCycleType/paramsOut`），数组/List 生成行转列子查询（旧 Oracle `regexp_substr` 拼接，新契约需方言支持并按方言生成，不写死 Oracle）；读取列名的探测 SQL 不得执行有副作用的语句；SQL 安全检查复用 4.1 |
| 特殊整任务路径 | 旧 `ReadDBAbstract` 中 `tb2tb`（SQL 含 insert 且配置目标表：先 `INSERT INTO <target> SELECT ...` 写 `_TMP` 临时表）、`upIsertSqls`（无目标表且 SQL 起始为 insert/update/alter/drop/optimize/delete/create/truncate，按 `;` 拆分直接执行；`CREATE PROCEDURE/DROP PROCEDURE` 不拆分）不按“读取行”处理，纳入 4.3.4 整任务逃生舱的 `DIRECT_SQL_TASK` 模式 |
| 资源与取消 | 可配置 `queryTimeoutMs`、`fetchSize`、`maxRows`；协作式取消检测（旧 `Thread.interrupted()` 抛“人工停止ETL”）；异常必须携带当前任务/块/文件定位信息 |
| 幂等约束 | 文件源重试需从已读游标恢复或整文件重处理；数据库源游标（LIMIT/OFFSET 或主键水位）必须稳定可重放，且重放结果与目标端幂等写入配合（见 4.3.3） |

#### 4.3.2 变换链 SPI（`TransformSpi`）与流式/全量分类

**变换链编排顺序**（覆盖旧 `InterfaceAssembleMsg.genMsg` + `InterfaceFieldsService.genAdvanceMsg`）：①按 `colType` 顺序加载配置：`baseType(1)` → `advanceType(2)/globalType(6)/groupType(4)/groupAdvanceType(5)` → `filterType(3)`；②每条输入行执行基础列抽取/校验（截取、trim、字符编码字节切片 `colStartNO/colEndNO`，数量不足填 `""`）；③校验失败中止任务（不计过滤数）；④过滤决定保留/丢弃（过滤数累加 `filterNum`）；⑤基础校验通过行进入 `advance/global` 逐行加工；遇到 `groupType` 时收集其后的连续 `groupAdvanceType` 配置作为组内聚合函数，其他列进入 `unGroupCfgList` 在分组后递归继续 `genAdvanceMsg`；⑥输出列映射 `InterfaceMsgColMap`（`msgCol→colConfig.colname`）生成目标字段或消息模板替换 `@##@msgCol@&@`（`InterfaceConfig.fieldStart/fieldEnd`） |

**旧 `func` 插件流式分类表（必须 100% 覆盖）**：

| 类别 | 旧类（示例） | 处理粒度 | 是否需要整任务/跨块状态 | 新契约标签 |
|---|---|---|---|---|
| 校验（baseType） | `func/validate/*`（7 个类） | 逐字段/逐行 | 否 | `ROW` 流式 |
| 增强（advanceType） | `func/advance/*`（约 48 个：数学、字符串、日期/工作日、映射、脚本、UUID、系统时间等） | 逐行（读取本行前序列值 `[列名]`，结果写当前新列） | 否（仅节假日/序列/系统时间属外部只读依赖，按行查询可缓存） | `ROW` 流式（声明 `externalReads`：holiday/sequence/clock） |
| 过滤（filterType） | `func/filter/*`（13 个） | 逐行 | 否；但 `FilterExistInTableCache` 在 `cfgGlobalMap` 中缓存目标表已有集合，**跨块复用**；`FilterGreaterSysDate` 依赖系统日期 | `ROW` 流式；带跨块状态者标 `TASK_STATEFUL`（状态按任务实例隔离，任务结束/失败 `cleanFilterCache` 释放） |
| 全局变量（globalType） | `func/global/GlobalSetValue` | 逐行求值，写入任务共享 `globalVars`（`A.compareTo(B)==0` 时返回 C），后续行可见 | 是（顺序敏感的可变任务状态，禁止跨分片无序并行） | `ROW_ORDERED + TASK_STATE`；单任务有序单遍，不允许无序分区执行 |
| 参数（paramsType） | `func/params/*`（`ParamsSetValue` 等） | 每次语句读取/执行前求值一次（非逐行） | 否；`paramsOut` 读外部入参，支持 `param:default` | `STATEMENT_SCOPE`（读取前解析） |
| 循环参数（paramsCycleType） | `ParamsFetchLastMaxData` | 任务初始化时读取上次成功保存的最大值（按类型缺省 `19900101`/SQL 日期/`-9999999`/空串），任务成功后回写 `InterfaceParamsLastMax` | 跨任务轮次持久化（检查点） | `CHECKPOINT_INIT/COMMIT`（内核在任务成功收尾时原子提交；失败不提交） |
| 外部参数（paramsOut） | `ParamsOutTransfer` 等 | 任务级外部参数读取与默认值 | 否 | `TASK_PARAM` |
| 分组（groupType） | `GroupBasic`（`funcParams` 以 `|` 分割，后半为分组键；对传入的整个 `sourceHMList` 生成分组结果集） | **整批全量聚合**（旧实现作用于单次 `dataContainer`，即一个读取批次/一次传入 `sourceDataList`，默认最多 10000 行；分块读取时仅块内聚合） | 是（必须看到整批/整任务所有行；且分组顺序影响 `First/Last`） | `BATCH_FULL`（兼容旧语义）/`TASK_FULL`（整任务语义，走逃生舱） |
| 分组增强（groupAdvanceType） | `GroupSum`、`GroupAverage`、`GroupFirst`、`GroupLast`、`GroupMax`、`GroupMin`、`GroupSumBigDecimal` | 组装内聚合（`groupCal(colName, groupRows)` 返回组值） | 依赖 `groupType` 的整批分组结果 | `BATCH_FULL/ TASK_FULL` |
| 目标键标记（10/11/14） | `mergeKey`、`mergeDelKey`、`mergeKeyNullEnable` | 非计算函数，供 Sink 幂等合并声明复合主键 | 否 | 写入键元数据 |
| 导出专用列（7/8） | `exportBaseType=7`、`exportFinalType=8` | 导出列定义与最终处理 | 否 | 导出映射配置（与写入端配合） |
| 自定义扩展 | `customBeforeExecute`/`customAfterExecute` 指向 Spring bean `AfterCallClasses*`，通过 `AdapterComFunction.executeCustom` 执行 | 任务前/后整任务钩子 | 任务级 | `TASK_HOOK`（明确不走 SQL 变换链） |
| 下游回调 | `afterCallClass`（`AfterCallClassesAbstract`，任务成功后 `new Thread(service).start()`，子适配器失败则标记父任务失败）、`ExecuateChildTask`（`dependency`/`depNoDataGoFlag`） | 任务成功后异步触发 | 是（事件驱动） | 任务事件/子任务编排（4.4 队列） |

**参数解析器契约（覆盖 `paramsType/paramsCycleType/paramsOut`）**：插件声明参数名、计算方式、缺省值、依赖列、所需方言能力（如数组展开行转列）；求值时机为每条读取语句/待执行 SQL 渲染前；参数值类型化（`Integer/Double/BigDecimal/Date/Timestamp/String/Array/List`，按旧 `PreparedStatement` 绑定规则：时间戳/日期/SQL 日期、数值统一 `setDouble`、其余 `setString`）；占位符解析失败必须中断任务并报可定位错误，不得留下未替换占位符。

#### 4.3.3 目标幂等写入 SPI（`SinkWriterSpi`）

| 约定项 | 内容（覆盖旧 `ExecuteDBAbstract`/`Exe*Scripts`/`Write*File`/`ExpAssembleOutput` 语义） |
|---|---|
| 写入模型 | `WriteRequest{targetConfig, writeDefinition(from ExecutionContext/消息模板), mode: MERGE/UPSERT/APPEND/DIRECT_SQL, keys(mergeKey/mergeKeyNullEnable), deleteKeys(mergeDelKey), writeBatchSize, transactionPolicy, tmpCheckEnabled, delTargetOnly, zipFields, isModifyColumn:"IS_MODIFY", ckUpCols, batchExeFlag/executeNum}` |
| 目标暂存表与数量校验 | 数据库目标：先写 `<target>_TMP` 暂存表（CK 场景另需临时表 `optimize final`）；写入前读取目标列（从 SQL `insert(cols)` 提取或查询目标表列）；`_TMP` 行数必须等于 `totalRecords - totalfilternum`，否则任务失败并回滚（旧 `tmpCheckFlag=false` 可显式跳过并打日志）；**行数对账失败一律失败，不允许部分成功** |
| 幂等合并语义 | `mergeDelKey`：先统计并删除目标表中同键记录（`exists (select 1 from tmp ...)`）；`mergeKey`：对存在的键更新，非键列以 `IFNULL(SOURCE, TARGET)` 保留旧非空值（`mergeKeyNullEnable` 存在时禁用 null 保护，直接覆盖）；`mergeKeyNullEnable` 键为 null 也参与匹配；`IS_MODIFY='N'` 的行不参与更新（旧 `ExeMySQLScripts` 逻辑），仅插入；更新后 `insert ... where not exists` 插入新键；`delTargetOnly` 只删不插；行数核对：`tmp行数 == 更新数 + 插入数 + IS_MODIFY跳过数`，不一致回滚报错；`zipFields` 拉链表按拉链规则合并；ClickHouse：`_sign` 折叠（`CollapsingMergeTree/ReplacingMergeTree`）、`ckUpCols` 指定更新列、`optimize final`（内存 CK/`isMemoryChDb` 跳过 optimize） |
| 事务与失败处理 | 目标连接手动提交/失败 `rollback()`（旧 `DataServiceCenter` 第 2 步），失败信息含原因链；单条 SQL 模板消息允许 `executeSQLMsg` 直接执行（`ExecuteSQLMsg`：解析 `SQLBody`、`@##@field@&@` 参数占位替换为命名参数、非法 SQL 结构报错；批量 `batchExeFlag=true` 时 `executeBatch` 每 10000 条一批）。新契约要求：任何写入策略失败后目标表不得出现半套数据（采用事务或“暂存表+原子切换/补偿删除”），重试可重入 |
| 周期检查点提交 | 仅当整任务成功（含子任务成功/文件移动成功等）时提交 `InterfaceParamsLastMax`（`lastValDate/lastValDouble/lastValStr`）并删除 `AdapterUniqueRun` 唯一运行标记；失败不推进水位（旧 `saveMaxCycleRmFlag` 行为） |
| 写入端形态 | 数据库 Sink（MySQL/PG/Oracle/DB2/CK/GBase/GoldenDB 方言策略）；文件 Sink（CSV/Excel/XML/XML 模板/TA/TXT/SFTP 上传；列名/表头开关、分隔符、结束符、编码、无数据是否生成文件、文件名序列 `ExpFileSeqService`）；导出模式（`ExpAssembleOutput` 复用同一字段加工链后写文件或写数据库，支持多文件导出开关 `mutipleOps`）；消息/下游 Sink（Kafka `ConContainer`、`afterCallClass` 回调、HTTP 下游 `AfterCallClassesJsonToDownstreamService`/`AfterCallClassesAutoBondService`） |
| 幂等键与冲突治理 | 同一任务实例重复执行时以 `(taskId/instanceId + target keys)` 为幂等边界；同一目标表/同一键并发写需由队列 SPI 串行化或数据库锁保证；`AdapterUniqueRun`/`runningSet` 的“同适配器不可重入”语义保留为任务唯一性约束（跨进程需分布式锁/唯一约束，不能只在内存 `runningSet`） |

#### 4.3.4 整任务逃生舱契约（`WholeTaskEscapeHatch`）

**触发对象**：任何无法在“分块流式、行级无序/有界内存”模型下等价表达的旧任务，具体包括：`groupType/groupAdvanceType`（整批/整任务聚合、`First/Last` 顺序语义）、`globalType` 顺序可变全局变量、`paramsCycleType` 跨轮次检查点、拉链表 `zipFields` 合并、`tb2tb`/`upIsertSqls` 直接 SQL/DDL/CK optimize 路径、跨文件聚合（多文件读取的全局统计）、`dependency` 子任务链与文件备份后置动作、自定义 `TASK_HOOK` 整任务前后钩子。

**声明与协商**：插件/任务定义显式声明 `executionScope`：`STREAMING`（默认分块流水线）或 `TASK_SCOPE`；`TASK_SCOPE` 任务须声明 `scopeReasons`（例如 `FULL_AGGREGATION`/`CROSS_FILE`/`CHECKPOINT`/`DIRECT_SQL`）、`aggregationScope`（`BATCH`=兼容旧实现块内语义 / `TASK`=整任务正确语义，迁移旧任务默认 `BATCH` 以保真，需业务确认后再切 `TASK`）、`associative`（聚合是否满足交换律/结合律，决定能否分区并行）、`memoryBudget`、`timeout`、`maxRows`。内核在任务校验阶段检查声明是否完备，不满足直接拒绝执行（fail-fast），不得退化为静默分块流式。

**三种执行策略（内核按声明选择，优先级从高到低）**：

| 策略 | 适用条件 | 契约要求 |
|---|---|---|
| ① 原生整任务插件（`WholeTaskExecutor`） | 插件自身声明可执行 `TASK_SCOPE`（如老 adapter 任务整体迁移为插件任务、`DIRECT_SQL_TASK`） | 插件通过 SPI 接收 `TaskDefinition + ExecutionContext + ReadSession + SinkSession` 并**自控完整循环**；仍必须使用内核的 4.1 数据源、4.3 Reader/Writer/参数解析器与 4.4 队列/锁；必须周期上报进度与心跳（不超租约）、响应取消、按任务状态机结算；不得再使用 Spring bean 自动发现或私有线程池；输出必须经统一 3.3/3.4 结构 |
| ② 有界物化（`BoundedMaterialization`） | 聚合需要整任务数据但无原生插件（`groupType/groupAdvanceType`、`globalType` 等） | 读取阶段调用 Reader 全量分块收集到任务级缓冲；超过 `memoryBudget` 时按 `spillDir` 溢写为临时分区文件/暂存表（不得静默 OOM）；物化完成后按**原有顺序**执行一次完整变换链（保证 `First/Last`、`global` 顺序语义与旧实现一致）；聚合键分组与组内函数按插件契约执行；结果经 Sink 幂等写入；物化数据生命周期随任务结束/失败清理 |
| ③ 聚合下推（`Pushdown`） | 分组键/聚合函数可翻译为方言 `GROUP BY` 且声明 `associative=true`，目标为数据库时 | 内核生成“源 SQL → 暂存表 → 方言 GROUP BY SQL → 结果表”的下推计划（4.1 方言能力 `supportsGroupPushdown`）；下推前后行数对账；不支持时回退策略②；下推不得改变过滤/校验失败语义（校验失败仍按行失败任务），对 `First/Last` 等非结合语义禁止下推 |

**资源与可靠性约束**：①`TASK_SCOPE` 任务默认独占/隔离线程池与连接配额（独立于在线查询与 `STREAMING` 任务），并发上限可配（对应 `batchSplit` 线程池与 `jixuTaskExecutor` 200/300 等资源隔离遗留问题）；②支持从检查点恢复（`cursor/水位/已处理`,配合 Sink 幂等重放），重试上限与退避在任务定义中显式配置；③取消必须协作式打断（兼容旧 `Thread.interrupted()` 语义）并在结束后清理溢写文件/临时表/锁；④可观测指标：已读行、变换/过滤计数、溢写字节、分组数、写入行、重试次数；⑤幂等：整任务过程中不得对外暴露半成品；最终提交遵循 4.3.3 的事务/对账/检查点规则。

---

### 4.4 轻重双模基础设施 SPI（`InfrastructureModeSpi`）

#### 4.4.1 结果缓存抽象 `ResultCacheSpi`

| 能力 | 契约（覆盖旧 `@Cacheable` 四命名空间、`CacheTemplate` 及刷新/锁行为） |
|---|---|
| 基本操作 | `get/put/evict/evictAll/contains/expire/ttl`（旧内嵌 `CacheTemplate` 已定义 `delete/deleteAll/hasKey/expire/getExpire/persist/...` 语义，保留对齐）；提供 `getOrCompute(namespace, key, ttl, loader)` 以原子或加锁方式防击穿 |
| 命名空间与键策略 | 必选 `namespace`（预置契约命名空间：`midApiCache` 缓存键为排除 `curUser/token` 的请求摘要、`treeNodeListCache`、`treeNodeTimeSeqCache`、`exchangeRateData` 键 `currency+'_'+priceDate`、`paramCache`、`data_source_cache`；业务域可注册自定义命名空间但不得污染内核命名空间）；键必须含租户/系统隔离维度（`tenantId/sysId`）；键内容不得包含敏感凭据；支持版本号以支持模型/元数据升级后失效 |
| 失效与一致性 | 支持单键失效、命名空间全清（旧 `flushApiCache`、`flushPyDataSource` 的 `ext_tool/clear_cache` 对应事件）、跨节点失效广播（重型模式必须）；提供并发锁能力（旧 `ApiCtrlLockService` 的按 `cacheKey` 互斥，轻量本地锁/重型分布式锁，等待超时与锁释放 finally 语义）；模型元数据变更时按“模型依赖图”失效关联缓存（旧 `model_to_ind_funcs` 刷新） |
| 策略/降级 | 未命中且无加载器返回空；缓存不可用（重型缓存断连）时降级：默认回退本地缓存或直通计算并告警，不得导致在线查询失败（除非任务显式要求强缓存一致性）；空值/失败结果是否缓存由策略决定（沿用旧 `unless = result == null or status == false` 语义，禁止缓存失败结果） |
| 观测与容量 | 命中率、大小、失效次数、击穿保护等待次数；本地缓存需配置最大条目/权重与过期回收；禁止无限增长（旧 `@Cacheable` 无界隐患） |
| 双模实现 | **轻量模式**：进程内缓存（如基于 JDK/轻量库实现，单进程/裸机部署；锁为进程内锁）；**重型模式**：分布式缓存客户端实现（旧系统候选为 Hazelcast/Redis；内核不绑定具体产品，由插件实现） |

#### 4.4.2 任务队列分发抽象 `TaskQueueSpi`

| 能力 | 契约（覆盖旧 `export_task` 调度、`DCMonitor` 任务组/明细、`batchSplit`、`adapter` 执行与 Quartz 自动任务） |
|---|---|
| 任务提交与幂等 | `submit(TaskEnvelope{taskId, taskType, payload, idempotencyKey, priority, concurrencyKey, scheduledAt, maxRetry, timeout, callbackUrl})`；相同 `idempotencyKey` 在有效期内重复提交返回既有回执（旧 `export_task` 唯一索引 + `DuplicateExportTaskException`）；支持立即/延迟/周期任务（周期任务兼容旧 `JXU_CRON_JOB_CFG`/`interface_source.autoFlag/autoType/autoNDays/autoTime`/`QuartzManager` 语义） |
| 认领与租约 | 工作节点 `claim(maxCount, concurrencySlots)`；任务执行期间必须续租心跳（`heartbeat(taskId, instanceId)`）；超过租约未心跳则回收为可重试/失败（兼容旧 `DcmDisClusterListener` 65s 判宕、`jixu.export.callback-timeout-seconds=600`、导出认领后等待回调）；认领需保证多节点不重复执行（重型）或同进程唯一占位（轻量，旧 `runningSet`/`AdapterUniqueRun`） |
| 完成/失败/重试/取消 | `complete(receipt)`、`fail(receipt, error)`、`retry`（按策略 `maxRetry/backoff`，旧 3 次/500ms 与 `failedRetryTimes`）、`cancel(taskId)`（置 `CANCELLING`，向执行节点传递协作取消信号，旧 `stopJob` 写 `MTP`/`ExportCancel`）、终态 CAS 不可覆盖 |
| 并发与隔离 | 全局并发/按 `concurrencyKey`（单用户 `perUserConcurrency=2`、任务组 `classGrp`、拆分并行）限额；任务类型/作用域隔离线程池或队列（`TASK_SCOPE`、异步导出、外部批处理不得与交互查询共享池）；优先级调度（任务组 `jobPlanPri`/明细 `orderNum`、`forced` 强化）；背压：队列满时拒绝并返回明确错误，禁止无界排队（旧 `CallerRunsPolicy`/大队列的取舍在契约中显式配置） |
| 状态查询与恢复 | `query(taskId/instanceId)` 返回 3.4 `AsyncReceipt`；启动恢复语义：旧实现会把 `UNR/RUN` 一律置 `EXP`，新契约要求按租约过期判定回收（`PENDING` 保留可执行，租约过期 `RUNNING` 置可重试/TIMEOUT），禁止重启无差别清空任务状态 |
| 拆分与集群托管 | 支持父任务 fan-out 子任务（`batchSplit` 拆分下游任务、子适配器 `dependency`）、子任务状态汇总至父任务回执；集群单活/托管（旧 `DCMonitor` 托管选举）在重型模式下由队列 SPI 提供选主/租约，轻量模式单进程默认托管 |
| 双模实现 | **轻量模式**：数据库任务表 + 定时扫描调度器 + 本地线程池（复用/替代 `export_task`、`jobs_dis_*` 模式）；**重型模式**：分布式队列/调度组件实现（由插件提供），对外语义与轻量模式一致（可替换性验收必须通过同一套契约测试） |

#### 4.4.3 轻重模式切换配置契约

| 配置键 | 取值/默认 | 说明与约束 |
|---|---|---|
| `jxdatamid.infra.mode` | `light`（默认）\|`heavy` | 全局缺省模式；每个子能力可单独覆盖；启动时校验所选实现插件可用性，否则启动失败并给出明确缺失项 |
| `jxdatamid.infra.cache.provider` | `local` \| `distributed`（或插件名） | 覆盖 4.4.1 实现；`light` 下只能 `local`，`heavy` 下默认 `distributed`，也允许 `heavy`+`local` 但需记录告警（多实例下缓存不共享会不一致） |
| `jxdatamid.infra.cache.namespace.<name>.ttl` / `.maxEntries` / `.version` | 按命名空间配置 | 例如 `midApiCache.ttl`、`midApiCache.maxEntries`、`treeNodeListCache.ttl`；`version` 用于升级失效 |
| `jxdatamid.infra.cache.fallback` | `local`（默认）\|`none` | 重型缓存不可用时的降级策略；`none` 表示直通计算（在线查询仍必须可用） |
| `jxdatamid.infra.queue.provider` | `db-local` \| `distributed`（或插件名） | `light` 只能 `db-local`；`heavy` 默认 `distributed` |
| `jxdatamid.infra.queue.workers` / `.queues.<type>.concurrency` / `.globalConcurrency` / `.perKeyConcurrency` | 例如导出 `global=5, perUser=2`；`TASK_SCOPE` 独立配额 | 对应旧 `jixu.export.*`、`batchSplit.*`、`batch.properties.*` 的收口；队列实现必须支持按类型隔离配额 |
| `jxdatamid.infra.queue.pollIntervalMs` / `.leaseTimeoutMs` / `.heartbeatIntervalMs` / `.maxRetry` / `.retryBackoffMs` | 例如轮询 5000ms、租约 600000ms（导出回调）/65000ms（集群心跳）、重试 3 次、退避 500ms | 对应旧调度周期/超时/重试全部显式配置，不再散落业务代码 |
| `jxdatamid.infra.queue.cleanupCron` / `.retentionDays` / `.cleanupBatchSize` | 默认 `0 0 2 * * ?` / `30` / `1000` | 异步任务清理策略 |
| `jxdatamid.infra.lock.provider` | `local` \| `distributed` | 对应旧 `ApiCtrlLockService` 与 `AdapterUniqueRun`/`runningSet`；`heavy` 下必须 `distributed` 才能保证多节点去重/缓存加载互斥 |
| `jxdatamid.infra.plugin.dir` / `.isolation` / `.failFast` | 外部插件目录；隔离假；核心插件缺失时快速失败 | 见第 5 章 |
| 切换规则 | — | ①切换必须停机或先“排空（drain）”队列与进行中的 `TASK_SCOPE` 任务，禁止混合模式并发读写同一任务表/缓存命名空间；②配置文件需通过启动校验（非法组合阻止启动）；③同一部署中轻/重模式只允许按子能力（cache/queue/lock）独立选择，语义与错误码保持一致；④监控指标采用统一命名（与实现无关）并导出模式标签。 |

---

## 5. 插件发现、类加载隔离与冲突治理规范

### 5.1 双源发现规则

| 项 | 内置插件（Builtin） | 外部目录 JAR 插件（External） |
|---|---|---|
| 位置 | 内核/装配包 classpath 内（`jxdatamid-plugins-builtin`） | 配置目录 `jxdatamid.infra.plugin.dir`（默认如 `./plugins`），只允许该白名单目录下 `*.jar` |
| 描述文件 | 打包内 `META-INF/jxdatamid-plugin.json`（或内核编译期注册表；以结构化 `PluginDescriptor` 为准） | 同一描述文件必须存在于 JAR 根 `META-INF/jxdatamid-plugin.json` |
| 扫描时机与顺序 | 启动早期扫描并注册；内置核心插件（基础方言、流水线核心、轻量缓存/队列、SPI 自检）为必需集合 | 启动时扫描目录，按 JAR 文件名字典序载入；支持禁用列表与启用开关；不做热替换（Phase 1 明确启动级生命周期；未来热加载另立契约） |
| 校验 | 描述文件必填字段/版本/入口类可加载性；内置插件同样必须通过 SPI 纯净度检查（禁止直接依赖框架内部类） | 在一致校验之外增加：JAR 完整性 `checksum` 校验、描述文件 schema 校验、禁用依赖扫描（不得包含 Spring/MyBatis/Dubbo/Redis/Ehcache/Hazelcast/Quartz 等重型框架与 JDBC 驱动，除非该插件本身被允许打包驱动并由隔离加载）、禁止引用老包 `com.jixu.*`/`com.joyintech.*`（除 ACL 适配插件白名单外） |
| 发现结果 | 合并为 `PluginRegistry`；每项记录 `sourceType`、`artifactLocation`、`checksum`、`validationStatus`、`disabledReason` | 同左；对外暴露诊断清单（已加载/被拒绝/冲突） |

### 5.2 类加载隔离策略

| 规则 | 契约 |
|---|---|
| 共享类集合 | `jxdatamid-spi` 全部包 + 内核公开的扩展点/模型（如 `ExecutionContext`/`TabularResult`/错误码枚举）由内核父类加载器唯一加载，插件与内核必须使用同一份类（避免 `ClassCastException`/`NoClassDefFoundError`） |
| 私有依赖隔离 | 每个插件一个独立类加载器（或显式声明的插件组共享类加载器）；插件私有依赖库采用 child-first 优先装载（父类加载器仅兜底 JDK 与共享 SPI），防止插件间的 fastjson/jackson/驱动版本冲突；禁止内核暴露内部实现包给插件 |
| 跨插件引用禁止 | 插件只允许通过 SPI 接口/内核注册表协作；禁止直接 `import` 其他插件类（类加载器本身也会阻断带插件隔离包的引用）；共享通用工具若需复用须升格为 SPI/内核公开 API |
| 线程上下文类加载器 | 调用 SPI 前内核设置插件类加载器为 TCCL，调用结束恢复；插件内部创建的线程必须继承/清理 TCCL；禁止插件泄漏类加载器导致不可卸载 |
| 资源与安全 | 禁止插件调用 `Class.forName` 加载已禁用框架类（安全/字节码检查兜底）；脚本类插件（如旧 `CalFuncExeScript` 的 JavaScript 执行）必须声明为高风险能力并在沙箱/超时下运行，默认禁用外部插件形式 |
| 隔离验证 | 集成测试必须覆盖：两个外部插件携带冲突版本依赖（如不同版本 JSON 库）仍可各自运行；插件卸载后其类加载器可回收（Phase 1 至少保证隔离与不泄漏引用） |

### 5.3 唯一标识冲突阻断机制

| 冲突场景 | 处理规则（阻断优先，不做静默覆盖） |
|---|---|
| 同一 `pluginId` 多版本/多来源 | 内置插件与外部插件同 `pluginId`：拒绝加载外部插件并记录冲突（内置优先，不允许外部覆盖内置核心插件）；两个外部 JAR 同 `pluginId`：启动失败并输出双方路径与版本（fail-fast），除非配置明确禁用其一；同一 `pluginId` 仅在单个 JAR 内视为一次注册 |
| 同一能力唯一键冲突 | 同 `pluginKind` 下能力键必须唯一：方言 code（如 `mysql`）、Reader 格式 code（`csv`/`db` 等）、Sink 目标类型、模型执行器类型、缓存/队列 provider 名称、Transform 的 `type+functionName`；冲突时阻断后注册的插件并输出冲突报告。特别针对旧 `DataInterfaceService` 以“简单类名”为 key 的隐患（不同包同名类会静默覆盖）：新注册键强制为 `pluginId:functionType:functionName`，禁止仅用简单类名注册 |
| 插件依赖版本冲突 | `requires` 不满足或范围互相矛盾 → 该插件校验失败（不参与运行）；核心插件启动失败则整体启动失败（`failFast` 可配置但生产默认开启） |
| 配置/扩展点冲突 | 同命名空间缓存配置、同队列类型处理器、同任务钩子名冲突阻断；插件试图写入内核保留命名空间（`midApiCache` 等）视为配置错误 |
| 冲突报告 | 启动诊断日志/健康检查端点必须输出冲突项（id、来源、版本、能力键、失败原因）及最终生效清单，便于运维排障 |

### 5.4 生命周期规范

| 阶段 | 动作与准入条件 | 失败处理 |
|---|---|---|
| `DISCOVERED` | 扫描内置/外部 JAR，读取 `PluginDescriptor` | 描述文件缺失/超限 JAR 直接标记被拒绝（不中断内核） |
| `VALIDATED` | 字段完整性、`spiVersion` 兼容性、依赖 `requires` 满足、禁用依赖/术语检查、`checksum` 校验、唯一标识/能力键冲突检查 | 校验失败拒绝注册并记录原因；配置为 `failFast` 的核心插件失败导致启动失败 |
| `LOADED` | 创建隔离类加载器、实例化入口类、校验实现类型 | 加载异常记录并隔离失败插件，不影响其他插件 |
| `REGISTERED` | 将能力注册到 SPI 注册表（方言表/Reader表/Transform表/模型执行器表/缓存/队列 provider 表） | 注册冲突回滚该插件已注册能力 |
| `INITIALIZED` / `ACTIVE` | 依次调用 `onInit(kernelContext)` → `onStart()`；对外可用；暴露健康检查 `health()` | 启动失败回滚注册并标记 `FAILED`；核心插件失败按 `failFast` 处理；单个非核心插件失败不拖垮内核（其余继续，健康端点报告） |
| `STOPPING` | 应用关闭时停止接收新任务、等待/中断进行中任务（协作取消）、释放连接/线程/临时资源 | 超时强制终止并记录 |
| `DESTROYED` | 从注册表移除能力、清理类加载器引用 | 失败仅记录日志 |
| 升级与配置 | 插件版本升级视为“新插件替换旧插件”：需重启装配，启动校验通过后旧版本不再加载；配置变更通过 JSON Schema 校验；禁止运行期删除正在执行任务的插件 |

---

## 6. 契约冻结验收清单

### 6.1 Phase 1 编码前必须满足的核验项

| # | 核验项 | 验收标准/证据要求 |
|---|---|---|
| C1 | SPI 纯净度 | `jxdatamid-spi` 字节码/源码扫描：禁用框架依赖=0、`com.jixu.*`/`com.joyintech.*`=0、业务术语命中=0、`java.sql` 未出现在 SPI 接口签名；依赖树仅 JDK+SLF4J API；构建期 Maven Enforcer/ArchUnit/术语门禁均接入且脚本可复跑 |
| C2 | 依赖拓扑 | 生成并核对模块依赖图与本文 1.3 禁止矩阵完全一致；业务域仅依赖 kernel-api 端口；`fin`/`ycbatch` 仅由 ACL 插件调用；旧系统包不被新模块编译依赖 |
| C3 | 老包映射全覆盖 | 第 2 章两张映射表覆盖 `jxdatamid` 的 `datamodel/bld/api/dcm/batchSplitJob/dao/chdao/InvestVaneCommon/export` 与 `adapter` 的 `reader/func/writer/dbexe/control/model/msg/service` 每个子包，每项有明确归属与处置（保留/替换/剥离/待人工确认）；`InvestVaneCommon` 业务类清单逐类签字确认剥离，内核不引用 |
| C4 | 字段覆盖度（无遗漏字段） | 逐一核对旧表/旧 DTO 字段全部落入 3.1–3.4：`jxd_datamodel_datasource`、`jxd_datamodel_single/field/readInfo/writeInfo`、`jxd_singlemodel_params`、`jxd_datamodel_dubbo`、`jxd_dmdubbo_field`、`jxd_dubmodel_params`、`jxd_model_index_map`、`CJC_VIEW.APP_PARAMS` 的 `ApiManageDto2`、`PyParamsDto`、`PyParams`、`PyResultData`、`export_task`/`ExportTaskDto`、`jxd_interfacelog`、`jobs_dis_*`/`JobPlanParams`、`InterfaceSource`/`ExpInterfaceSourceDto`/`InterfaceColConfig`/`InterfaceMsgColMap`、`SQLMsgTemplate`、`DataCounter`/`DataReadResult`、`ParamListDto`/`SqlParamDto`/`FieldListDto`/`WriteDataDto`/`SqlListDto`；每个字段有明确“新字段或显式废弃声明”，禁止无说明丢失字段 |
| C5 | 状态机闭环 | 旧三套状态枚举（`JobStatusEnum`、`ExportTaskStatusEnum`、`JobsType`/`AdapterRunStatus`）逐值映射无遗漏；所有迁移有触发条件；终态不可回退；`MTP`/`CANCELLING`/超时重试路径有契约用例 |
| C6 | 四大 SPI 契约评审通过 | 4.1–4.4 的职责/入参出参/异常/幂等约束经架构、业务域、DBA/运维联合评审签字；特别是 ClickHouse `_sign`/折叠语义、拉链表 `zipFields`、`mergeKeyNullEnable`/`mergeKey`/`IS_MODIFY`/`tmpCheckFlag` 逐条确认 |
| C7 | 整任务逃生舱可验证 | 给出 `TASK_SCOPE` 声明校验、三种策略选择规则、`BATCH`/`TASK` 聚合范围语义开关、资源配额、检查点提交与取消清理的测试场景；确认旧 `group` 行为默认兼容模式可保真 |
| C8 | 双模基础设施切换可验证 | 轻/重模式配置契约校验器、同契约测试套件在 `light` 与 `heavy` 两种实现下结果一致；缓存降级与队列租约恢复用例通过；旧 `hazelcast/ehcache/Redis` 配置与代码依赖全部有迁移映射，不把旧实现泄漏进 SPI |
| C9 | 插件发现/隔离/冲突治理 | 双源发现测试：内置+外部 JAR 同时存在、插件禁用依赖被拒绝、重复 `pluginId` 阻断、能力唯一键冲突阻断、插件私有依赖版本冲突仍可共存、卸载后类加载器可回收（或至少引用清理） |
| C10 | 安全边界冻结 | SQL 安全校验规则覆盖 `select/insert/update/delete/alter/drop/optimize/create/truncate` 与注释/堆叠/拼接注入；`${}` 仅受信任字面量；表白名单；凭据不落日志/明文；禁止信任前端 `curUser`；旧 `.do` 外 API 的鉴权缺口不在新体系复现 |
| C11 | 待人工补充项登记 | 以下项有明确责任人/截止时间与降级方案：①Python `query_model_data`/`query_ind_libs`/`query_ind_class`/`run_api_report` SQL 渲染与 `sqlFields[]` 解析实现 `[待人工补充：未扫描到源码]`；②`fxjx_batch` 3.x 私有制品与 `SYS_BATCH_*` DDL（审计 #2）；③GBase/DB2/Oracle 存量需求确认（方言插件范围）；（4）旧 `InvestVaneCommon` 业务关系确认 |

### 6.2 真实样本契约覆盖度校验

> 以下 4 个样本均取自工作区真实代码，不做猜测；每个样本逐项对照契约章节，证明字段/语义无遗漏。

**样本 1：真实 SQL 单元模型（`DataSourceServiceImpl` + `DataSourceMapper.xml`）**

| 校验点 | 源码事实 | 契约覆盖位置 |
|---|---|---|
| 模型标识与分类 | `saveSingleModel` 强制 `dataModelCode.replace("-","_")+"_md"`；复合模型 `_cmd`；`JXD_DATAMODEL_SINGLE` 字段 `MODEL_CODE/CLASS_INFO_ID/MODEL_NAME/IND_LEVEL/MODEL_DESC/MODEL_TYPE/READ_DB_TYPE/WRITE_DB_TYPE/IS_APPEND(+审计字段)` | `ModelDefinition`（2.1 映射 + 3.2/4.2 模型类型）；模型编码规则与 `IS_APPEND→supportAppendCriteria` 明确；审计字段归元数据存储插件，不进执行上下文 |
| 字段/读出/写入/参数 | `JXD_DATAMODEL_FIELD`（`FIELD_KEY/FIELD_ALIAS/FIELD_LABEL/FIELD_TYPE/FIELD_DESC/FIELD_HIDE/BACK_FUNC`）；`JXD_DATAMODEL_READINFO`（`DATASOURCE_ID/DBTYPE/SQL`）；`JXD_DATAMODEL_WRITEINFO`（`TABLE_DICT` JSON：`SqlListDto{table,keys[],operation[],upsert/insert/update/delete}`+`ListSqlDto{sql_list[]}`）；`JXD_SINGLEMODEL_PARAMS`（`PARAM_DESC/PARAM_TYPE/PARAM/CRITERIA_LEFT/CALC_METHOD/DEFAULT_VALUE/MUST_NOT_EMPTY`） | 3.3 `ColumnMeta` 覆盖字段表；4.2 `WritePlan` 覆盖写入字典；4.2 条件拼接覆盖参数表全部字段；`supportAppendCriteria` 触发 `mdParamList→appParamList` |
| SQL 占位与动态投影 | `DateSourceAbstract` 探测时 `{param}`→`null` + `sql + " limit 1"` + `SqlInjectionUtil`；`DataSourceServiceImpl.getDetialModel` 在 `from` 前插入 `sqlFields[ ]`、下标 6 插入 `sqlFields[ `；不含 `sqlFields` 才注入 | 4.2 “`{param}` 命名占位符”“`sqlFields[a,b]`/`sqlFields[*]` 动态投影占位符”“元数据探测”条款；并明确修正 `insert(6)` 偏见/方言 `limit 1` 问题 |
| 执行入参 | `getModelResult`：移除空串参数；`sql_` 前缀参数剥离前缀合并；默认 `limit=10`；`resDisEable` 分支直连节点 `/robot_tool/query_model_data` 或 Feign `pyClient.queryModelData` | 3.2 `sqlParams/params/maxRows` 字段；4.2 SQL 参数命名空间与执行适配器；`serverEndpointOverride`/节点配置替代 Eureka 发现 |
| 复合嵌套模型 | `runComplexModel`：读 `jxd_datamodel_dubbo`、`jxd_dmdubbo_field`（`SINGLE_MODEL_CODE` 去重）、`jxd_dubmodel_params`、`jxd_model_index_map.INDEX_TEXT` 解析 `List<AppJoinKeyNew{indexInfo,indexInfo2,appJoinKey,appJoinKey2,joinType}>`；`getDetialModel` 支持 `mode_codes` 列表逐个组装并注入 `appParamList`；`model_to_ind_funcs` 刷新 Python 元数据 | 4.2 “嵌套模型调用（复合模型）”条款：`CompositeModelDefinition`、Join 关系、循环检测、参数集、刷新钩子 |
| 覆盖结论 | 字段 100% 有归属：模型基本/字段/读/写/参数/嵌套/刷新/缓存（`data_source_cache`）全部对应 3、4.1、4.2、4.4 章节；旧实现缺陷（GBASE 无连接类、Oracle/DB2 元数据返回 null、固定下标注入）在契约中有显式修正/待确认项 | **通过** |

**样本 2：真实 Python 调用（`/apiManage/getPyResult` → `ApiCtrlService` → `ApiManageServiceImpl` → `PyClient`）**

| 校验点 | 源码事实 | 契约覆盖位置 |
|---|---|---|
| 入口与策略参数 | `ApiManageController.getPyResult` 调 `ApiCtrlService.getPyResult`；读 `sysParamsDao.findBySysId("TICM-ZT")` 的三个参数 `API_CACHE_FLAG`（`ON` 开缓存）、`API_CACHE_NEXT_PAGES`（预取页数）、`API_CACHE_FORBID`（逗号白名单） | 3.2 `cacheFlag/nextPages/cacheForbid`；4.4.1 缓存策略命名空间 `midApiCache`；4.2 在线 Python 模型“缓存策略”|
| 缓存与并发控制 | 黑名单/未开缓存 → `getPyResultFinal`；否则按 `PyParamsDto.cacheKey()`（fastjson 序列化排除 `curUser/token`）等待 `ApiCtrlLockService.checkGetKey`（100ms 轮询，1000s 上限）；调 `apiManageService.getPyResult`（`@Cacheable(value="midApiCache", key="#pyDto.cacheKey()", unless=result null or !status)`）；`startrow>0` 时对后续 `nextCachePage` 页调用 `@Async ApiAsycService.getPyResult`（加 `startrow+roundNum` 并竞争同锁） | 4.4.1 锁/缓存降级/防击穿；4.4.2 异步预取任务；4.2 缓存条件与预取语义；并明确把单进程 `HashSet` 锁升级为双模锁 |
| 参数组装 | `genPyResultJson`：`resource` 非空时按 `appName` 查 `CJC_VIEW.APP_PARAMS`（解析 `ApiManageDto2`），`rownum!=0` 时把 `startrow/rownum` 注入 `param` 的 `page/length`；校验 `appFields/appGroupList/sortByList` 非空（`API_1201/1202/1203`）；回填指标维度 `dateDim/labelType/labelDateFormat/labelNumberFormat1/2/labelDictionary/indParams`；`addSortFields`/`addMonitorFields`/`genParamsMapForClass`（算法库虚拟库 `default_ind_lib`）；`reSetDataHierarchy` 注入 `dataHierarchy`；直连中台分支移除 `condition/asset_tree/port_tree/showPortTree/showAssetTree/showPort/returnDetail/showGroupField/filters`；`apiCallType=CST_RPT` 走自定义报告 | 3.2 `ExecutionContext` 的 `params/selectedFields/orderBy/filters/monitorList/expressionCols/dataHierarchy/apiCallType/appType`；3.3 结果列元数据；4.2 受控参数编排 ①–⑩ 条 |
| 远程调用与错误 | `appType=="PYTHON"` → `pyClient.queryIndClass`（`/robot_tool/query_ind_class`）或节点直连；否则 `pyClient.queryIndLibs`（`/robot_tool/query_ind_libs`）；`CST_RPT` → `runApiReport`（`/ext_tool/run_api_report`）；`cstFinServers` 直连指定节点；错误码 `API_1300/1301`、`API_1200`、`API_1000~1009`；结果 `PyResultData`（`code/message/status/total/records/root/data/ind_name_list/msg_list/dataCount/customer_fields/group_total`）；失败时对外返回“请求完成，API执行出错！”并剥离 `msg_list` 到日志；记录 `jxd_interfacelog`（`classIfy=API`，读数量、耗时、用户、错误信息） | 4.2 在线 Python 模型“入口与路由/结果与观测”、异常与错误码条款；3.4 `AsyncReceipt` 字段兼容；4.2 统一 `TabularResult` 映射规则 |
| 缓存/元数据刷新 | `ApiAsycService.flushApiCache`（`@CacheEvict(midApiCache, allEntries=true)`）；`DataSourceServiceImpl` 调 `/ext_tool/clear_cache`（`data_source_cache`）；`flushPyDataModel` 调 `/robot_tool/model_to_ind_funcs` | 4.4.1 失效契约；4.2 `ModelLifecycleHook`；4.2 缓存策略 |
| 覆盖结论 | 请求、策略、缓存键、锁、预取、参数编排、路由分支、错误码、日志字段、结果字段全部对应到 3.2/3.3/3.4/4.2/4.4；无遗漏字段；同步导出格式化（金额单位换算）已明确剥离到业务/展示层 | **通过** |

**样本 3：普通流式 adapter 任务（数据库源 → 校验/增强/过滤 → 数据库幂等写入）**

| 校验点 | 源码事实 | 契约覆盖位置 |
|---|---|---|
| 任务定义 | `InterfaceSource` 含 `sourceID/sourceType/channelType/channelAccount/channelPWD/dbSQL/dbSource/filepath/fileName/fileMultiFlag/targeDBTable/targetDbSource/batchExeFlag/msg/dependency/depNoDataGoFlag/backupFlag/backupPath/afterCallClass/customBeforeExecute/customAfterExecute/okCheckFlag/okChars/okWaitTime/trcTargetTbFlag/orderNum/projectGroup` 等；`InterfaceColConfig` 定义 `colType/colname/colNO/funcClass/funcParams/filterFuncClass/filterFieldValue`；`InterfaceMsgColMap` 定义 `msgCol→colname` | 3.2 `ExecutionContext` + 4.3 `TaskDefinition`（2.2 `model/*` 映射条款要求全字段入表）；3.1 插件配置模型 |
| 分块读取 | `ReadDBMySQL` 继承 `ReadDBAbstract`：`onePageRecords=10000`、`fetchSize=10000`、`TYPE_FORWARD_ONLY/CONCUR_READ_ONLY`；`fetchSqlParams` 解析 `:param/{param}/${param}` 并绑定 `PreparedStatement`（参数来自 `paramsType/paramsCycleType/paramsOut` 插件）；取数前查总量与周期最大值，取完校验总量/最大值一致；`acceptFailedNum=3`、失败重试间隔 1s；`createPeriodSQL`（旧 MySQL `where limit ?,?` 缺陷被契约修正） | 4.3.1 源端读取 SPI（分块、参数、一致性校验、重试）；4.1 只读分页防爆查询；4.2 占位符规则 |
| 变换链 | `InterfaceAssembleMsg.genMsg`：base 列抽取（`colNO/colStartNO/colEndNO/trim/编码`）→ `ValidateDate/ValidateNumber/ValidateInteger` 校验失败置任务失败；`InterfaceFieldsService.genAdvanceMsg` 按行调用 `CalFuncRound`/`CalFuncNextBusinessDate`/`CalFuncADivideB` 等 `advanceType`（`[列名]` 引用本行前序列值）与过滤 `FilterEqual`/`FilterGreaterThan` 等；`global` 写全局变量；`params` 在 SQL 执行前求值，支持数组/List 行转列；过滤计数 `totalfilternum` 用于 `_TMP` 行数对账；`filter` 的 `cfgGlobalMap` 在任务结束后 `cleanFilterCache` | 4.3.2 变换链顺序、流式分类表（validate/advance/filter/global/params）、参数解析器契约、`cleanFilterCache` 释放规则 |
| 幂等写入 | `DataServiceCenter` 先读数据分批写 `<target>_TMP`，再 `mergeTmp2Target`：校验 `_TMP` 行数=`totalRecords-totalfilternum`；存在 `mergeDelKey` 先删（`exeMergerDeleteData`）；`ExeMySQLScripts.exeMergerData` 按 `mergeKey/mergeKeyNullEnable` 更新（`IFNULL` 保留旧值、`IS_MODIFY='N'` 跳过更新）再 `insert ... where not exists`；`batchExeFlag` 批量执行每 10000 条一批；行数不一致回滚；成功后 `saveMaxCycleRmRunFlag` 提交周期最大值、删除 `AdapterUniqueRun`；失败不推进水位；`dependency/depNoDataGoFlag` 执行子适配器链、失败标记父失败；`afterCallClass` 成功后异步回调；`backupFlag` 移动源文件 | 4.3.3 目标幂等写入 SPI（暂存表、对账、merge/delete/IS_MODIFY、事务、检查点、子任务/回调/文件后置动作）；3.4 回执字段 |
| 覆盖结论 | 流式任务所有能力均落在 `STREAMING` 契约，无需逃生舱；`InterfaceSource`/`InterfaceColConfig`/`InterfaceMsgColMap`/`SQLMsgTemplate`/`DataCounter` 字段均被 `TaskDefinition`+`ExecutionContext`+`AsyncReceipt` 覆盖 | **通过** |

**样本 4：复杂聚合 adapter 任务（分组全量聚合 + 组内函数，必要时拉链表/多文件跨文件聚合）**

| 校验点 | 源码事实 | 契约覆盖位置 |
|---|---|---|
| 分组插件 | `GroupBasic`（`groupType=4`）：`funcParams.split("\\|")[1]` 为分组键（`,` 分隔），遍历**整个 `sourceHMList`** 按 key 累积组，逐列生成组行并保留分组键列；`GroupSum/GroupAverage/GroupFirst/GroupLast/GroupMax/GroupMin/GroupSumBigDecimal`（`groupAdvanceType=5`）实现 `groupCal(key, groupRows)`；`InterfaceFieldsService.genAdvanceMsg` 在遇到分组配置后收集连续 `groupAdvanceType` 作为 `groupCfgList`，其余后续列进入 `unGroupCfgList` 并在分组结果上递归执行 | 4.3.2 分组/分组增强分类为 `BATCH_FULL`/`TASK_FULL`；4.3.4 逃生舱 `scopeReasons=FULL_AGGREGATION`、`aggregationScope=BATCH/TASK`、`associative` 判定（`First/Last` 禁止下推与无序并行） |
| 聚合范围语义 | `DataServiceCenter.importData` 每轮读取一个批次（默认 `onePageRecords=10000`，或调用方一次性传入 `sourceDataList` / 小文件整块读完），随后调用 `genMsg`；即旧实现的分组窗口=`单次读取批次`；分块大于窗口或跨文件时旧实现会分别聚合（多文件按 `allDataReadyFlag` 循环，每文件独立处理），不是全局聚合 | 4.3.4 明确 `aggregationScope`：`BATCH`（兼容旧块内语义，迁移默认）与 `TASK`（整任务语义，需业务确认后启用）；多文件跨文件聚合声明为 `CROSS_FILE` 逃生舱场景；分块大小不得隐式改变聚合结果（显式声明 + 契约测试） |
| 跨块/跨任务状态 | `paramsCycleType=12`（`ParamsFetchLastMaxData`）跨轮次读取/提交 `InterfaceParamsLastMax`；`globalType=6` 顺序可变全局变量；`zipFields` 拉链表整任务合并；`filter` 缓存跨块复用 | 4.3.2 分类表中 `CHECKPOINT_INIT/COMMIT`、`ROW_ORDERED + TASK_STATE`、`TASK_STATEFUL`；4.3.4 检查点恢复、有序单遍、溢写与清理要求 |
| 执行策略要求 | 旧实现在内存中直接对 `sourceHMList` 分组，无内存上限与溢写；分块读取时若需全局聚合只能人工把页大小设大，存在 OOM/语义偏差风险 | 4.3.4 提供三种策略：原生整任务插件、有界物化（内存预算+溢写目录+超限不 OOM）、下推（限 `associative=true` 且方言支持）；资源配额独立线程池/连接限额；进度/心跳/取消/终态回执；失败不暴露半成品 |
| 覆盖结论 | 分组/分组增强/全局变量/检查点/拉链表/跨文件全部被逃生舱契约覆盖；同时给出 `BATCH` 兼容模式保证迁移旧任务结果可保真；`First/Last` 顺序与旧行为一致 | **通过** |

### 6.3 冻结结论

本契约文档在以下方面达到“可进入 Phase 1 编码”的标准：`jxdatamid-spi` 边界、统一数据模型、四大 SPI 能力/入参出参/异常/幂等约束、ETL 流式与整任务逃生舱、轻重双模切换、插件双源发现与隔离冲突治理、验收清单与 4 个真实源码样本覆盖校验。遗留待人工补充项（Python 侧 SQL 渲染与 `sqlFields[]` 语义、`fxjx_batch` 3.x 制品、GBase/DB2/Oracle 存量需求、`InvestVaneCommon` 业务归属确认）已在 C11 显式登记，在对应事项确认前不得在 Phase 1 对这些能力做隐式假设或默认实现。
