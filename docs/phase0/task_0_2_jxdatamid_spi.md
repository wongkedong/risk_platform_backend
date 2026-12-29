# TASK-0.2：`jxdatamid` 微内核边界与 SPI 契约冻结

- **前置依赖**：已生成 `docs/phase0/01_audit_and_decommission.md`（可与 TASK-0.3 并行）
- **目标产物**：`docs/phase0/02_jxdatamid_spi_contract.md`

---

请先阅读 `docs/phase0/01_audit_and_decommission.md`，然后执行【TASK-0.2：`jxdatamid` 微内核边界与 SPI 契约冻结】，输出文档至 `docs/phase0/02_jxdatamid_spi_contract.md`（本阶段只输出契约规范文档，不要生成实现代码）。

请深度阅读以下源码，确保抽象出的契约能 100% 覆盖老系统真实场景，无遗漏字段：
1. `jxdatamid` 的 `datamodel`（含 `dbconn`、`design`、`dto`、`service`）、`bld`（`dbsql`、`service`）、`datamid/api`、`dcm`、`batchSplitJob`、`dao/{mysql,pg}`、`chdao`、`InvestVaneCommon` 中真正属于中台底层的逻辑。
2. `adapter` 的 `reader`（`filetsf`、`mail` 等）、`func`（`advance`、`filter`、`global`、`group`、`params`、`validate`）、`writer`、`dbexe`、`control`、`model`、`msg`。

请重点核查并解决以下容易遗漏的源码细节：
- 老 `bld` 与 `datamodel` 的 SQL 单元模型支持哪些动态参数语法、占位符、条件拼接或嵌套模型调用？
- 老 `adapter` 中哪些 `func` 可以按行流式处理，哪些（如 `group`、`advance`）必须全量或跨文件聚合？需要为后者设计怎样的“整任务逃生舱”契约？
- `InvestVaneCommon` 中哪些代码混入了具体投资风控业务逻辑，必须剥离回业务域而不是留在 `jxdatamid`？

输出文档必须包含以下章节：

## 1. 微内核定位与架构红线
- 明确 `jxdatamid-spi` 零金融业务术语、零重型框架依赖（Spring/MyBatis/Dubbo/Redis/Ehcache/Hazelcast）的红线与构建期依赖拦截规则。
- 给出新后端模块的单向依赖拓扑与禁止依赖矩阵。

## 2. 老包到新 SPI 的精确映射与剥离清单
- 表格说明：`jxdatamid` 与 `adapter` 的每个核心包分别映射到哪个新 SPI/内核能力，以及从 `InvestVaneCommon` 中剥离出去的业务类清单。

## 3. 统一核心数据模型规范（无代码，用字段规格表描述）
- 规范定义：插件元信息、统一执行上下文（覆盖老系统真实用到的日期、批次、租户、动态参数等全部字段）、统一带列元数据的二维结果集、统一任务状态机枚举与异步回执结构。

## 4. 四大核心 SPI 契约规范（用职责、方法能力、入参出参、异常与幂等约束描述）
- **4.1 多数据源与方言 SPI**：连接管理、连通性测试、只读分页防爆查询、多库批量写入。
- **4.2 统一模型执行 SPI**：统一收口 SQL 单元模型、在线 Python 模型、异步重算模型、外部批处理。
- **4.3 ETL 插件流水线 SPI**：源端读取（分块流式）、校验过滤加工链、目标幂等写入，以及针对全局聚合任务的整任务逃生舱契约。
- **4.4 轻重双模基础设施 SPI**：结果缓存抽象（轻量本地缓存 vs 重型分布式缓存）与任务队列分发抽象（轻量数据库任务表 + 本地线程池 vs 重型分布式队列）的切换配置契约。

## 5. 插件发现、类加载隔离与冲突治理规范
- 定义内置插件与外部目录 JAR 插件的双源发现规则、类加载隔离策略、唯一标识冲突阻断机制与生命周期规范。

## 6. 契约冻结验收清单
- 列出进入 Phase 1 编码前必须满足的核验项，并用源码中真实存在的 1 个 SQL 模型、1 个 Python 调用和 2 个典型 `adapter` 任务（1 个普通流式、1 个复杂聚合）做契约覆盖度校验。