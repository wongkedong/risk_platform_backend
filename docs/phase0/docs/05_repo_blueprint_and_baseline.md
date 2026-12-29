# TASK-0.5：工程骨架规范与新老对账验收基线

> 执行阶段：Phase 0 最终收口（只读分析 + 契约基线，未修改任何老系统源码/配置/脚本，未生成任何实现代码）
> 前置输入：`docs/phase0/01_audit_and_decommission.md`、`docs/phase0/02_jxdatamid_spi_contract.md`、`docs/phase0/03_acl_fin_ycbatch_contract.md`、`docs/phase0/04_domain_and_data_boundary.md`
> 证据口径：本文所有对象（模块名、任务/模型标识、接口路径、表名、字段、阈值、脚本名）均来自工作区真实源码/配置/种子脚本；未能在工作区确认的生产实例数据统一标注 `[待人工补充：...]`。本文不写实现代码，仅输出规范、目录蓝图、样本锁定与验收基线。
> 效力：本文是 Phase 0 收口文件。若本文与 01～04 存在口径冲突，以本文开头的《勘误清单》及后续统一口径为准；Phase 1 启动前同步回写/挂接勘误链接到 01～04。

---

## 0. Phase 0 勘误清单（01～04 收口结论，供 Phase 1 直接引用）

> 核查范围：01～04 全部章节（术语、模块名、接口命名、业务域划分、任务状态枚举、缓存键规则、依赖方向、数量统计）。以下为**已消解**的冲突/不一致项；结论在本文件中生效。

| 编号 | 冲突/不一致点 | 涉及文档与位置 | 01～04 原文口径 | 统一口径（本文勘误结论） |
|---|---|---|---|---|
| E1 | `limit_manage` 模块数量不一致 | 01 §2 标题“共 42 个子目录、611 个 Java 文件”；04 §1.2/附录 | 01 摘要写“42 个子目录”；04 实测 43 个 `api/` 子目录且声明 01 笔误 | 以实测 **43 个 `api/` 子目录、611 个 Java 文件** 为准（04 1.2 全量 43 行已零遗漏）；01 正文中“42”标记为笔误，不改变 01 任何模块清单内容 |
| E2 | 新后端模块拓扑缺少 ACL/契约/底座/业务域模块 | 02 §1.3 模块依赖拓扑仅列 `jxdatamid-spi/kernel/plugins-builtin/app/infra-light/heavy`；03 全文使用 `jxdatamid-acl`；04 全文使用 `risk-platform-base`/5 大 `domain-*`/契约 | 02 拓扑未包含 `jxdatamid-acl`、`jxdatamid-kernel-api`、`risk-platform-contracts`、`risk-platform-base`、`domain-*`；03 又以“ACL 插件”描述 | 由本文 §2.1 给出**完整**后端 Maven 拓扑：新增 `jxdatamid-kernel-api`（02 所说业务只能依赖的 kernel-api 端口 artifact）、`jxdatamid-acl`（03 防腐层）、`risk-platform-contracts`、`risk-platform-base`、5 个 `domain-*` 模块；02 禁止依赖矩阵同步追加 `ACL` 行（ACL 可依赖 SPI/内核公开端口与老系统白名单，不被业务直接依赖），详见 §2.1 |
| E3 | 统一任务状态枚举不一致（`TaskState`） | 02 §3.4：`PENDING/RUNNING/CANCELLING/SUCCEEDED/FAILED/CANCELLED/TIMEOUT`（`FORCED` 非状态）→ 03 §4.1 又新增 `PENDING_SUBMIT/QUEUED`（称“在 02 3.4 基础上细化”） | 同一状态机存在 7 态 vs 9 态两种视图，且 `PENDING` 与 `PENDING_SUBMIT/QUEUED` 语义重叠 | **统一 `TaskState` 8 态为全系统唯一对外枚举**：`PENDING_SUBMIT`（待提交）→ `QUEUED`（排队中）→ `RUNNING`（执行中）→ `SUCCEEDED`/`FAILED`/`TIMEOUT`/`CANCELLED`（终态）以及 `CANCELLING`（取消中）；02 的 `PENDING` **统一更名为 `QUEUED`**（重型/轻量任务皆适用；需要区分“尚未提交”时使用 `PENDING_SUBMIT`）；`FORCED` 保留为调度属性 `forced=true`，永不作为枚举。02 §3.4 需按 03 §4.1 增补两态及迁移规则 |
| E4 | 缓存 Key/Envelope 字段两套口径 | 02 §4.4.1（`ResultCacheSpi` 命名空间/键、`getOrCompute`），03 §6.3（事件范围字段），04 §4.2（Key 八段式、`CacheEnvelope`） | 03 `CacheEnvelope{cacheKey,namespace,apiName/modelCode,bizDates[],tags[],paramsDigest,createdAt,version}`；04 `CacheEnvelope{cacheKey,namespace,domain,bizDates[],tags[],modelRefs[],paramsDigest,createdAt,ttlSec,sourceVersion,epoch}`；02 未列统一 Key 语法 | 统一采用 04 §4.2 八段式 Key：`{namespaceVersion}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}`；统一 `CacheEnvelope` 为**字段超集**：`cacheKey, namespace, namespaceVersion, tenantId, domain, cacheName, scope, bizDateOrLatest, primaryKey, bizDates[], tags[], modelRefs[]（别名 apiName/modelCode）, paramsDigest, createdAt, ttlSec, sourceVersion（别名 version）, epoch`；旧 02 预置命名空间 `midApiCache/treeNodeListCache/treeNodeTimeSeqCache/exchangeRateData/paramCache/data_source_cache` 作为 `cacheName` 的**兼容别名**登记（`domain=platform-base` 或对应域），不得另起一套 Key 格式 |
| E5 | 响应体/错误码三套口径 | 02 使用旧 `ApiErrEnum`（1000–1301）、`API_12xx`；03 使用符号错误码 `FIN_*`/`BATCH_*`/`MODEL_CYCLE` 与旧 `PyResultData.code="0"` 判成功；04 未定义统一响应；老 `limit_manage` 存在 `code="200"/"300"` 与 `"0"` 并存（如 `RiskFactorCalcController` 返回 `ResponseData`、`StressTestExecuteService` 返回 200/300） | 无统一 `ApiResponse` 与错误码分段；旧码/符号码将直接污染新接口 | 本文 §2.3 冻结统一响应 `ApiResponse<T>` 与 5 位分段错误码（`0` 成功；`1xxxx`~`9xxxx` 分段）；03 的符号码改为**错误码枚举别名**映射到数值段（`FIN_*`→`4xxxx`、`BATCH_*`→`5xxxx`、`MODEL_CYCLE`→`2xxxx`）；旧协议 `"0"`/`"200"`/`"300"`/`PyResultData.code` 仅允许在 ACL 适配器内部转换，新 API 绝不透出 |
| E6 | ACL 接口路径前缀不一致 | 03 §4.3/§4.4：`/acl/tasks/{taskId}/...`、`/acl/ws`；02 §1.3/04 未定义统一版本前缀 | 03 路径缺少 `/api/v1` 前缀，与本文 §2.4 API 版本规范不一致 | 外部统一路径为 **`/api/v1/acl/tasks/{taskId}/...`**（含 `receipt/events/events/stream/cancel` 与 `/api/v1/acl/ws`）；迁移兼容期 Nginx 保留 `/acl/**` → `/api/v1/acl/**` 重写别名（仅过渡，Phase 1 新前端一律用 `/api/v1/acl/**`） |
| E7 | 业务域命名与 02 §2.3 的旧描述性命名不一致 | 02 §2.3 使用“合规监督域、基础配置域、投研/组合业绩与风险业务域”等自然语言；04 §1.1 定版 6 个英文域名 | 两套命名并存，易导致外包/后端模块命名分歧 | 以 04 为唯一域名：`risk-platform-base`、`domain-masterdata`、`domain-monitoring`、`domain-performance`、`domain-stresstest`、`domain-integration`。映射：合规监督（`InvestVaneCommon/cpl/**`）→ `domain-monitoring`；基础配置/投研/组合业绩与风险标签业务域 → `domain-masterdata` + `domain-performance`（按 04 表逐模块归属）；02 §2.3 原描述视为历史别名，不再作为模块名 |
| E8 | `fin` / `ycbatch` / `fxjx_batch` 命名混用 | 03 开头定义：`ycbatch` 为 Java 批处理资产概念（载体 `fxjx_batch` + `fxjx_base` 共享类），`fin` 指 Python 算法（源码 `fin_indicators/`）；02 §4.2/§3.4 交替使用 `ycbatch`/`fxjx_batch`；04 表格写“`ycbatch`/`fxjx_batch` 日终” | 容易把 `ycbatch` 误当独立仓库/模块名 | 统一术语：**`fin`** = Python 算法服务/`fin_indicators` 源码资产（部署服务名 `INDSERVER`）；**`fxjx_batch`** = 可部署 Java 批处理服务（端口 8214、`/sysBatchApi`）；**`ycbatch`** = 批处理核心资产概念（`fxjx_batch` + 共享计算类），只出现在领域/资产语境，不作 Maven module 名或包名；事件名 `YCBATCH/RISK_TRIAL_DAYEND/*` 与 `FXJX_BATCH/RISK_TRIAL_DAYEND/*` 统一为 `eventType=RISK_TRIAL_DAYEND` + `source=YCBATCH|FXJX_BATCH` |
| E9 | 事件/缓存失效矩阵中状态枚举写法混用 | 03 §6.3、04 §4.3 同时出现 `FIN/DWD2TAG/BATCH_SUCCEEDED`、`FIN/EXPORT/BATCH_SUCCEEDED` 等以斜杠拼接事件名与最终状态混写 | 事件名字符串格式未冻结（`SOURCE/NOUN/STATE` vs `eventType+state`） | 冻结事件模型：`eventType` 采用 `UPPER_SNAKE_CASE` 三段以内（如 `DWD2TAG_BATCH`、`RISK_TRIAL_DAYEND_BATCH`、`STRESS_TEST_BATCH`、`EXPORT_BATCH`、`ETL_PLUGIN_LOAD`、`MASTERDATA_CLASS_CHANGED`）；`source` 枚举 `FIN|YCBATCH|FXJX_BATCH|ADAPTER|JXDATAMID|LIMIT_MANAGE|PLATFORM`；状态放字段 `state=SUCCEEDED|FAILED|TIMED_OUT|CANCELLED|PARTIAL`。03/04 中斜杠写法为缩写，Phase 1 代码/文档统一按本表展开（勘误表作为映射表） |
| E10 | 任务状态机出现 `TIMED_OUT` 与 `TIMEOUT` 两种拼写 | 03 §6.3 事件状态写 `TIMED_OUT`；02/03/04 任务状态写 `TIMEOUT` | 同义不同名 | 任务状态统一 `TIMEOUT`；事件状态字段统一 `TIMED_OUT`（也可为 `FAILED`/`CANCELLED`/`PARTIAL`/`SUCCEEDED`），映射规则：任务状态 `TIMEOUT` → 事件 `state=TIMED_OUT`；旧代码/文档出现 `TIMEOUT` 作为 event state 时按 `TIMED_OUT` 处理 |
| E11 | 缓存失效等级 L1/L2/L3 与 `cache_epoch` 在 02 中无对应字段 | 03 §6.3 定义 L1/L2/L3 + `cache_epoch`；02 §4.4.1 仅列命名空间 `version` | 02 的 `ResultCacheSpi` 缺少 epoch/L3 降级契约 | 以 03 §6.3 + 04 §4.2 为准，在 02 §4.4.1 `ResultCacheSpi` 增补 `cache_epoch`（按 `namespace/domain/tenant` 自增）、`CacheEnvelope`、`L1/L2/L3` 失效语义；02 命名空间 `version` 字段等价于 `CacheEnvelope.sourceVersion/namespaceVersion` |
| E12 | 04 中表名/模块归属与 03 “ACL 落表”少量重复边界 | 03 §2.2/§4.4：`export_task`、`stt_stress_test` 写表口径；04 §2.2：`tag_st_*`/`stt_stress_test` 只读过渡由 `fin`/ACL 接管 | 04 对压测结果表 owner 标为 `fin` 结果读模型/`domain-stresstest`，03 把 `stt_stress_test` 状态轮询归 ACL watcher 只读驱动 | 不冲突，正式口径：**结果表 owner=`fin`（写入）/`domain-stresstest`（只读语义与报告）**；ACL 只做命令/状态同步与回调事件，不直接写结果表；`stresstestmanage` 旧写入冻结。04 2.2/2.4 保持不变，03 “fin 无源码”标注更新为 03 后补扫描结论（`fin_indicators` 已在工作区） |
| E13 | 01/02 部分旧包/模块在新蓝图无归属 | 01 §2 列 43 模块；02 §2 映射老 `jxdatamid`/`adapter` 包；04 将 `msgnotification`/`roundrobin` 判定非活跃 | 01 列表模块“保留/处置”表述与 04 不迁移清单需要对齐 | 统一：43 个模块中 41 个活跃归 6 域（04 1.2）；`msgnotification` 人工确认后下线、`roundrobin` 直接删除；02 §2 老包映射全部映射到 §2.1 蓝图中的内核/插件/底座/基础域模块，无孤儿包 |
| E14 | 版本/框架基线表述分散 | 01 记录旧模块 Java 17 / Spring Boot 3.5.15、`fxjx_batch` Java 17 等；02 要求 SPI 只依赖 JDK17 | 未明确新工程统一基线 | 新后端统一 **JDK 17 + Spring Boot 3.5.x + Maven 3.9.x**（与老服务 Java 17 对齐）；SPI 模块继续遵守 02 R1-R3（仅 JDK+SLF4J API，无框架依赖）；前端 Node ≥ 20、pnpm ≥ 9、TypeScript 5.x、Vue 3 + Vite（详见 §2.7） |
| E15 | 文档内部交叉引用编号 | 04 header 引用 `TASK-0.3`、04 正文“见 03 号文档”；02 标题为 TASK-0.2 | 无实质冲突 | 统一引用 `docs/phase0/0X_*.md` 路径或“0X 号文档”；Phase 0 文档冻结版本号 `v1.0`（含本文） |

**核查结论**：除上表 15 项外，01～04 在模块划分、依赖方向、表归属、任务状态语义（映射到统一 8 态后）、缓存规则、ACL 协议上**无未消解矛盾**；其余不一致均为“详细设计增量”，已由本表与后文统一。尚未闭环、需人工补充的事项统一登记于 §5.6。

---

## 1. Phase 0 文档一致性校验与勘误记录

> 本节配合 §0 勘误清单使用：§0 为逐条冲突消解结果，本节为核查维度与回写动作记录。

### 1.1 核查维度与结果总览

| 核查维度 | 检查对象（01～04） | 结果 | 说明/证据 |
|---|---|---|---|
| 术语一致性 | `fin`/`fin_indicators`、`ycbatch`/`fxjx_batch`、6 域名、6 个状态码/错误码、事件名 | 发现 4 类不一致（E7/E8/E9/E10），已统一 | 见 §0；统一术语表见 1.2 |
| 模块边界 | 01 全量模块 vs 04 归域 vs 02 老包 SPI 映射 | 模块数量 42/43 冲突已消解（E1）；老包/模块无孤儿（E13）；43 模块中 41 活跃归域、2 非活跃不迁移 | 04 §1.2 43 行与 `limit_manage/api` 目录逐项核对一致；02 §2.1/§2.2 每行都有新落点（内核/插件/底座/域/ACL） |
| 依赖方向 | 02 §1.3 内核拓扑、04 §1.3/3.2 域依赖、03 ACL 隔离 | 拓扑无实质冲突；补齐 `jxdatamid-acl` 与契约/底座模块（E2）后形成统一有向无环图 | 业务域→kernel-api/contracts；业务域→base；stresstest/integration 下游；ACL 位于内核侧接入 fin/ycbatch；无业务→内核实现、无业务→旧包 |
| 任务状态机 | 02 §3.4 vs 03 §4.1 | 7 态 vs 9 态已消解（E3）；迁移关系兼容；`FORCED` 转调度属性 | 统一 8 态；02 `JobStatusEnum`/`ExportTaskStatusEnum`/`JobsType` 映射表保留在 02，03 补充 `PENDING_SUBMIT/QUEUED` 的旧状态映射（见 §0 E3、02 附录映射不变） |
| 缓存键/失效 | 02 §4.4.1 vs 03 §6.3 vs 04 §4.2/4.3 | Key 语法两套（04 vs 02 命名空间）已统一（E4）；Envelope 字段并集（E4）；L1/L2/L3+epoch 并入 02（E11）；事件名统一（E9） | 统一 Key 八段式；统一 `CacheEnvelope` 超集；`midApiCache`/`treeNode*`/`exchangeRateData` 等旧命名空间保留为 `cacheName` 别名 |
| 响应与错误码 | 02 ApiErrEnum/03 符号码/旧 200/300/0 | 已统一（E5） | §2.3 统一 `ApiResponse` 与 5 位分段错误码；旧码只在 ACL/适配层转换 |
| 接口命名/版本 | 03 `/acl/**`、04 旧 `/limitmanage/**`、02 子路径 | `/api/v1` 前缀补齐（E6） | §2.4 统一 URL 规范；过渡期 Nginx 路由映射表见 §2.11 |
| 数据/表归属一致性 | 03 表落点 vs 04 §2.2/2.4 | 无冲突，口径互证（E12） | 17 张多写表、45 张活跃表（base Mapper 死）与 03 的 `fin`/`ycbatch` 落表一致 |
| 数量一致性 | 实体 564/Mapper 357/死实体 438/死 Mapper 291/死表 143；43 job/24 OLAP；43 模块 | 04 与 01 的旧统计差异已注明来源；04 实测为准 | 01 死 Qrtz 条目与 04 一致；04 中 `msgnotification` 3 表在死表/归档清单边界按“非活跃模块表”单独列出 |
| 交叉引用 | `TASK-0.3`/`03 号文档`/`04 §x` | 编号/标题引用已统一（E15） | 后续 Phase 1 PR 需引用 `docs/phase0/` 文件路径而非 TASK 号 |

### 1.2 Phase 0 统一术语表（后续所有文档/代码/API 必须遵循）

| 术语/标识 | 唯一含义 | 禁止/旧别名 |
|---|---|---|
| `fin` | Python 算法服务/资产，源码 `fin_indicators/`，部署名 `INDSERVER`/`IND` | 不写作 `fin_indicators` 作为服务名；接口旧路径 `/robot_tool/**`、`/ext_tool/**`、`/tool/**` 为旧协议 |
| `fxjx_batch` | Java 批处理可部署服务（旧 `service-limitmanage/fxjx_batch`，端口 8214，`/sysBatchApi`） | 不与 `ycbatch` 混用为模块名 |
| `ycbatch` | Java 批处理核心资产概念（`fxjx_batch` + 共享计算类），无同名源码模块 | 不新建 `ycbatch` 文件夹/Maven 模块 |
| `jxdatamid` | 零业务中台微内核（SPI/内核/插件/轻量+重型基础设施） | 不含任何业务域模块 |
| `jxdatamid-acl` | 面向 `fin`/`ycbatch`/旧 `adapter` 的防腐适配层（03 契约） | 不承载业务规则 |
| 6 大域 | `risk-platform-base`、`domain-masterdata`、`domain-monitoring`、`domain-performance`、`domain-stresstest`、`domain-integration` | §0 E7 的旧中文别名仅作映射 |
| `TaskState` | `PENDING_SUBMIT`、`QUEUED`、`RUNNING`、`CANCELLING`、`SUCCEEDED`、`FAILED`、`CANCELLED`、`TIMEOUT`（8 态） | 不使用 `PENDING`（作为 `QUEUED` 旧别名）、`TIMED_OUT`（仅事件 state 使用）、`FORCED` 作为状态 |
| 任务事件 state | `SUCCEEDED`/`FAILED`/`TIMED_OUT`/`CANCELLED`/`PARTIAL`（事件专用） | 不与 `TaskState.TIMEOUT` 混写 |
| API 响应 | `ApiResponse<T>`（`code="0"` 成功；5 位数字段错误码） | 禁止透出旧 `ResponseData` 的 `200/300`、`PyResultData.code="0"` 原样到新 API |
| 缓存 Key | 八段式 `{namespaceVersion}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}` | 禁止业务自行拼字符串 |
| 冻结基线 | 本文 §3 四类黄金样本 + §4 对账工具规范 + §5 Gate | 黄金样本冻结后改样本须走变更评审 |

### 1.3 待回写 01～04 的具体动作（Phase 1 前完成，不阻塞本基线）

| 文档 | 需回写/附注内容 |
|---|---|
| 01 | §2 标题“42 个子目录”改“43 个子目录”（或挂本文 E1 链接）；其余无需改 |
| 02 | §1.3 拓扑与禁止矩阵追加 `jxdatamid-acl`、`jxdatamid-kernel-api`、`risk-platform-contracts`、`risk-platform-base`、`domain-*`；§3.4 `TaskState` 升为 8 态并标注 `PENDING→QUEUED` 勘误；§4.4.1 增补 `CacheEnvelope`/八段统一 Key/`cache_epoch`；§2.3 域命名改为 04 域名并保留旧别名映射 |
| 03 | 路径 `/acl/**` 统一为 `/api/v1/acl/**`（保留过渡别名）；错误码 `FIN_*`/`BATCH_*` 映射登记到 §2.3 分段表；`cacheKey` 采用 04 八段式；事件名按 §0 E9 统一 |
| 04 | 无阻断性问题；在表头加“术语以 05 号文档 §1.2 为准”，并同步 E12 表归属表述 |

---

## 2. 新后端与新前端目标工程蓝图

### 2.1 后端仓库 `risk-platform-backend` Maven 多模块目录树

**仓库根**：`risk-platform-backend`（Git 独立仓库；Java 17、Spring Boot 3.5.x、Maven 3.9.x；所有新代码包根为 `com.jxdatamid.*` / `com.jxrisk.*`，禁止 `com.cebwm.*`、`com.jixu.*`、`com.joyintech.*`）。

```text
risk-platform-backend/
├── pom.xml                                   # 聚合父 POM（dependencyManagement/BOM、enforcer、license、CI 插件）
├── mvnw / mvnw.cmd
├── docs/adr/                                # 架构决策记录（ADR-0001 起；与 docs/phase0 契约对齐）
├── build-config/
│   ├── checkstyle/                          # 代码规范
│   ├── archunit/                            # 架构门禁规则集（§2.6）
│   ├── maven-enforcer/                      # bannedDependencies、依赖收敛/版本锁定
│   └── ci/                                  # Pipeline 模板（单元/契约/架构/对账）
│
├── risk-platform-contracts/                 # 【公开契约层】仅接口 + DTO + 事件 Schema（禁止实体/Mapper/实现）
│   ├── pom.xml
│   ├── platform-contract/                   # 字典/机构/导出/任务查询等基础 SPI 契约（com.jxrisk.contract.platform.*）
│   ├── masterdata-contract/                 # MasterDataReadContract/CommandApi（com.jxrisk.contract.masterdata.*）
│   ├── monitoring-contract/                 # MonitoringReadContract/CommandApi（com.jxrisk.contract.monitoring.*）
│   ├── performance-contract/                # PerformanceReadContract（com.jxrisk.contract.performance.*）
│   ├── stresstest-contract/                 # StresstestReadContract/Command（com.jxrisk.contract.stresstest.*）
│   └── integration-contract/                # 导出/下载/事件订阅契约（com.jxrisk.contract.integration.*）
│
├── jxdatamid-spi/                           # 【02 契约冻结层】纯接口/模型/枚举/异常；仅 JDK17 + slf4j-api
│   └── src/main/java/com/jxdatamid/spi/{plugin,context,result,task,exception,dialect,model,etl,infra}/...
├── jxdatamid-kernel-api/                    # 业务可依赖的内核公开端口（对应 02 的 kernel-api，只含接口/DTO）
│   └── src/main/java/com/jxdatamid/kernel/api/{model,metadata,etl,task,cache,queue,lock}/...
├── jxdatamid-kernel/                        # 微内核运行时（编排/状态机/方言路由/SQL 安全/注册中心）
│   └── src/main/java/com/jxdatamid/kernel/{registry,pipeline,model,metadata,dialect,task,cache,queue,security,lineage}/...
├── jxdatamid-plugins-builtin/               # 内置插件：方言/模型执行/ETL reader/transform/sink/metadata/cache/queue
│   └── src/main/java/com/jxdatamid/plugin/builtin/{dialect.{mysql,postgresql,oracle,clickhouse,db2,gbase},model,reader,transform,sink,metadata,cache,queue}/...
├── jxdatamid-infra-light/                   # 轻量基础设施实现（本地缓存/DB 队列/本地锁/单进程调度）
│   └── src/main/java/com/jxdatamid/infra/light/...
├── jxdatamid-infra-heavy/                   # 重型基础设施实现（分布式缓存/队列/锁/集群租约）
│   └── src/main/java/com/jxdatamid/infra/heavy/...
├── jxdatamid-acl/                           # 【03 契约】防腐层：fin/ycbatch/legacy adapter 协议适配、状态机、脱敏日志
│   ├── acl-core/                            # 统一执行上下文/错误码映射/脱敏/幂等/任务状态机（com.jxdatamid.acl.core.*）
│   ├── acl-fin-http/                        # fin 在线/压测/批处理 HTTP 适配、SSE/进度拉取（com.jxdatamid.acl.fin.*）
│   ├── acl-fxjx-batch/                      # fxjx_batch/sysBatchApi 适配（com.jxdatamid.acl.batch.*）
│   ├── acl-legacy-adapter/                  # adapter 旧协议/旧任务映射适配（可选，随老 adapter 退场）
│   ├── acl-export/                          # 统一异步导出任务/回调/清理
│   └── acl-audit/                           # 脱敏审计日志/缓存失效事件产出
│
├── risk-platform-base/                      # 【06 通用底座】无业务域依赖（仅 SPI + platform-contract）
│   ├── base-common-utils/                   # ExportUtil/Zip/日期/数值/Json 等通用工具
│   ├── base-export/                         # 统一导出组件（对应 CreateExcelUtil 下沉，含流式 Excel/CSV）
│   ├── base-executor/                       # 统一线程池/ExecutorProvider（对应 ThreadConfiguration 下沉）
│   ├── base-cache/                          # 缓存 Key 生成器/CacheEnvelope/失效事件/防穿透击穿（对接 ResultCacheSpi）
│   ├── base-auth/                           # 登录/会话/验证码/权限（对应 limit_manage/api/basic 与 systemorgan）
│   ├── base-dictionary/                     # 字典 SPI 实现缓存/平台参数
│   ├── base-preference/                     # 用户偏好（表格列/查询条件/全景视图）
│   ├── base-viewconfig/                     # 页签-卡片-视图树配置（viewsetting）
│   └── base-app/                            # 装配：暴露 base 的 Spring Boot 自动配置
│
├── domain-masterdata/                       # 主数据域（唯一 owner；只依赖 base/contracts/kernel-api）
│   ├── masterdata-app/                      # 域内聚合与 Spring 装配
│   ├── masterdata-classinfo/                # 分类/规则/字段映射（classinfo）
│   ├── masterdata-label/                    # 标签体系（labelsystem）
│   ├── masterdata-config/                   # 基准/指数/利率/投资池/机构分组/卡片配置（basedataconfig）
│   ├── masterdata-asset/                    # 标的基础/赎回计划（assettarget/assettargetredemption）
│   ├── masterdata-portfolio/                # 组合主数据（portfolioinfomgr）
│   ├── masterdata-market/                   # 曲线/外汇/衍生品（curvemkt/foreignderivative）
│   └── masterdata-leadperson/               # 牵头人员（leadperson）
├── domain-monitoring/                       # 风险监控域（内部 DAG：config→indicator→portfolio→rule/analysis→overview/view）
│   ├── monitoring-app/
│   ├── monitoring-contract-impl/            # 实现 monitoring-contract
│   ├── monitoring-indicator/                # superviseindicator/rsksupervisionindicatorparam
│   ├── monitoring-portfolio/                # portfolioindicator/rskportautorelatepoint/rskSpecificAssetType
│   ├── monitoring-individuation/            # supervisionindividuation
│   ├── monitoring-overview/                 # rsksupervisionoverview/rsksupervisionriskanalyze
│   ├── monitoring-rectification/            # rsksupervisionrectification
│   ├── monitoring-log/                      # riskmonitorlog
│   ├── monitoring-threelist/                # threelist
│   ├── monitoring-fivelevel/                # fivelevel（含五级分类核心；对外协议另由 integration 适配层承载）
│   └── monitoring-visualconfig/             # visualconfig（参数 SQL 配置）
├── domain-performance/                      # 业绩与组合分析域
│   ├── performance-app/
│   ├── performance-contract-impl/
│   ├── performance-report/                  # ptlreport
│   ├── performance-winrate/                 # ptlwinrateanalysis
│   ├── performance-attribution/             # incomeDecompose
│   ├── performance-peer/                    # competitiongroup
│   └── performance-userscale/               # userscaleconfig
├── domain-stresstest/                       # 压力测试域
│   ├── stresstest-app/
│   ├── stresstest-contract-impl/
│   ├── stresstest-config/                   # stresstestconf：stclassinfo/stliqcoef/param/scene/template/ind/var/customtag
│   ├── stresstest-report/                   # streport（压测报告/超限/导出编排）
│   ├── stresstest-execute/                  # sttestexecute（校验/异步提交/进度）
│   ├── stresstest-riskfactor/               # riskfactorcalc（风险因子试算）
│   └── stresstest-legacy-compat/            # stresstestmanage 旧接口只读兼容（批次 4 退场）
├── domain-integration/                      # 集成域（外部接口/导入导出/下载中心/消息通知）
│   ├── integration-app/
│   ├── integration-export/                  # 统一导出中心（承接 PyExport/modelItbDownload）
│   ├── integration-download/                # download task 中心（承接 userDownloadTask）
│   ├── integration-import/                  # 模板导入（portbaseimport，落库调主数据命令）
│   └── integration-interf-risk/             # /interf/risk 对外接口适配（从 fivelevel 抽离）
│
├── boot/                                    # 启动装配（仅装配，无业务逻辑；见 §2.5）
│   ├── risk-platform-light-boot/            # 轻量单进程聚合启动（唯一 Fat Jar）
│   ├── jxdatamid-heavy-app/                 # 重型控制面（kernel+plugins+infra-heavy+acl 控制）
│   ├── domain-masterdata-boot/
│   ├── domain-monitoring-boot/
│   ├── domain-performance-boot/
│   ├── domain-stresstest-boot/
│   ├── domain-integration-boot/
│   └── acl-worker-boot/                     # ACL 重算/异步任务独立 worker
├── deploy/
│   ├── docker/                              # Dockerfile（多阶段构建、非 root、JDK17 slim）
│   ├── compose/                             # 轻量/重型 compose 模板
│   ├── k8s/                                 # Helm/Kustomize 模板（可选）
│   └── nginx/                               # 新老共存 Nginx 片段（与前端仓库部署共用）
└── tools/
    ├── contract-tests/                      # 契约测试/黄金样本基线夹具（§3）
    └── reconciliation-tool/                 # 自动化对账工具（§4，纯规范/骨架见该章）
```

**模块依赖硬规则（Maven 层，编译期阻断）**：

| 规则 | 允许依赖 | 禁止依赖 |
|---|---|---|
| `jxdatamid-spi` | JDK17 + `slf4j-api` | 一切框架/驱动/业务 SPI/老包（02 R1–R3） |
| `jxdatamid-kernel-api` | `jxdatamid-spi` | 内核实现、插件实现、业务域、老包 |
| `jxdatamid-kernel` | `jxdatamid-spi`、`jxdatamid-kernel-api`、插件仅经 SPI 发现 | 具体插件实现（compile）、`jxdatamid-acl`、业务域、JDBC 驱动（方言插件负责）、老包 |
| `jxdatamid-plugins-builtin` | `jxdatamid-spi`（+ 公开扩展点） | 跨插件直接引用、业务域、老包 |
| `jxdatamid-acl` | `jxdatamid-spi`、`jxdatamid-kernel-api`、`platform-contract`（以及受控外联 HTTP 客户端库） | 业务域实现、业务 Mapper/Entity、旧模块编译依赖 |
| `risk-platform-contracts/*` | `jxdatamid-kernel-api`（仅公开 DTO/枚举/端口契约；遵循 02“业务侧不得直连 SPI 实现”） | 任何实现模块、旧 `entity`/`mapper`/`controller`、业务框架、`jxdatamid-spi` 内部实现类 |
| `risk-platform-base/*` | `jxdatamid-kernel-api`、`risk-platform-contracts/platform-contract`、Spring Boot 基础库 | 任一 `domain-*` 实现、业务域表/Mapper、`com.jxdatamid.acl.*` 实现 |
| `domain-*` | `risk-platform-base`、自身域 + 其他域 `*-contract`、`jxdatamid-kernel-api`、`platform-contract` | 其他域实现/Mapper/Entity/Controller、`jxdatamid-spi` 实现类（只经 kernel-api）、旧 `com.cebwm.*`/`com.jixu.*`/`com.joyintech.*`、直接 `fin`/`fxjx_batch` 客户端（一律经 `jxdatamid-acl` 契约） |
| `boot/*` | 聚合上述模块 + Spring Boot starter | 任何业务逻辑（只允许配置类/启动类/健康探针/装配条件） |
| `domain-integration` | base、contracts、各域 contract、ACL 契约、kernel-api | 其他域实现/Mapper/表直写；禁止硬编码外部地址 |

**完整依赖方向（与 02/04 拓扑合并后）**：

```
risk-platform-contracts（+ platform-contract）
        │
        ▼
jxdatamid-kernel-api ──► jxdatamid-spi（仅内部/内核使用，业务与契约不直连）
        ▲
risk-platform-base（依赖 platform-contract + kernel-api）
        ▲
domain-masterdata ─► domain-monitoring / domain-performance ─► domain-stresstest / domain-integration
        │(全部经 contracts / kernel-api / base)                   │
        └──────────────────────────────────────────────────────────┴──► boot 装配
jxdatamid-acl ─► jxdatamid-kernel-api/spi + runtime 外部协议(fin/fxjx_batch/adapter)
jxdatamid-kernel ─► jxdatamid-spi + kernel-api + 插件(SPI) ；infra-light/heavy 实现 kernel-api/spi
```

### 2.2 包命名与代码分层规范

| 范围 | 包根 | 分层后缀/约定 | 禁止 |
|---|---|---|---|
| SPI | `com.jxdatamid.spi.<域>.<模型>` | 接口/record/枚举/异常；无框架注解 | 禁止业务词（02 禁用词表）；禁止 `@Component/@Service/@RequestMapping/@Transactional` |
| 内核 | `com.jxdatamid.kernel.<能力>` | `.<能力>.<接口/实现>`；实现类 `Default*`/`*Impl` | 禁止依赖具体插件/业务/旧包 |
| 内置插件 | `com.jxdatamid.plugin.builtin.<pluginKind>.<name>`（如 `...dialect.mysql.MysqlDialectPlugin`） | 实现 SPI 接口；独立 package 便于隔离加载 | 禁止跨插件引用；禁止引用 AC L/业务 |
| ACL | `com.jxdatamid.acl.<子域>.<adapter/core/model/...>` | `FinHttpClientAdapter`/`FxjxBatchCommandAdapter`/`TaskStateMachine` 等语义命名；错误码映射集中 `acl-core/error` | 禁止泄漏业务 DTO/实体；禁止在日志打印敏感参数（03 §3.5） |
| 底座 | `com.jxrisk.base.<子能力>.<layer>`，layer 统一 `api/application/domain/infrastructure` 四层 | `api`(Controller/SPI 实现入口) → `application`(Service) → `domain`(领域模型) → `infrastructure`(Mapper/Client) | 禁止 `api` 直接引 `infrastructure`；禁止底座 import 业务域类（C5/§1.3） |
| 业务域 | `com.jxrisk.domain.<domain>.<subdomain>.<layer>`（`domain` 取 `masterdata/monitoring/performance/stresstest/integration`） | 同上四层；对外 `api` 只暴露 `*-contract` 实现与 REST Controller；`infrastructure` 放 MyBatis Mapper/CK DAO/ACL 客户端 | 禁止跨域 import 实现包；禁止把 `*Mapper`/`*Entity` 暴露到契约；Controller 不得 import 他域 Controller |
| 契约 | `com.jxrisk.contract.<domain>.<topic>.{dto,read,command,event}` | 接口名 `MasterDataReadContract`/`MonitoringReadContract`/`PerformanceReadContract`/`StresstestReadContract`；DTO 名 `XxxView`/`XxxCommand`/`XxxEvent`（不以 `Dto`/`Bean` 堆砌） | 禁止出现 `com.cebwm.list.common.base.entity.*`、Mapper、Example、`@Mapper` |
| 启动装配 | `com.jxdatamid.boot.<profile 或 module>` | 每个 boot 唯一 `@SpringBootApplication` 启动类 + 装配配置 | 禁止在 boot 写业务逻辑 |
| 数据库对象 | 表名 `snake_case`；列名 `UPPER_SNAKE_CASE`（沿用现有 CK/MySQL 表字段不强行改名，仅在新建表遵守） | 新域实体/Mapper 独立包，不复用 `fxjx_base` 生成类 | 禁止整包搬运 `fxjx_base` 564/357/360 |
| 测试 | `src/test/java` 同包 + `*Test`（单元）、`*ContractTest`（跨域契约）、`*ArchTest`（ArchUnit） | 黄金样本/对账夹具放 `tools/contract-tests`，不入业务模块 classpath | 禁止依赖生产库/生产外部系统 |

### 2.3 统一响应体与错误码分段规范

**统一响应体 `ApiResponse<T>`**（所有 `/api/v1/**` JSON 接口；文件下载/SSE/WebSocket 使用专属协议，不包裹）：

| 字段 | 类型 | 必填 | 规范 |
|---|---|---|---|
| `code` | String | 是 | `"0"` = 成功；失败为 5 位分段错误码字符串（§下表）；不使用 HTTP status 当业务错误码 |
| `message` | String | 是 | 用户安全文案（默认中文，i18n key 由前端转换）；不包含堆栈/SQL/内部主机/敏感参数 |
| `data` | T / null | 否 | 业务载荷；成功时非 null（无数据返回空集合/空对象，按接口定义）；失败可带 `details` 内校验明细 |
| `traceId` | String | 是 | 全链路 traceId（与网关/ACL 日志一致，W3C traceparent 兼容） |
| `timestamp` | String | 是 | ISO-8601（`Asia/Shanghai` 偏移，如 `2026-12-29T10:00:00+08:00`） |
| `path` | String | 否 | 请求路径（脱敏后） |
| `details` | Array<ErrorDetail> | 否 | 字段级错误/可重试提示：`{field, reason, rejectedValueDigest, retryable}`（不回显敏感值） |
| `page` | PageInfo | 否 | 分页时 `data` 为 `PageResult{items,total,pageNo,pageSize,hasMore}` 或顶层 `page` 二选一；统一冻结为**`data=PageResult<T>` + 顶层不另放分页**（`ApiResponse.data` 即分页对象） |

**错误码分段（5 位字符串，前 2 位定段、后 3 位序号；不可复用旧 `ApiErrEnum 1000-1301` 数字格式）**：

| 段 | 范围 | 归属 | 示例（语义） | 对应 HTTP |
|---|---|---|---|---|
| 成功 | `0` | 全局 | 成功（无错误） | 200/201/204 按语义 |
| 通用请求/校验 | `10xxx`–`19xxx` | 所有模块（参数/格式/必填/幂等/限流） | `10001` 参数校验失败；`10409` 幂等冲突/重复提交；`10429` 限流；`10404` 资源不存在 | 400/404/409/429 |
| 内核/模型/方言 | `20xxx`–`29xxx` | `jxdatamid-kernel`/SPI/插件 | `20001` 模型不存在；`20002` SQL 安全拒绝；`20003` 方言不支持；`20004` 模型循环引用（对齐 03 `MODEL_CYCLE`）；`20005` 队列/租约超时 | 400/422/500/504 |
| ETL/旧 adapter | `30xxx`–`39xxx` | adapter 插件/ETL 迁移适配 | `30001` Reader 失败；`30002` 行数校验不一致；`30003` 转换校验失败；`30004` Writer 合并失败 | 422/500 |
| `fin` ACL | `40xxx`–`49xxx` | `jxdatamid-acl/acl-fin-*` | `40001` fin 不可达；`40002` fin 返回失败（旧 `PyResultData.code≠0`）；`40003` `FIN_DB_PROCEDURE_FAILED`；`40004` 超时；`40005` 结果结构不符契约 | 502/504/500 |
| `ycbatch`/批处理 ACL | `50xxx`–`59xxx` | `jxdatamid-acl/acl-fxjx-batch` | `50001` 批任务受理失败；`50002` 状态轮询超时；`50003` 取消失败（`BATCH_CANCEL_FAILED`） | 502/504/500 |
| 业务域 | `60xxx`–`69xxx` | 61=masterdata，62=monitoring，63=performance，64=stresstest，65=integration（后两位细类+序号） | `61001` 分类/标签被引用不可删；`62001` 监管指标校验失败；`64001` 压测名称重复/场景不可用（对齐旧 `300` 校验）；`64002` 组合净资产为空；`65001` 导出任务参数非法 | 400/409/422 |
| 认证/权限 | `70xxx`–`79xxx` | base-auth / 网关 | `70001` 未登录；`70003` 无权限；`70002` token 失效 | 401/403 |
| 缓存/基础设施 | `80xxx`–`89xxx` | base-cache/队列/锁/存储 | `80001` 缓存不可用（降级直通）；`80002` 分布式锁超时；`80003` 存储不可用 | 503/500 |
| 系统/未知 | `90xxx`–`99xxx` | 全局兜底 | `90000` 系统内部错误；`90001` 依赖服务不可用 | 500/503 |

**映射与转换规则（旧→新，统一在 ACL/适配器内部完成）**：

| 旧来源 | 旧值/语义 | 新 `code` | 新 HTTP |
|---|---|---|---|
| `PyResultData.code` / `status` | `"0"`/`status=true` 成功；非 0/`status=false` 失败 | 成功 `"0"`；失败 `40002`（详情放 `details.upstreamCode` 保留旧码，仅内网/审计日志） | 502 或 200 `code=40002`（按接口是否允许上游失败包装；ACL REST 统一按 4xxxx 返回 502） |
| `limit_manage` `ResponseData(code="200")` | 校验成功类（如 `StressTestExecuteService` 的“校验成功”） | `"0"`（校验成功无业务异常） | 200 |
| `limit_manage` `ResponseData(code="300")` | 校验失败（压测名称重复、净资产为空等） | `64001`（重复/参数）/`64002`（净资产为空） | 422/400 |
| 02 `ApiErrEnum` 1000–1301 | API_1000～1009 参数/路由；`API_1200`/`1201`/`1202`/`1203` 参数/字段校验；`API_1300`/`1301` 执行异常/上游异常 | 参数类 `10001`/`10002`；执行异常 `40002`；模型/路由 `20001` | 400/502 |
| 03 `FIN_*` 符号码 | 如 `FIN_DB_PROCEDURE_FAILED` | `40003`（枚举保留 `errorCodeAlias="FIN_DB_PROCEDURE_FAILED"`） | 502 |
| 03 `BATCH_CANCEL_TIMEOUT/FAILED` | 取消超时/失败 | `50003`（`50003` 细分 `details.phase`） | 500/504 |
| 03 `MODEL_CYCLE` | 模型循环 | `20004` | 422 |
| 旧 `MODEL_*`/`ETL_*` 符号码（02/03） | 模型/ETL 语义 | `20xxx`/`30xxx` | 422/500 |

**分页、流式与文件响应**：分页统一 `pageNo`（1 起）、`pageSize`（默认 20，上限 200；大表导出走异步导出不得大页）、`sort`（`field,asc|desc` 多字段逗号分隔，字段白名单）；列表接口返回 `PageResult` 并统一 `total` 为 long；SSE 使用 `text/event-stream`（事件 `snapshot/progress/terminal/heartbeat`，与 03 §4.3 一致）；文件下载使用流 + `Content-Disposition` + `X-Trace-Id`，错误以 HTTP 状态 + JSON 错误体返回（若已开始写流则中断连接并记录 traceId）；WebSocket `/api/v1/acl/ws` 仅推事件不传大结果。

### 2.4 接口版本与 URL 命名规范

| 规则 | 内容 |
|---|---|
| 版本策略 | 仅**主版本**入路径：`/api/v1/<domain>/...`。同一主版本内向后兼容：只增字段/可选参数/新端点；删除/改语义/改字段类型需 `/api/v2` 并双版本并行 ≥1 个迭代；弃用用响应头 `Deprecation: true`、`Sunset: <date>`、`Link: <migration-doc>; rel="deprecation"` |
| 域名段（domain Slug） | `platform`（底座接口）、`md`（主数据）、`monitoring`、`performance`、`stresstest`、`integration`、`acl`（任务/进度/取消）、`admin`（模型/元数据管理端）。严禁把老 `limitmanage`/`dataportal` 前缀带入新 API |
| 资源命名 | 小写复数名词 kebab-case：`/api/v1/md/portfolios`、`/api/v1/monitoring/indicators`、`/api/v1/stresstest/scenes`；路径参数 `{id}`；子资源 `/scenes/{sceneId}/templates`；多词用 `-`（如 `risk-factors`），不使用下划线/驼峰；操作型用子资源命令：`POST /scenes/{sceneId}:execute` 或 `POST /scenes/{sceneId}/actions/execute`（统一采用后者避免冒号歧义） |
| 方法语义 | GET 只读幂等可缓存；POST 创建/提交/命令（非幂等需 `Idempotency-Key`）；PUT/PATCH 全量/局部更新；DELETE 删除（幂等）；禁止 GET 改数据 |
| 查询参数 | `camelCase`（与前端/旧接口字段尽量同名映射，如 `pageNo/pageSize/baseDate/portfolioIds/sceneId`）；数组参数用逗号分隔（≤50 项）或重复 key（>50 走 POST 搜索）；日期 `yyyy-MM-dd`，时间戳 ISO-8601；布尔 `true/false` |
| 请求/响应字段 | JSON 字段 `camelCase`；金额字段名带单位后缀（`*Amount` 元、`*Wan` 万元、`*Yi` 亿元，禁止歧义裸 `amount`）；百分比字段用 `*Rate`（十进制小数）或 `*Pct`（百分数值）二选一并写入契约，禁止混用；ID 一律 String；枚举大写下划线字符串 |
| 统一端点前缀 | 业务域 `/api/v1/{md,monitoring,performance,stresstest,integration}/...`；ACL `/api/v1/acl/tasks/{taskId}/{receipt|events|events/stream|cancel}`、`/api/v1/acl/ws`；健康探针不占版本：`/actuator/health/liveness`、`/actuator/health/readiness`（不暴露业务数据） |
| 旧路径→新路径示例（过渡映射在网关，同时记录最终接口） | `POST /limitmanage/stressTestExecute/execute` → `POST /api/v1/stresstest/executions/validate`（校验）与 `POST /api/v1/stresstest/executions`（提交，返回 `taskId`）；`GET /limitmanage/stReport/handlerIndOverLimit` → `POST /api/v1/stresstest/reports/{testId}/actions/handle-over-limit` + `/api/v1/acl/tasks/{taskId}/events/stream`；`POST /apiManage/getPyResult` → 业务域契约端点（如 `POST /api/v1/stresstest/risk-factors/query`）或统一数据查询 `POST /api/v1/platform/query`（内核模型执行端口，由 ACL/ExecutionContext 抽象承接，不直接暴露老协议字段）；`POST /sysBatchApi/exeJixuAdapterAsync/{jobId}` → `POST /api/v1/acl/batch-jobs/{jobId}/executions`；`GET /sysBatchApi/fetchJobStatus/{instanceid}` → `GET /api/v1/acl/tasks/{taskId}/receipt`（旧 instanceId 支持 `?legacyInstanceId=` 兼容查询） |
| 兼容约束 | 新接口不返回 `total` 字符串、不返回 `code="200"`、不返回裸数组（统一 `ApiResponse`）；错误体不得返回旧 `HttpServletResponse` 写入的 HTML 错误页；新接口统一 UTF-8/JSON；gzip/br 支持 |

### 2.5 轻量单进程与重型独立拆服的启动装配规则

**装配形态矩阵**：

| 形态 | 启动模块（唯一 main） | 打包产物 | 包含模块（compile/runtime） | 排除 | 基础设施模式（02 §4.4.3） | 适用场景 |
|---|---|---|---|---|---|---|
| 轻量单进程 `light` | `boot/risk-platform-light-boot`（`RiskPlatformLightApplication`） | 单 Fat Jar `risk-platform-light.jar`（端口 8080 可配；独立于老 9083） | `jxdatamid-kernel`+`plugins-builtin`+`infra-light`+`jxdatamid-acl`（嵌入式调用模式，在线/同步任务）+`risk-platform-base`+全部 5 个 `domain-*-app`+contracts | `infra-heavy`、`acl-worker-boot`、重型拆分域 boot | `jxdatamid.infra.mode=light`；cache=`local`（Caffeine/进程内+可选共享 Hazelcast 外置？原则：默认 local）、queue=`db-local`、lock=`local`；无外部 MQ/Redis 强依赖 | 开发/测试环境、单机或小规模客户（日批+在线查询） |
| 重型控制面 `heavy-control` | `boot/jxdatamid-heavy-app`（`JxdatamidHeavyApplication`） | `jxdatamid-heavy.jar` | `jxdatamid-kernel`+`plugins-builtin`+`infra-heavy`+`jxdatamid-acl` 控制端（任务状态机/幂等/事件）+contracts+base（仅通用底座） | 业务域实现（由域服务托管） | `mode=heavy`；cache=`distributed`（Hazelcast/Redis 插件）、queue=`distributed`、lock=`distributed` | 中大型客户多实例集群，统一元数据/模型执行/队列/ACL 控制面 |
| 重型域服务 `domain-service` | `boot/domain-{masterdata,monitoring,performance,stresstest,integration}-boot` | 每域独立 Jar（端口段 `8081-8085`） | 对应 `domain-*` 全部子模块 + `risk-platform-contracts` + `risk-platform-base` + `jxdatamid-kernel-api` | 其他域实现、`jxdatamid-kernel` 实现 | 通过 `jxdatamid-kernel-api` 远端/本地端口访问控制面；自域缓存走 base-cache（分布式） | 按域独立扩缩容、故障隔离、发布解耦 |
| 重型 ACL 工作节点 `acl-worker` | `boot/acl-worker-boot` | `acl-worker.jar`（端口 8086，可多副本） | `jxdatamid-acl`（含全部 adapter 子模块）+ `infra-heavy` + kernel-api | 业务域实现、Web 业务 Controller | 从分布式队列认领重算/压测/导出/回调/失效事件消费任务；`acl.worker.queues` 按类型隔离（压测/导出/批处理/回调） | 隔离 `fin`/`fxjx_batch` 外调与重算、保证在线查询资源独立（03 §5） |

**启动装配规则**：

1. **唯一启动类**：每个 boot 模块只有一个 `@SpringBootApplication` 主类 + 显式 `@Import` 装配配置；业务域模块以 Spring Boot AutoConfiguration（`AutoConfiguration.imports`）暴露，禁止业务模块自带 main 类或 component-scan 跨包扫描。`boot.*` 禁止被其他模块依赖。
2. **装配条件**：`@ConditionalOnProperty(jxdatamid.infra.mode|jxdatamid.infra.cache.provider|jxdatamid.infra.queue.provider)` 决定 infra-light/heavy 实现加载；轻量包内若误引 heavy 依赖，启动校验失败（`StartupModeValidator`：`light` 模式检测到 `heavy` 插件/provider 实现存在且启用→拒绝启动并输出明确缺失/非法配置项，对应 02 §4.4.3）。
3. **服务发现与配置**：新体系不再依赖 Eureka/Nacos/硬编码 IP；`fin`/`fxjx_batch`/`adapter` 节点列表走 `jxdatamid.acl.*.nodes` 配置（03 §5 的 `acl.fin.online.nodes`/`acl.fin.heavy.nodes`）；配置中心统一 `application.yml` + profile；敏感凭据只以 `secretRef` 引用（禁止明文提交）。
4. **端口/健康/优雅停机**：轻量 8080、heavy-control 8080/管理端口独立 18080、domain services 8081–8085、acl-worker 8086；所有 boot 暴露 `/actuator/health/liveness`、`/actuator/health/readiness`（readiness 校验缓存/队列/外部依赖连接与迁移版本）、`/actuator/prometheus`；启用优雅停机（`server.shutdown=graceful`，超时 30s；ACL worker 先停止认领并等待租约任务完成或释放）；JVM 容器感知（`-XX:MaxRAMPercentage`）。
5. **数据库迁移**：轻量与重型各自使用 Flyway/Liquibase 管理本域 schema（禁止应用启动时动态 `CREATE TABLE` 业务表）；轻量单库可同库多 schema 前缀隔离，重型按域独立库/实例；迁移脚本命名 `V<version>__<domain>__<desc>.sql`，DDL 评审门禁。
6. **轻→重切换**：严格按 02 §4.4.3 切换规则（先停止/排空队列与进行中 `TASK_SCOPE` 任务，禁止混用同一任务表/缓存命名空间；`drain` 模式只读完成在途任务后切配置重启/滚动；同配置必须通过 `StartupModeValidator` 校验；切换演练纳入 Phase 1 验收）。
7. **与 ACL 的装配边界**：轻量模式 `jxdatamid-acl` 以嵌入式 library 提供在线调用与本地队列；重型模式下所有外部调用（`fin`/`fxjx_batch`）只允许由 `acl-worker-boot` 或 heavy-control 内的 acl-core 发起，业务域服务不得直连外部端口（ArchUnit + 网络策略双门禁）；`fin-heavy`/`fxjx_batch` 仍独立部署（03 §5 隔离配额不因后端形态改变）。

### 2.6 架构依赖静态门禁清单（CI 阻断项，与 02 R1–R5、04 §3.4 对齐）

| 门禁 ID | 检查工具/时机 | 检查规则（通过标准） | 失败级别 |
|---|---|---|---|
| G1 SPI 纯净 | Maven Enforcer + ArchUnit + 字节码/源码词表扫描（`jxdatamid-spi`） | 禁止 Spring/MyBatis/Redis/Hazelcast/Ehcache/Quartz/Jackson/fastjson/Dubbo/JDBC 依赖；`java.sql` 不出现在 SPI 方法签名；SPI 无框架注解；02 禁用业务词命中数=0；老包 `com.jixu.*`/`com.joyintech.*` 引用数=0 | BLOCK |
| G2 依赖方向/无环 | Maven Enforcer bannedDependencies + `mvn dependency:tree` 白名单 + ArchUnit | 严格满足 §2.1 依赖矩阵；`risk-platform-base` 不依赖任何 `domain-*`；`domain-*` 只依赖其他域 `*-contract` 不依赖实现/Mapper/Entity/Controller；`jxdatamid-kernel` 不 compile 依赖具体插件/ACL/业务；无模块间环（SCC=单点） | BLOCK |
| G3 契约纯净 | ArchUnit + 源码扫描 | `risk-platform-contracts/**` 不出现 `*Mapper/*Dao/*Entity`、`com.cebwm.list.common.base.entity.*`、`*ServiceImpl`、Controller、`@Mapper`/`@Entity`；契约方法只返回 contract DTO/`TabularResult` 等白名单类型；`stresstestconf` 不 import `fivelevel` Controller（04 C3 反例永久封禁） | BLOCK |
| G4 表写入主权/无跨域 Mapper | 自定义 XML/Java 扫描器（复用 Task-0.4 方法） | 每域 Mapper XML 的 `insert/update/delete/replace` 目标表 ⊆ 该域表白名单；多写表清单（04 §2.4 17 张）中已收口表不得再出现非 owner 写入；`base` 不得写业务域表 | BLOCK（迁移期对未收口表仅告警但登记截止日期） |
| G5 任务状态/事件口径 | 代码扫描/契约测试 | 禁止出现 `TaskState.PENDING`/`TIMED_OUT` 任务态；事件 `eventType/source/state` 必须来自 05 §0 E9/E10 冻结枚举；状态更新必须 CAS+事件日志；终态不可回退测试通过 | BLOCK |
| G6 缓存与失效契约 | ArchUnit + 集成测试 | 业务代码禁止自拼缓存 Key（必须经 base-cache）；禁止未登记命名空间；新增缓存必须带 `CacheEnvelope` 与失效事件订阅；`CacheEnvelope` 字段齐全；缓存测试（空值/穿透/击穿/降级）通过 | BLOCK |
| G7 响应/错误码/URL 规范 | OpenAPI/Swagger lint + 单测 | Controller 返回类型必须 `ApiResponse<T>`（除文件/SSE 白名单）；错误码必须在分段枚举内且不以 HTTP 码充当；路径符合 `/api/v1/{domain}/...` 与命名规则；无 `/limitmanage` 等旧前缀；无 Verbs in path | BLOCK |
| G8 旧包/旧框架清退 | Maven Enforcer + 源码 grep 门禁 | 新模块 `com.jixu.*`/`com.joyintech.*`/`com.cebwm.*` 引用=0；禁止 Eureka/Nacos/Feign（业务层）/Ehcache/Quartz/RestTemplate 直连外部；`@Cacheable` 除 base-cache 封装外禁止业务直接使用 | BLOCK |
| G9 资源隔离/线程池 | ArchUnit + 配置校验 | 禁止业务创建无界线程池/自定义 `new Thread`/`Executors.new*`；导出/压测/批处理必须经 `ExecutorProvider` 命名隔离池；ACL worker 队列类型隔离配置存在；压测/导出并发上限配置不得为 0/无限 | BLOCK |
| G10 安全/日志脱敏 | 源码扫描 + 日志样例断言 | 禁止日志输出凭据/token/完整 `curUser`/敏感参数（03 §3.5）；禁止明文连接串/密码；禁止未鉴权 `/interf/risk` 白名单扩散（仅 integration 适配层暴露且签名校验）；SQL 动态拼接需过内核安全校验 SPI | BLOCK |
| G11 测试与契约基线 | CI Pipeline | 单元测试/集成测试（Testcontainers 或契约测试桩）通过；`tools/contract-tests` 黄金样本 4 类全部通过；新老对账（§4）基线用例 PASS；代码覆盖率（新代码行≥70%，核心域 Service/ACL/内核≥80%，可配置） | BLOCK（基线用例必须 100%） |
| G12 构建可复现 | Maven Enforcer/依赖锁定 | 禁止 system scope、禁止 `WEB-INF/lib` 私有 jar 直引（`maven-repo` 本地仓仅迁移期受控）、依赖版本锁定（BOM）、有 SBOM/制品签名；行数/包名规范 | BLOCK |

> 门禁在 `build-config/archunit` 与 CI 模板中维护；新增豁免必须以 ADR + 本文勘误形式记录，不允许在代码内局部关闭。

### 2.7 前端仓库 `risk-platform-ui` pnpm Monorepo 蓝图

**技术基线**：Node ≥ 20（LTS）、pnpm ≥ 9（`workspace:` 协议、`--frozen-lockfile`）、TypeScript 5.x、Vue 3（`<script setup>`）+ Vite 5/6、Pinia、Vue Router 4、Element Plus/Ant Design Vue（择一统一，现状 `ycweb` 为 Vue 3+Ant Design Vue，建议沿用 Ant Design Vue 降低迁移成本）、ECharts 5（按需引入）、`@tanstack/vue-virtual` 或等价虚拟滚动库、axios/fetch 封装、Vitest + Playwright（E2E/视觉回归）。

```text
risk-platform-ui/
├── package.json                              # 根脚本：dev/build/lint/typecheck/test/e2e/release
├── pnpm-workspace.yaml                       # packages: ['packages/*','apps/*']
├── pnpm-lock.yaml
├── tsconfig.base.json / eslint.config.js / prettier / stylelint / commitlint / .nvmrc
├── packages/
│   └── shared-ui/                            # 唯一跨应用共享包（发布内部 workspace 包）
│       ├── package.json（name: @risk-platform/shared-ui）
│       ├── src/
│       │   ├── components/                   # 通用业务组件（DataTable/虚拟表格、QueryForm、SearchTree、DictSelect、ExportButton、ProgressTask、FileDownload、ErrorBoundary）
│       │   ├── charts/                       # ECharts 封装（按需注册、主题、resize/销毁、降采样）
│       │   ├── composables/                  # useVirtualList/useTable/usePermission/useTaskProgress(SSE/WS)/useCache/useDict/useBusinessDate
│       │   ├── api/                          # request 封装（拦截器、traceId、错误码→i18n、统一分页/下载/SSE 重连）
│       │   ├── router/                       # 动态路由构造器/路由守卫/菜单权限挂载辅助
│       │   ├── stores/                       # 用户/权限/字典/平台日/偏好通用 Pinia store
│       │   ├── theme/                        # 设计令牌、布局、字体/色彩无障碍对比度
│       │   ├── i18n/                         # 文案 key、错误码文案（code→文案映射）
│       │   ├── utils/                        # 金融数值显示/格式化（千分位、单位换元/亿、百分比精度）、日期（统一 YYYY-MM-DD）
│       │   └── types/                        # 通用类型与 API 契约类型（可由 OpenAPI 生成并校验）
│       └── tests/                            # 组件/图标/虚拟滚动单测
├── apps/
│   ├── datamid-admin/                        # 中台管理端（jxdatamid/ACL 运维）
│   │   ├── package.json（name: @risk-platform/datamid-admin）
│   │   ├── vite.config.ts / index.html
│   │   ├── src/main.ts / App.vue
│   │   ├── src/router/                       # 管理端静态路由 + 权限码
│   │   ├── src/pages/
│   │   │   ├── model/                        # 模型/复合模型/字段/参数管理
│   │   │   ├── datasource/                   # 数据源/方言连接测试
│   │   │   ├── api/                          # 指标库/API 配置、参数控件
│   │   │   ├── etl/                          # adapter 任务/调度/运行日志
│   │   │   ├── batch/                        # DCM/fxjx_batch 任务组、运行记录、监控
│   │   │   ├── acl-task/                     # ACL 异步任务查询/取消/进度/审计
│   │   │   ├── cache/                        # 缓存命名空间/失效记录/审计（只读+受控操作）
│   │   │   ├── system/                       # 用户/机构/字典/系统参数（迁移期兼容）
│   │   │   └── monitoring-ops/               # 健康/队列租约/worker 节点
│   │   └── tests/
│   └── risk-portal/                          # 业务门户（6 大域业务页面）
│       ├── package.json（name: @risk-platform/risk-portal）
│       ├── vite.config.ts / index.html
│       ├── src/main.ts / App.vue
│       ├── src/router/                       # 按业务域分模块的路由表（§2.8）
│       ├── src/pages/
│       │   ├── masterdata/                   # 组合/资产/分类/标签/基准/曲线
│       │   ├── monitoring/                   # 监管概览/指标/参数/风险分析/整改/三单/五级分类
│       │   ├── performance/                  # 报告模板/胜率/收益分解/同业竞争组
│       │   ├── stresstest/                   # 压测配置/执行/报告/风险因子试算/敏感度
│       │   └── integration/                  # 导入导出/下载中心/对外接口任务
│       ├── src/layouts/                      # 壳层（菜单/面包屑/标签页/水印）
│       └── tests/                            # 关键页面 E2E（Playwright）
├── deploy/
│   ├── nginx/risk-platform.conf              # 静态资源 + /api/v1 + 过渡代理（§2.11）
│   └── docker/                               # UI 多阶段构建 Dockerfile
├── tools/
│   ├── lint-rules/                           # 禁止直接 axios/裸 fetch、禁止 ECharts 全量引入、禁用旧域名路径检查
│   └── visual-regression/                    # 页面截图基线
└── docs/adr/
```

**依赖与发包规则**：`apps/*` 仅依赖 `@risk-platform/shared-ui`（workspace 协议），禁止 app 之间互相 import；共享代码必须提升到 `shared-ui` 子目录并按领域分层（components/charts/api/router）；每个 app 独立构建、独立部署、独立权限域（`datamid-admin` 仅管理员角色，`risk-portal` 业务角色）；CI 分别构建部署，共享包版本变更触发两应用回归；类型/API 路径集中生成/校验，禁止页面硬编码 URL（用 domain API 模块）。禁止页面直接引入 `axios`（统一 `shared-ui/api/request`）、禁止直接用 `window.fetch`、禁止全量 `import * as echarts from 'echarts'`。

### 2.8 路由与权限挂载规范

1. **路由分层**：`router/base.ts`（常量路由：登录/403/404/重定向/布局壳）；`router/modules/<domain>.ts`（业务模块静态声明：`path/name/component/meta`）；服务端只下发**权限码与菜单树**（或用户可访问路由角色），前端动态 `addRoute` 合并。禁止后端返回任意 component 路径（防越权加载任意组件）。
2. **Route Meta 约定**：`meta: {title, domain:'md'|'monitoring'|'performance'|'stresstest'|'integration'|'platform', permission:'<module>:<resource>:<action>', cacheable?: boolean, keepAlive?: boolean, icon?, order?, hidden?, layout:'portal'|'admin'}`；权限码沿用并升级旧 `tm_sys_service` 权限标识（映射由后端权限服务提供，前端不在代码里散落权限字符串）。
3. **权限判定统一入口**：路由守卫（`beforeEach`）校验登录态→拉取用户信息/权限码→校验 `meta.permission`；无权限跳 `/403`；按钮级用 `v-permission`/`usePermission`；菜单渲染与路由同源（同一权限树），禁止“菜单隐藏但接口可越权访问”（后端接口必须再做权限校验，前端仅 UX 控制）；数据权限（机构/组合范围）由后端在查询条件强制注入，前端不得作为安全边界。
4. **旧页面迁移路由**：新应用不复制旧菜单树；按模块建立重定向表（旧 `ycweb` hash/query 参数 → 新路由），过渡期新旧并存时由 Nginx 将旧路由未迁移页面导向旧应用（§2.11）。
5. **错误码/未授权统一处理**：`ApiResponse.code=70001/70003` → 跳登录/403；业务错误码用 i18n `error.<code>` 映射，未知码显示通用文案+traceId；全局 `traceId` 显示在错误提示/日志便于排障。

### 2.9 大表虚拟滚动与图表性能指标（前端硬指标）

| 项 | 规范/指标（验收阈值） |
|---|---|
| 大表虚拟滚动 | 默认启用虚拟滚动阈值：行数 >200 时自动切换虚拟滚动；固定行高表（服务端分页）DOM 行节点数恒定 ≤ `可视区行数 + 上下缓冲各 10 行`（1080p 下 ≤60 行），总 DOM 节点（含单元格）≤ 3000；仅渲染可见列（列虚拟化）+ 右侧固定列/左侧固定列使用 sticky/absolute 定位；滚动 60fps（长任务 <50ms，使用 `requestAnimationFrame`/`IntersectionObserver`/`ResizeObserver`，禁用滚动事件逐像素 setState）；支持 10 万行前端数据仅通过分页/后端分页（前端不分页上限 5,000 行）；每页默认 20/50/100 可选；单元格渲染禁止在模板内复杂计算，使用缓存格式化函数；测速基线：10,000 行×30 列（虚拟化）首屏渲染 ≤800ms（M2 或 CI 基准机），滚动平均帧耗时 ≤12ms，内存增量 ≤60MB |
| 网络与分页 | 列表/导出默认服务端分页/排序/筛选；导出文件 >1 万行或 >5MB 强制走异步导出中心（§2.11/03 §3），前端仅显示进度/下载；请求取消与防抖（搜索 300ms，重复请求取消前一个）；请求缓存仅用于字典/配置（Key/TTL 遵守 04 §4.2） |
| 图表性能 | ECharts 按需引入（`echarts/core` + 必需 chart/component，打包后 gzip ≤250KB/首屏 chunk 拆分）；单图数据点 >5,000 启用服务端降采样或 `sampling: 'lttb'`/`large` 模式，散点全量 ≤20,000 点、折线 ≤10,000 点；同屏图表 ≤6 个，超过时延迟渲染（进入视口才初始化）并复用实例；组件卸载/路由切换必须 `dispose`（防内存泄漏）；禁止在 watch 中全量 `setOption(notMerge)` 高频刷新（≤4 次/秒且节流）；动画在数据量大时禁用；首屏图表可见时间（INP 前）≤1.5s，交互帧率 ≥50fps；图表导出图片 ≤2s；WebGL/Canvas 渲染（大图）优先于 SVG |
| 页面级 Core Web Vitals（CI Lighthouse/Playwright 测量，桌面中端机，mock 3G/4G 基线） | 首屏 LCP ≤2.5s（内网环境 ≤1.5s）、CLS ≤0.1、INP ≤200ms、首包 JS gzip ≤300KB（按路由懒加载，单个业务 chunk ≤200KB gzip）、字典/权限初始化阻塞请求 ≤2 个串行/并行；E2E 无控制台 error；组件单测覆盖率 ≥70%（shared-ui 核心组件 ≥80%） |
| 内存/泄漏 | 长时间停留（30min 滚动/图表切换）JS 堆增长 ≤20%；监听器/定时器/Worker/WebSocket 在卸载时清理；SSE 断线重连退避 2s→5s→10s→30s（与 03 §4.3 一致）；大列表筛选输入防抖 300ms |
| 可访问性/体验 | 表单错误定位、空态/加载态/无权限态/降级态统一；关键操作二次确认；危险操作明确文案；色彩对比度 WCAG AA；键盘可操作；i18n 不硬编码中文（含错误码映射） |

### 2.10 前端安全与数据展示约定

- 不在前端保存/展示敏感凭据；token 存储按现有安全基线（推荐内存 + HttpOnly refresh cookie，禁用 localStorage 长存 token 如旧系统有则迁移时改造）。
- 金额/百分比显示统一走 `shared-ui/utils/finance`（明确单位与精度，后端返回单位语义、前端不二次乘除；如旧接口需换算，只在边界适配层做并标注来源）。
- 下载/导出走统一带鉴权下载（一次性 token/Blob 流或预签名 URL），禁止在新窗口裸链暴露对象路径；CSV 导出防公式注入（以 `= + - @` 开头字段转义）。
- SSE/WebSocket 订阅按 `taskId` 校验权限，不在 URL 放敏感 token（用 HttpOnly cookie 或短时 ticket）。

### 2.11 过渡期新老共存代理路由规范（Nginx / 网关层）

**目标**：同一域名下，新前端（`risk-platform-ui` 静态站点）逐步接管页面与 API；未迁移页面与原 `/limitmanage`、`/sysBatchApi`、`/tool/**`、`/dataportal/**`、`/adapter/**` 等旧接口平滑共存，支持按模块/租户灰度与秒级回滚。旧容器/前端仍部署于原服务，不做源码侵入。

**Nginx 片段（规范要点，不写完整配置）**：

| 优先级（从上到下，遵守最长前缀/精确匹配 `=` 优先） | 路由规则 | 目标 | 说明/约束 |
|---|---|---|---|
| 0 | `location ^~ /api/v1/` | `risk-platform-backend`（网关/轻量或重型域服务） | 新后端唯一入口；`proxy_buffering off`（SSE/流）；`proxy_read_timeout` 按端点：普通 60s、导出/报表 300s、SSE 3600s 且 `X-Accel-Buffering: no`；`X-Request-Id`/traceparent 透传；上传 `client_max_body_size` 按配置 |
| 1 | `location = /api/v1/acl/ws` | heavy/gateway WebSocket | `Upgrade`/`Connection` 头透传；`proxy_read_timeout 3600s`；心跳 15s |
| 2 | `location ^~ /api/v1/stresstest/executions`（SSE 可能路径） | 同 0，开启关闭 buffering | 与后端约定 SSE 路径统一走 `/api/v1/acl/tasks/{taskId}/events/stream`，故仅在 ACL 处关闭 buffering |
| 3 | `location ^~ /limitmanage/` | 新旧双写灰度开关：默认旧 `limit_manage`（`http://limit-manage:xxxx/limitmanage/`）；按 `X-Rollout`/租户开关转发到 `risk-platform-backend` 对应 `/api/v1/...` 兼容层 | 仅迁移期存在；每个模块迁移完成 + 回归通过后按模块关闭旧路由；兼容层仅做协议转换（不复制业务逻辑）；响应头 `X-Served-By: legacy|new` 便于观测 |
| 4 | `location ^~ /sysBatchApi/` | `fxjx_batch`（旧）或 ACL 兼容转发（`/api/v1/acl/batch-jobs/...`） | 与 `fxjx_batch` 迁移批次同步切换；轮询接口加缓存/节流风险提示（旧前端 1s 轮询需限流） |
| 5 | `location ~ ^/(workflowservice|tool|system|ext_tool|smartbi)/` | 旧网关/`fin` 网关（现有规则）→ 新体系经 ACL/集成网关 | 新前端禁止新增调用 `/tool/**`；仅旧页面使用；逐步将 `fin` 调用收口到 `/api/v1/**` 业务契约 |
| 6 | `location ^~ /dataportal/apiManage/` | 旧 `jxdatamid` 兼容入口 → 迁移期代理到重型控制面/兼容层 | 旧前端请求 `POST /dataportal/apiManage/getPyResult` 共存；新前端改为 `/api/v1/stresstest/...` 等业务契约 |
| 7 | `location ^~ /adapter/` | 旧 adapter 管理端（仅内网/迁移期管理员白名单） | 迁移后下线；新管理端在 `datamid-admin` 的 `/api/v1/admin/...`；未迁移前限制来源 IP/角色 |
| 8 | `location ^~ /assets-legacy/`（旧 `ycweb` 构建产物挂载的独立路径） | 旧 `ycweb` 静态站点 | 新 UI 静态资源挂 `/`；旧页面通过新路由重定向或 iframe 禁止长期依赖；旧、新静态资源路径隔离避免 index.html 互相覆盖 |
| 9 | `location = /` / `location /` | 新 `risk-platform-ui` `index.html`（SPA history fallback: `try_files $uri $uri/ /index.html`） | 新路由接管根路径；未迁移页面重定向到旧路径（`/legacy/...` 或 `/assets-legacy/...`）；service worker 禁止缓存 `index.html` 之外的接口响应 |
| 10 | 健康/监控 | `/healthz`（Nginx）、上游 `/actuator/health` 仅内网 | 外部不暴露 Actuator/Prometheus；日志统一 requestId/traceId 透传 |

**共存切换与回滚规则**：

1. **入口级开关**：Nginx/网关注入灰度策略（按租户/用户/模块）`routeMode=new|legacy|shadow`；`shadow` 仅复制只读 GET 请求到新接口并比对（对账工具 §4 可消费）不影响响应。
2. **会话兼容**：过渡期新后端认证通过统一网关换取内部 token（或沿用现有 cookie 由适配层解析用户），前端不直接跨域携带旧 cookie 到新域名；旧新页面同域部署避免跨域；退出登录双向失效；Cookie `SameSite=Lax/Strict`、`HttpOnly`、`Secure`。
3. **API 兼容层禁止膨胀**：每个兼容端点必须有 `X-Deprecation-Date` 与负责人；只做数据映射不写业务分支；新功能只能落 `/api/v1/**`；旧新接口错误码兼容转换在兼容层完成（§2.3）。
4. **灰度验收**：按模块切片（先只读查询→导出→写入→异步任务→压测），每切片新老结果对账 PASS + 前端页面 E2E PASS + 指标（错误率/延迟/缓存命中）达标后扩大流量；出现 P0/P1 故障可 1 分钟内通过开关回滚到旧路由。
5. **清理门禁**：某模块旧路由连续 30 天流量=0 且无外部调用方记录，删除对应 Nginx 兼容段与旧服务实例；在 04 §1.4 批次 4 退出时全量清理；旧前端入口仅保留迁移清单内路径。

---

## 3. Phase 1 首期垂直冒烟样本锁定（必须具体到源码真实对象）

> 选样原则：四类样本串起 “ETL 入库 → SQL 单元模型取数 → Python 实时算子查询 → 压力测试异步执行并产出报告” 的完整数据链路；全部使用工作区可核对的真实对象（模型 code、API resource 名、控制器路径、表名、字段、真实业务参数示例），避免临时造数据导致“跑通但与生产语义脱节”。生产环境运行所需的运行时主键（如 `ADPT_INTERFACESOURCE.SOURCEID`、`ST_SCENE_CONF.SCENE_ID`、可用组合 `PORT_IDS` 当前值）在工作区没有数据种子，均在样本中明确标注 `[待人工补充：...]`，由实施/业务方在冒烟测试环境导出真实值填入，不自行编造。

### 3.1 冒烟样本 A：高频标准 `adapter` ETL 任务（数据库 → 数据库，证券基础信息日更）

| 项 | 锁定内容（源码证据） |
|---|---|
| 原任务名/配置定位 | 工作区 `adapter/.../jixuscripts` 仅有 `adpt_interfacesource` DDL（`mysql_adapter.sql`、`适配器建表脚本_Oracle.sql`）与空业务种子，无生产任务数据行；**生产原任务名/SOURCEID `[待人工补充：从生产 adpt_interfacesource 导出]`**。为 Phase 1 冒烟在测试库按生产同构克隆一条标准任务，建议以真实目标表命名冒烟任务名 `ADPT_SMOKE_DWD_AST_INFO`（写入 `ADPT_INTERFACESOURCE.SOURCENAME`），其配置字段全部来自真实字段集：`SOURCEID`(主键)、`SOURCENAME`、`SOURCEDESC`、`SOURCETYPE`、`CHANNELTYPE`、`DBSQL`、`TARGEDBTABLE`、`ACTIVESTATUS=1`、`AUTOFLAG/AUTOTYPE/AUTOTIME`、`BATCHEXEFLAG`、`DEPENDENCY=0`、`BACKUPFLAG=0`（详见 `InterfaceSource.java` 实体与 `adpt_interfacesource` DDL） |
| 源/目标数据源类型 | 源库：**MySQL**（`InterfaceConfig.mysql=12`，连接配置来自 `ADPT_DATASOURCE` 的 `CONNTYPE=12`）；目标库：**ClickHouse**（`InterfaceConfig.CLICK_HOUSE=16`，数据源表 `adpt_datasource`/`adpt_interfacecolconfig` 的 `mergeKey` 等标记控制）；通道类型 `dbType=1`（数据库）或 `dbsource=5`（数据源配置）二选一，冒烟固定 `dbType`/`dbsource` 使用现有适配器数据源（`adpt_datasource`），按任务配置为准 |
| 读取/加工/写入链路（真实类） | ① 调度/手动入口 `adapter` `control`：`ExecuteJixuAdapterController`/`ExecuteJixuAdapter.executeAdapterJob` 生成 `instanceId`，异步提交 `taskExecutor` 并写 `adpt_interfacelog` 轮询（`getInstanceResult`）；② 读取：`reader/ReadDBMySQL`（继承 `ReadDBAbstract`；分页 `onePageRecords=10000`、`fetchSize=10000`、前后总数/周期最大值一致性校验、`acceptFailedNum=3`），SQL 参数来自 `func/params/*` 与 `adpt_interfacecolconfig`；③ 加工：`service/InterfaceAssembleMsg.genMsg` 抽 base 列 → `service/InterfaceFieldsService.genAdvanceMsg` 执行 `ValidateDate/ValidateNumber/ValidateInteger` 与 `CalFuncRound`/`CalFuncNextBusinessDate` 等增强列 → `Filter*` 过滤（失败即任务失败/过滤计数，不静默丢行）；④ 目标写入：`dbexe/ExeClickHouseScripts`（或 `ExeMySQLScripts` 若目标 MySQL）：先写 `<target>_TMP`，校验临时表行数 = 读取成功行数，按 `mergeDelKey`（`InterfaceConfig.mergeDelKey=11`）先删、按 `mergeKey`/`mergeKeyNullEnable`（`10`/`14`）合并更新后插入，`IS_MODIFY` 跳过人工修改行；⑤ 编排：`service/impl/DataServiceCenter.importData`（读-算-写-提交/回滚-子适配器 `dependency`/`depNoDataGoFlag`-备份-后置类 `afterCallClass`）；⑥ 目标表：真实 `DWD_AST_INFO`（`Test.java` 给出真实完整列清单，如 `SEC_ID/EXTERNAL_ID/DATASOURCE_TYPE/VDATE/MDATE/SEC_ABBR/SEC_NAME/SEC_TYPE/WIND_TYPE/FC_TYPE/INDUSTRY_* /START_DATE/END_DATE/CCY/COUNTRY/_SIGN/...`，ClickHouse 侧 `_sign`/`CollapsingMergeTree` 合并语义） |
| 幂等清理键/重试语义 | ① `mergeDelKey`（`ADPT_INTERFACECOLCONFIG.COLTYPE=11`）：先按配置的复合键删除目标旧数据（如业务约定 `SEC_ID+VDATE`，由任务配置列决定，冒烟以生产同构配置为准）；② `mergeKey`/`mergeKeyNullEnable`（`10`/`14`）：按业务主键合并；③ `_TMP` 行数校验不一致即回滚/失败重试（`acceptFailedNum=3`）；④ 周期增量节点由 `paramsCycleType=12` 写 `ADPT_INTERFACEPARAMSLASTMAX` 并在成功后提交/清理；⑤ 文件类任务以 `ADPT_ADAPTERUNIQUERUN` 防重，成功后删除记录；⑥ 调度/执行状态以 `ADPT_INTERFACELOG`（`SOURCEID/CURSTATUS/RESULTFLAG/STARTTIME/ENDTIME/SUCCESSNUM/FAILEDNUM/ERRORMSG`）与 `ADPT_JOBS_EXECUTE` 为准；⑦ 目标数据核对以 `DWD_AST_INFO` 中 `SEC_ID+VDATE` 唯一、`_SIGN=1` 有效行、无重复/漏行、总行数=成功读取数-过滤数为准 |
| 冒烟验收（样本 A） | 固定测试业务日期（如平台日 T）与固定源数据快照：New `adapter`（通过新 `jxdatamid` 流水线 SPI）重放同配置一次 → 与旧 adapter 执行输出逐行对账（§4）；重复执行两次结果幂等（行数/主键集合/关键金额字段一致）；故障注入（目标临时表行数不一致、源连接抖动、取消）验证回滚/重试/状态终态正确；耗时基线 ≤旧实现 1.2 倍且峰值内存/连接数不高于旧实现 |

### 3.2 冒烟样本 B：典型 SQL 单元模型（流动性资产比例模型）

| 项 | 锁定内容（源码证据） |
|---|---|
| 原模型标识 | `liq_asset_ratio_ptl_md`（真实 `model_code`，源于 `fin_indicators/indicators/中台数据模型导出sql.ipynb` 中 `model_codes = ['liq_asset_ratio_sec_md','liq_asset_ratio_ptl_md']`；被 `fin_indicators/indicators/inds_function/multi_port_liq_dis_agg.ipynb` 以 `get_data_model_instance('liq_asset_ratio_ptl_md', {...}).query_model_data()` 真实调用；对应 `JXD_DATAMODEL_SINGLE`（`MODEL_CODE/MODEL_NAME/READ_DB_TYPE/WRITE_DB_TYPE/...`）、`JXD_DATAMODEL_FIELD`、`JXD_DATAMODEL_READINFO`、`JXD_SINGLEMODEL_PARAMS` 元数据表） |
| 底层数据库类型 | 模型读库类型由生产元数据 `JXD_DATAMODEL_SINGLE.READ_DB_TYPE` / `JXD_DATAMODEL_READINFO.DBTYPE` 指定；工作区无该模型元数据种子 `[待人工补充：生产 JXD_DATAMODEL_SINGLE/JXD_DATAMODEL_READINFO 记录]`。其数据来源为持仓/资产维表与流动性标签计算，工作区默认数据中台查询面向 ClickHouse（`fin_indicators/configs/config.json` 开启 `USE_COMPLEX_MODEL=True`、CK 查询批量/线程参数；`limit_manage`/`fxjx_batch` 同库 ClickHouse `BASE` 数据源承载 `tag_*`/`dwd_*` 结果）；冒烟前必须用生产元数据确认 `READ_DB_TYPE`（若为 MySQL 则在方言插件目标内验证），不得在测试中假设。 |
| 入参特征（真实调用） | 输入参数 `PORT_IDS`（String，逗号分隔，真实示例来自 notebook：`0800099C91,1100099C88,1801ZQ0204,1801ZQ0244,2001LQ0001,2101AI0002,2101AL0015,2101DN0002,2201XD0001`）、`DATA_DATE`（Date，示例 `2022-08-31`）、`IN_SEC_TAGS`（String 数组/逗号列表，默认 `一级流动性资产,二级流动性资产,三级流动性资产,四级流动性资产,五级流动性资产`，`FuncParam` 声明见 notebook `get_params_desc_list`）；参数特征：多值 `IN` + 单一业务日期 + 枚举数组，属典型 SQL 单元模型参数绑定；支持 02 §4.2 的 `{param}` 命名占位与 `sqlFields[a,b]`/`sqlFields[*]` 动态投影（旧实现证据见 02 样本 1 与 `DataSourceServiceImpl`） |
| 典型输出结构 | 从下游 notebook 的真实处理代码反推：`PORT_ID`（组合代码）、`PORT_NAME`（组合名称）、`MANAGERS`（投资经理，注意旧代码 fallback 列名写成了 `MAMAGERS`，冒烟须确认生产字段真实名）、`DEAL_DEPT`（投资部门）、`SEC_TAG`（流动性资产标签：一级～五级流动资产等）、`RAT`（占比，数值）；下游 `pivot(index=[PORT_ID,PORT_NAME,MANAGERS,DEAL_DEPT], columns=SEC_TAG, values=RAT)` 后重命名为 `LA_LV1..LA_LV5`。因此 SQL 单元模型原始输出为长表 `(PORT_ID, PORT_NAME, MANAGERS, DEAL_DEPT, SEC_TAG, RAT)`，冒烟对账以长表为主、透视宽表校验派生比例汇总 `sum(RAT)=1`（按端口按日，空标签处理按样本配置） |
| 模型执行入口/契约落点 | 旧：`DataSourceServiceImpl.getModelResult` →（Feign/直连）`POST /robot_tool/query_model_data`；新：`ModelExecutionSpi`（02 §4.2）`POST /api/v1/platform/models/{modelCode}/query`（参数名/分页/`maxRows` 按 02 3.2 `ExecutionContext`）；元数据 CRUD 在 `datamid-admin`；缓存命名空间建议登记 `model_result`（按 `tenantId+bizDate+modelCode+paramsDigest`），下端受 `MASTERDATA`/TAG 批次失效事件控制 |
| 冒烟验收（样本 B） | 固定 `DATA_DATE=2022-08-31` 与上述 9 个真实 `PORT_IDS` 快照：旧 SQL 模型查询 vs 新 SPI 执行结果列/类型/行数/数值对账 PASS（§4）；空 `PORT_IDS`/空结果返回空表（列头保留或按契约空集，不得报 SQL 错）；`IN_SEC_TAGS` 顺序不影响结果（集合语义）；`sqlFields` 投影注入/缺参校验/安全拒绝测试通过；并发 20 次同参查询命中缓存（若启用）且结果一致 |

### 3.3 冒烟样本 C：`fin` 实时查询接口（压力测试风险因子试算）

| 项 | 锁定内容（源码证据） |
|---|---|
| 原 `getPyResult` 调用场景 | 风险因子试算（压力测试 Tab 敏感度分析），前端页面 `ycweb/src/pages/pressureTestTab/sensitivity/riskFactors.vue`、`SensitivityAll.vue`、`SensitivityOne.vue` 调用 `getPyResult(params, "PRM_ST_0004_FXYZ_API")`（前端备选路径 `POST /dataportal/apiManage/getPyResult`）；后端导出接口 `POST /limitmanage/riskfactorcalc/riskFactorCalcExport` → `RiskFactorCalcController.exportExcel` → `RiskFactorCalcServiceImpl.exportResultList(PyParamsDto)` → `JxdatamidClient.getPyResult` → `jxdatamid` `/apiManage/getPyResult` → `PyClient`（`query_ind_libs`/`query_ind_class`/`runApiReport` 按 `CJC_VIEW.APP_PARAMS`/`appType` 路由；该 API 的 resource 名称在 `RiskFactorCalcServiceImpl` 调用中透传 `pyParamsDto.resource=PRM_ST_0004_FXYZ_API`） |
| 方法/协议标识 | 旧协议 `POST /apiManage/getPyResult`（`jxdatamid`），入参 `PyParamsDto{resource, paramMaps, curUser}`（03 §3.2 映射表）；新协议经 ACL/业务契约：`POST /api/v1/stresstest/risk-factors/query`（同步轻量，归 `fin-online`，超时 30s 默认）与 `POST /api/v1/stresstest/risk-factors/export`（导出强制异步，走 `fin-heavy`，03 §5 路由表）；权限码 `stresstest:risk-factor:query/export` |
| 入参样本（真实字段） | 前端导出调用（`riskFactors.vue` 实际发送）：`resource="PRM_ST_0004_FXYZ_API"`；`paramMaps` 含 `OLD_YIELDS:[{K_POINT, YIELD},...]`、`NEW_YIELDS:[{K_POINT, YIELD},...]`（收益率曲线旧/新关键点与收益率）、`exportFlag="1"`、`DATA_DATE`（系统平台日，`sysDate`）、`END_DATE`（同平台日）、`SYS_ID="cebweb"`、`PORT_IDS`（当前选择的组合代码逗号串，来源 `store.state.setting.PORT_IDS`）；`curUser` 由后端/网关根据登录态注入（新契约不接受前端伪造，ACL 内部转为旧 `curUser`）；`paramMaps` 必填 `OLD_YIELDS/NEW_YIELDS/DATA_DATE/PORT_IDS`，`exportFlag/END_DATE/SYS_ID` 默认值按业务填充 |
| 典型输出结构 | 旧 `PyResultData`：`code="0"` 成功、`status=true`、`message`、`root: List<Map<String,Object>>`（每行按组合，含 `PORT_ID`、`PORT_NAME`、以及指标库前缀列 `default_ind_lib.NV_LOSS_RATE`（净值下跌比率）、`default_ind_lib.NV_LOSS`（净值变化金额）、`default_ind_lib.TRIAL_NET_ASSET`（试算净资产）、`default_ind_lib.TRIAL_NAV`（试算单位净值）、`default_ind_lib.NET_ASSET`（原净资产）、`default_ind_lib.NAV`（原单位净值）等，`RiskFactorCalcServiceImpl` 直接读取这些真实键）；`ind_name_list`（指标名称/顺序列表，前端 `getApiColumns(data.ind_name_list, ...)` 用于动态列）；新契约输出：`ApiResponse<RiskFactorResultView{rows: [... camelCase fields? 保留旧指标 key 兼容映射?], indicators: [...], businessDate, unitMeta}]>`——**新契约建议输出结构化列元数据（`indicatorCode/name/unit/labelType/decimalScale`）+ 行对象 key 仍以 `default_ind_lib.*` 原始指标码映射表登记**，由契约测试确认映射无损 |
| 数值/单位换算注意点（对账红线） | `RiskFactorCalcServiceImpl` 导出时真实做了单位换算与舍入：`NV_LOSS_RATE` 先 `round(6位,HALF_UP)` 再 `×100` 转百分比保留 `4` 位；`NV_LOSS/TRIAL_NET_ASSET/NET_ASSET` 除以 `100000000`（亿元）保留 `2` 位；`TRIAL_NAV/NAV` 保留 `4` 位（`BigDecimal.valueOf(Double.valueOf(...))`，新实现必须全程 `BigDecimal`，避免 double 中转误差）；对账工具必须按“原始返回（未换算）与展示/导出换算后”两层分别对账（见 §4） |
| 冒烟验收（样本 C） | ① 同步查询：以真实 9 个 `PORT_IDS`+固定 `DATA_DATE` 与曲线点 `OLD_YIELDS/NEW_YIELDS` 调用旧 `/apiManage/getPyResult` 与新业务查询，返回行/指标码/值按 §4 对账 PASS；响应 P95 ≤ 旧实现 P95（且满足 03 在线超时 30s、行数/字节上限）；② 导出：旧 `riskFactorCalcExport` 与新异步导出文件数值/格式/行列一致；③ 非法/缺参、超时、上游 `code≠0` 错误映射验证（`40002/40004`），日志无敏感信息；④ 同一参数 2 次查询缓存命中且数据变更事件后失效（04 §4.3） |

### 3.4 冒烟样本 D：压力测试异步场景（净值压力测试 `st_test` 全链路）

| 项 | 锁定内容（源码证据） |
|---|---|
| 原配置/执行入口 | ① 配置：新压测配置域 `stresstestconf`（`stresstestconf/stsceneconf` 情景配置、`SceneTemplateController` 模板与维度、`StIndTemplateController` 输出指标、`StLiqCoef` 流动性系数、`stclassinfo` 资产分类；配置表 `ST_SCENE_CONF/ST_SCENE_TEMPLATE/ST_SCENE_TEMPLATE_DTL/ST_PARA_CONF/ST_LIQ_COEF/ST_CLASS_INFO/ST_IND/ST_IND_TEMPLATE_MAP/ST_CUSTOM_TAG` 等）；② 执行校验：`POST /limitmanage/stressTestExecute/execute`（`StressTestExecuteController.execute` → `StressTestExecuteService.buildDtoInfo`），必填入参：`baseDate(yyyy-MM-dd)`、`portfolioIds`（逗号串）、`testName`（不可重复，校验 `StressTestExecuteMapper.stressTestNameCount`）、`sceneId`、`executeAsync`、`penetrateType`；服务端以 CK 查 `StressTestExecuteMapper.queryNetAsset` 校验组合在基准日净资产非空（为空返回 `code="300"` + 空组合列表）；③ 异步提交（前端 `newPressureReport/components/ReportCreat.vue` 真实流程）：校验成功后由前端生成 `test_id = 当前用户 userid + '-' + baseDate 去横线 + '-' + 当前毫秒后 5 位`，调用 `POST /limitmanage/stReport/saveStHisSceneParam`（保存历史参数，参数 `{test_id,test_name,scene_id,base_date}`）、`GET /limitmanage/stReport/handlerIndOverLimit`（启动超限计算异步轮询）、`POST /tool/run_method/stress_test_base`（`args{port_ids,scene_id,base_date,execute_async,test_name,PENETRATE_TYPE,test_id,remark}` → `fin` notebook `ptl_stress_test.ipynb`，落表 `st_stress_scene`/`tag_st_asset_ind_value`/`tag_st_port_ind_value`/`tag_st_port_ind_value_exp`）；新架构对应提交 `POST /api/v1/stresstest/executions`（ACL 生成/校验幂等键，返回 `AsyncReceipt{taskId,testId,state:QUEUED}`） |
| 典型耗时特征 | 由源码实测约束：① `StReportService.handlerIndOverLimit` 使用 `ScheduledExecutorService.scheduleAtFixedRate(1s 初始, 2s 周期)` 轮询状态，`CompletableFuture.get(3, HOURS)` 为单轮询上限（最多 3 小时）；② 配置 `fin` 侧 `GUNICORN_TIMEOUT=1800s`、`API_EXECUTE_TIME_OUT=1800s`、`BATCH_EXECUTE_TIME_OUT=3600s`；③ 旧 `stresstestmanage` `CrdRisksExecute001` 同步存储过程通常秒~分钟级，而新 `st_test` 压测多组合全资产穿透常为 **分钟~小时级**（因此必须异步+队列+分块进度，03 §4/§5 压测超时 3h）；④ 典型冒烟规模：1~3 个组合、单基准日、标准情景，单次评估数分钟内；记录旧/新耗时、内存、CK 写入行数基线 |
| 进度拆分节点 | 统一 `phase` 映射（03 §4.3）：`PENDING_SUBMIT`（校验/幂等命中）→ `QUEUED`（ACL 重算队列/并发槽位等待）→ `VALIDATE`（基准日/组合净资产/情景/模板/参数校验）→ `READ`（取持仓/资产/曲线/系数数据，含穿透，对应 fin `st_test` 取数阶段）→ `CALC`（情景冲击、信用/市场/流动性压力测算，对应 `st_stress_scene.EXE_STATUS='02'` 期间）→ `WRITE`（写结果表 `tag_st_asset_ind_value/tag_st_port_ind_value/tag_st_port_ind_value_exp` + 更新 `st_stress_scene.EXE_STATUS` 为 `01` 完成/`03` 失败）→ `REPORT`（`stReport` 报告组装、`handlerIndOverLimit` 超限识别，`EXE_STATUS`/报告查询可见）→ `terminal`（`SUCCEEDED`/`FAILED`/`TIMEOUT`/`CANCELLED`）；对外通过 `GET /api/v1/acl/tasks/{taskId}/events/stream`（SSE）或 `/api/v1/acl/ws` 推送 `ProgressEvent{seq,phase,progress,message}`；旧接口轮询 `GET /limitmanage/stReport/handlerIndOverLimit`（2s）在过渡期兼容，新前端不再直接轮询 |
| 数据/状态核对 | 输入：真实生产可用 `sceneId` `[待人工补充：从 st_scene_conf/fuzzySelectScene 导出]`、组合 `portfolioIds`（测试库存在净资产非空组合，`StressTestExecuteMapper.queryNetAsset` 可验证）、`baseDate`=平台日快照、`testName` 唯一；输出核对表：`ST_STRESS_SCENE`（`EXE_STATUS`、`START_TIME/FINISHED_TIME` 等，按实际 DDL）、`STT_STRESS_TEST`（若旧流程对账用 `st` 时）、`TAG_ST_ASSET_IND_VALUE`、`TAG_ST_PORT_IND_VALUE`、`TAG_ST_PORT_IND_VALUE_EXP`；`test_id` 幂等键规则采用 03 §4.2（同一幂等键非终态或 30 分钟内返回已有任务，不再依赖前端生成 `test_id`）；取消通过 `POST /api/v1/acl/tasks/{taskId}/cancel` 验证 `CANCELLING→CANCELLED` 与部分数据告警 |
| 冒烟验收（样本 D） | ① 校验接口：缺参/重名/组合净资产为空分别返回 10xxx/64xxx 且不产生脏任务；② 异步提交：重复点击/并发相同参数仅产生 1 个 `taskId`；③ 正常执行：SSE 收到 `snapshot→progress(多阶段)→terminal(SUCCEEDED)`，事件 `seq` 单调、断线 `Last-Event-ID` 可续；终态时间与结果表可见时间 ≤2s 内一致；④ 旧新对账：同一 `sceneId/baseDate/portfolioIds` 下旧页面执行（`stress_test_base`）与新 ACL 执行产出的 `TAG_ST_*` 行/数值按 §4 PASS；⑤ 失败/超时/取消演练：终态、事件、缓存失效（04 §4.3 `STRESS_TEST_BATCH`）、错误码映射符合规范；⑥ 性能：3 个组合典型规模中位耗时 ≤ 旧实现 1.2 倍，进度更新间隔 ≤2s，无 OOM/连接泄漏 |

---

## 4. 新老结果自动化对账验收标准（金融精度红线）

### 4.1 对账工具输入/输出规范（工具：`risk-platform-backend/tools/reconciliation-tool` + `tools/contract-tests`）

**总体流程**：夹具准备（冻结数据快照/业务日期/租户/登录态）→ 分别执行旧系统与新系统（或读取归档结果）→ 规范化（空值/日期/排序/类型/单位）→ 结构与数值比对 → 差异分级 → 生成报告与门禁退出码 → 归档基线。工具本身不产生业务数据、不改库；允许在隔离测试环境运行。

**输入规范（目录/清单）**：

| 输入项 | 必填 | 说明 |
|---|---|---|
| `manifest.json`（用例清单） | 是 | 每条用例：`caseId`（唯一，如 `SAMPLE-C-RISK-FACTOR-BASE`）、`sampleType`（`ADAPTER`/`SQL_MODEL`/`FIN_QUERY`/`STRESS_ASYNC`/`CONTRACT`）、`title`、`oldSource`（`{kind:http|sql|file|table, endpoint|query|path|table, params}`）、`newSource`（`{kind:contract|http|file|table, endpoint, params}`）、`dataSnapshotRef`（快照/版本/业务日期/租户）、`keyColumns[]`、`orderSensitive`（bool，默认 false）、`compareMode`（`SET`/`ORDERED`/`AGGREGATE`）、`toleranceProfile`（见 4.2）、`expectedDiffs[]`（预期为已知修复/可接受差异的规则）、`owner`、`tags[]` |
| 快照/夹具 | 是 | `snapshots/<snapshotId>/`：冻结的输入库表导出（Parquet/CSV/JSON 规范化格式，带行数与 SHA-256）、旧/新结果文件、外部 mocked 依赖响应（如 `fin`/`fxjx_batch` 离线录制）、业务日期与平台日设置；必须带 `metadata.json`（采集时间、版本、git commit、样本 ID、行数、schema hash） |
| 契约定义（Schema） | 是 | 每类样本的期望列定义：`columns[{name, logicalType, precision, scale, nullable, unit, percentEncoding, category}]`；`category` 取 `AMOUNT`/`NAV`/`RATE`/`RATIO`/`RISK_METRIC`/`COUNT`/`PRICE`/`DATE`/`STRING`/`ID`/`BOOLEAN`（决定容差）；可由旧系统 DDL/返回结构生成并经人工评审冻结 |
| 运行参数 | 是 | `--mode=baseline|verify`、`--report-format=json,md,html`、`--fail-on=BLOCKER`（默认）、`--max-warn-ratio`（尾差占比阈值）、`--seed`（如有随机需固定）、`--timezone=Asia/Shanghai`、`--locale`、`--trace-window`（异步轮询上限） |
| 旧/新输出采集 | 是 | 支持 HTTP 响应录制（JSON/Excel/CSV/文件流）、数据库查询导出、表级快照；输出文件需保留原始格式 + 规范化中间格式；异步任务需记录任务提交/终态/事件序列与结果表快照时间点（同一业务日期、同一平台日、同一租户） |

**输出规范**：

| 输出物 | 内容 |
|---|---|
| `report.json`（机器可读，规范 Schema） | `runId`、`startedAt/finishedAt`、`environment`、`gitCommit(old/new)`、`summary{totalCases,passed,blocked,warned,skipped,structuralErrors,numericMismatches,knownBugDiffs,precisionTails}`、`cases[]{caseId,status(PASS|WARN|FAIL|SKIPPED),structural{missingColumns,extraColumns,typeMismatches},rows{old,new,matched,unmatchedOld,unmatchedNew,duplicates},diffs[]{level(BLOCKER|KNOWN_LEGACY_BUG_FIX|ACCEPTABLE_PRECISION_TAIL),column,key,oldValue,newValue,delta,deltaRel,tolerance,ruleRef,ticket},timings,hash}`、`gate{result(PASS|FAIL),blockers,approvedKnownBugs,unapprovedTails,exitCode}` |
| `report.md` / `report.html`（人工评审） | 摘要、阻断项清单（优先）、差异明细（可折叠）、精度尾差统计、已知修复确认清单、复现命令、快照/SHA 链接 |
| 规范化数据文件 | `normalized/old/*.jsonl`、`normalized/new/*.jsonl`（字段排序稳定、类型/空值规范、日期 ISO、BigDecimal 字符串）与 schema 校验结果，便于二次分析 |
| 退出码 | `0`=全通过（仅有允许的尾差且在阈值内）；`1`=有 WARN 未超阈值（CI 可配置为通过但告警）；`2`=存在 BLOCKER 或未批准的 KNOWN/TAIL；`3`=配置/采集/工具错误（不得被误判 PASS）；`4`=不完整（缺少必要输出/超时） |
| 归档 | 每次执行归档 `report.json` + 快照 hash + git commit + 用例版本，保留 ≥ 2 年；基线版本变更需评审签字（见 §5） |

### 4.2 字段结构、类型与金融数值精度容差标准

**结构一致性检查（先于数值比对，任一不通过直接 BLOCKER）**：

1. 列集合：旧结果的所有业务列必须在新结果中存在且语义一致（列名映射在 schema 契约显式声明，不许静默改名）；新增列（仅新系统）“必须非空默认或明确声明为新增字段且不破坏旧列语义”→ 可接受但记录；**缺列/多出旧系统没有的必填冲突列→ BLOCKER**；结果列顺序不敏感（除非 `compareMode=ORDERED_COLUMNS` 特定报表按列顺序展示，需单独校验列顺序）。
2. 类型兼容：规范化逻辑类型必须一致；允许的兼容升级：旧 `INT`→新 `DECIMAL(18,0)`（无损）、旧 `VARCHAR` 存日期→新 `DATE`（可解析且格式统一）；**禁止降级**：旧 `DECIMAL`→新 `DOUBLE/FLOAT`、旧 `DATE`→无时区时间戳丢失时区语义、旧高精度→新低精度（按 schema `scale` 比较为 BLOCKER）；数值用十进制字符串规范比较（禁止用 JS `Number`/float 直接比较，工具内部用十进制库）。
3. 行数/键：`oldRows/newRows` 必报；主键映射后集合差异必须是 BLOCKER（允许业务声明过滤条件导致空集一致的情况需在 manifest 显式 `emptyEquivalent=true`）；重复主键在任一方的存在→BLOCKER（除非该样本声明 `AGGREGATE` 且重复为业务预期，需给出重复键计数与聚合前后对账）。

**金融数值容差表（按字段 `category` + `toleranceProfile`；`vOld`/`vNew` 为十进制值，`abs=|vNew-vOld|`，`rel=abs/max(|vOld|, |vNew|, 1×10^-scale 最小单位)`；判定满足 `abs ≤ absTol` **或** `rel ≤ relTol`；工具先用 `HALF_UP` 按声明输出精度对齐后比较；容差配置写入 schema 并经双方确认，禁止比对时临时放宽）**：

| category | 典型字段/场景（真实样本举例） | 建议内部/输出精度 | 默认绝对容差 `absTol`（对齐后） | 默认相对容差 `relTol` | 附加红线/说明 |
|---|---|---|---|---|---|
| `AMOUNT` 金额（元/本币） | 市值、净资产、盈亏金额、`default_ind_lib.NV_LOSS`（原返回为元，除以 1e8 转亿元展示）、`FULL_MV`、`NET_ASSET` | 内部计算 ≥ 6 位小数，展示/输出 2 位（亿元展示 2 位） | `0.01`（按输出单位；亿元展示为 `0.0001` 亿元≈1 万元，等价元 `0.01` 不可直接混比，须先统一到元） | `1e-9`（核心阈值/限额字段可收紧为 `0` 或 `1e-12`，由 profile 指定） | 先按 schema 单位换算到最小单位再比较（元/万元/亿元换算因子 1/10^4/10^8 显式声明）；禁止 `double` 中转；`-0.00` 归一为 `0.00`；超容差为 BLOCKER |
| `NAV` 净值/单位净值 | 单位净值、累计净值、试算净值 `TRIAL_NAV/NAV`（样本 C，展示 4 位） | 内部 ≥ 8 位，输出 4 位 | `0.0001` | `1e-9` | 净值是份额定价基础，展示位对齐后只允许 `≤1` 个最小单位尾差；超过即 BLOCKER |
| `RATE` 收益率/利率（小数或 %） | 曲线收益率 `YIELD`、到期收益率、年化收益率、`NV_LOSS_RATE`（现金额比率，旧导出 `round6*100` 保留 4 位 %） | 小数内部 ≥ 10 位，展示 6~8 位（% 展示 4 位） | 小数 `1e-8`；以 `%` 表示时 `1e-6`（%=0.01bp） | `1e-8` | 字段 schema 必须声明 `percentEncoding: decimal | percentValue`，禁止 0.05 与 5% 混比；收益率为关键监管/业绩指标，超过即 BLOCKER |
| `RATIO` 占比/权重/比例 | 流动性资产占比 `RAT`、配置比例、集中度占比、持仓占比 | 内部 ≥ 10 位，输出 6~8 位 | 小数 `1e-8`；`%` 表示 `1e-6` | `1e-8` | 份额比例合计类另加 `sum=1（或100%）` 闭合校验，闭合误差 ≤ 行数×absTol 且不得为 0 行 |
| `RISK_METRIC` 风险指标 | 久期、凸性、Beta、VaR/预期损失、波动率、压力测试净值下跌幅度（轻度/中度/重度 `CR_NV_FALL_LIGHT/MIDDLE/HEAVY` 等）、风险因子敏感度 | 内部 ≥ 10 位，输出 4~8 位（按 schema） | 久期/Beta/波动率 `1e-4`；VaR/损失金额按 `AMOUNT` 处理；无量纲风险比率 `1e-6` | `1e-8` | 风险指标直接用于限额与压力结论：超出容差一律 BLOCKER；压力测试结果 `TAG_ST_*` 与 `riskfactor` 数值按此列；空结果不得用 0 代替（见 4.3） |
| `PRICE` 价格/行情/系数 | 债券价格、估值全价、汇率、流动性系数、情景参数 | 内部 ≥ 8 位，输出 4~6 位 | `1e-4`（价格按报价最小单位，schema 可声明 0.0001）；汇率 `1e-6` | `1e-9` | 行情类若旧系统来自实时源需同一快照时间戳，否则夹具冻结；换算系数（基准日/行情源）必须显式记录 |
| `COUNT` 计数/行数/标识 | 记录数、成功/失败/过滤数、排名 `IND_RANK`、页码、版本号、主键 `PORT_ID/SEC_ID/TEST_ID` | 整数/字符串精确 | `0` | `0` | 精确相等；无容差；字符串大小写/前后空格按规范化规则处理（ID 不去除内部空格） |
| `DATE` 日期/时间 | 基准日 `DATA_DATE/BASE_DATE`、起止日期、`START_TIME/FINISHED_TIME`、平台日 | 日期 `yyyy-MM-dd`；时间戳 ISO-8601（Asia/Shanghai） | 日期 `0`（同日）；时间戳 `0`（或允许采集抖动 `≤1s` 仅用于运行耗时字段，业务时间戳不允许） | — | 日期缺失/格式不可解析为 BLOCKER；时区按 `Asia/Shanghai` 规范，不接受 GMT 误标 |
| `STRING`/`BOOLEAN`/枚举 | 名称、状态码、场景/情景代码、标签名、币种、`EXE_STATUS`、`EXIT_STATUS` | 精确（按 schema 可选 `trim`/大小写不敏感） | — | — | 枚举值按业务字典映射（如旧 `EXE_STATUS 01/02/03` 映射新 `SUCCEEDED/RUNNING/FAILED`），映射表需在用例 schema 冻结；未映射值 BLOCKER |

**对账层与展示换算层分离**：旧接口返回的原始值（如 `RiskFactorCalcServiceImpl` 读到的 `NV_LOSS_RATE/NV_LOSS/TRIAL_NET_ASSET/TRIAL_NAV`）与旧导出 Excel 中换算后的字符串（`×100` 转 `%`、`/1e8` 转亿元、`round HALF_UP`）必须作为两个独立 compare case；新实现必须做到：原始层精度不降级（建议全程 `BigDecimal`），展示转换规则与原规则逐字段核对并经业务确认；若新实现修正了旧 double 精度误差，按 §4.4 `KNOWN_LEGACY_BUG_FIX` 流程登记并证明修正方向。

### 4.3 空值、零值、NaN/Infinity、日期格式与行排序归约规则

| 归约项 | 规则（对账工具在规范化阶段强制执行，原始输出保留） |
|---|---|
| null / 缺失键 / 空串 | 区分：`字段缺失`（JSON key 不存在）与 `null` 与 `""` 三者分别计数；**默认不视为等价**：`null ≠ 0`、`null ≠ ""`；仅当 schema 明确 `nullEquivalent` 规则（如展示层旧代码 `colName2==null → 0.0` 的默认值，需在用例 `expectedDiffs` 中登记为已知兼容）才可按配置等价并记入 `KNOWN_LEGACY_BUG_FIX`/`COMPAT_DEFAULT`；集合结果为空（0 行）与仅返回列头：按接口契约声明 `emptyResultFormat` 统一后比较（旧/新空结果规范化为“0 行+相同列集合”）；字符串仅按 schema 指定 `trim` 归约，不得默认 trim 所有字段 |
| 零值 / 负零 | 数值零统一为规范十进制串 `"0"`（`-0.0`→`"0"`）；`0` 与 `null` 不因“默认值”自动等价，按 schema 声明；零值参与比率计算时按 4.2 公式避免除零（分母用 `max(..., 最小单位)`）；空字符串与零不可混 |
| NaN / Infinity / 非有限数 | 任何业务响应中出现 `NaN`/`Infinity`/`-Infinity`/`1e309` 等非有限数 → **结构/数据 BLOCKER**（金融数据不应输出非有限数）；工具若遇到旧系统确实输出 `NaN`/`Infinity`（如浮点除零），先按 schema 的 `legacyNonFinitePolicy` 记录并映射为待修复缺陷（`KNOWN_LEGACY_BUG_FIX` 候选，需经审批，不得静默当相等）；JSON 解析必须启用非有限数检测（禁止默认宽松解析吞掉） |
| 日期/时间格式 | 日期统一解析为 `LocalDate`（`yyyy-MM-dd`）；时间戳统一解析为带时区的 `OffsetDateTime`/`ZonedDateTime`（`Asia/Shanghai`）；旧接口接受的多种格式（`yyyyMMdd`、`yyyy-MM-dd HH:mm:ss`、epoch millis、`toDate` 返回 `YYYY-MM-DD`）在规范化阶段按 schema `datePatterns[]` 显式声明解析并统一输出 ISO 格式；无法解析或超出合理年份范围（如 1900–2100）→ BLOCKER；业务日期与生成时间戳区分，生成时间戳字段（`createTime` 等）默认不参与值对账（manifest `ignoreColumns` 显式列出并记录）；时区错误（UTC 被当 Asia/Shanghai）按日期差 1 天判 BLOCKER |
| 行排序与对齐 | 默认 `compareMode=SET`：双方按 `keyColumns[]` 声明的业务主键排序后按集合对齐；`keyColumns` 必须来自业务契约（如 SQL 模型样本用 `[PORT_ID, SEC_TAG]`；风险因子用 `[PORT_ID]`；压力测试结果按表主键声明）；多键排序时数值按十进制类型排序而非字符串字典序；主键重复→按 4.2 规则判定；无业务键的聚合/汇总报表可声明 `AGGREGATE` 模式：按 `groupBy` 聚合后比较 `sum/count/min/max` 原始明细保留在报告附注；`ORDERED` 模式仅用于顺序有业务含义的报表/曲线点序列（如 `OLD_YIELDS/NEW_YIELDS` 按 `K_POINT` 升序校验顺序）；null 排序位置（NULLS FIRST/LAST）不参与默认比较，除非输出本身是排序结果契约 |
| 多结果集/多 Sheet | 每个 Sheet/页/结果集分别形成子 case，caseId 组合 `caseId#sheetName`；缺失 Sheet/页按缺列 BLOCKER；文件类对比同时比较 Sheet 名集合、表头、数据行、样式/公式不做强校验但数值/类型/行数必须一致（若导出模板格式为契约则另加模板校验） |
| 精度/舍入归约 | 双方值先由字符串/十进制解析为高精度十进制，按 schema `outputScale` 执行 `HALF_UP` 舍入后再比对（模拟业务最终可见精度）；对于内部计算差异但展示精度一致的记为 `ACCEPTABLE_PRECISION_TAIL`（仅当舍入前差额 ≤ 容差上限且展示结果相同）；禁止先把旧值截断到新精度再比较来掩盖新精度不足 |
| 字符集/编码 | 统一 UTF-8；旧导出 GBK/CSV BOM 在采集层转 UTF-8，保留原始文件；中文列名/值按规范化 NFC（Unicode）比较；全角/半角空格按 schema 规则，默认不去除业务文本内部字符 |

### 4.4 差异分级判定标准（门禁规则）

| 级别 | 判定条件（满足任一） | 处置/审批 | 对门禁影响 |
|---|---|---|---|
| **BLOCKER（阻断级误差）** | ① 结构差异：缺列、类型不兼容/降级、行数不一致（非声明）、主键缺失/重复、空集与非空不一致；② 必需字段 `null/non-null` 不一致、出现 NaN/Infinity；③ 数值差异超出 4.2 容差（按最严 applicable category；金额/净值/收益率/占比/风险指标超容差均为 BLOCKER）；④ 状态/枚举/日期语义错误；⑤ 新结果比旧结果精度降低或口径未声明改变；⑥ 安全/权限/租户隔离类返回不一致（如多返回其他组合数据）；⑦ 幂等/重复执行结果不一致；⑧ SDK/CLI/API 错误码与契约不符 | 不允许豁免；修复后重跑至 PASS；记录到阻断问题单（必填根因、影响范围、回归用例） | 直接 FAIL（exit 2），禁止合入/上线 |
| **KNOWN_LEGACY_BUG_FIX（已知老系统 Bug 修复确认）** | 差异由 01～04 已登记的老系统缺陷修复导致，且新值方向正确（如旧字段参数键错配导致取空值、旧 `null` 被静默当 `0`、旧浮点精度/舍入缺陷、旧 SQL 语法错误修正、旧多写/错写数据修正、旧状态映射 `PENDING`→新 `QUEUED` 等）；必须满足：① 登记 `ticketId` + 修复说明 + 影响字段/样本 + 旧值/新值期望；② 有新旧对照单元测试/回放证据；③ 业务 owner、架构、测试三方评审通过（写入基线 `approvedKnownBugs`） | 只能“预期且批准”通过；未批准的差异一律降为 BLOCKER；批准记录随报告归档；不得用“已知 Bug”掩盖新引入问题（需能定位到具体 01-04 缺陷编号/提交） | 若批准→通过并在报告单列统计；未批准→FAIL |
| **ACCEPTABLE_PRECISION_TAIL（可接受精度尾差）** | ① 差异仅来自展示精度舍入/浮点尾数/计算顺序（如 `sum` 次序、并行聚合）且舍入后值在 4.2 `absTol/relTol` 内；② 差异率（差异行数/总行数）≤ manifest 阈值（默认 ≤0.1%，且绝对值差异行 ≤20 行/用例）；③ 差异不涉及核心红线字段（核心红线字段列表：监管阈值判定结果、超限/预警标识、金额为 0 与极小值边界、净值为份额定价的字段、收益率为 0 边界；这些字段 `absTol` 可为 0 或更严 profile，默认不允许尾差）；④ 抽样复核显示差异稳定（重复执行同一差异集合，不是不确定随机） | 记录统计与样本行；输出 WARN 报告；无需逐行审批但需在基线评审中确认；若新增尾差字段/比例超阈值，须评审；重复执行差异不稳定→升级 BLOCKER | 阈值内 PASS（exit 0 或 1 依配置），阈值外 FAIL；不改变红线字段定义需通过基线变更流程 |

**门禁通过判定（伪规则描述，不写实现）**：一个用例 PASS 当且仅当 `BLOCKER=0`、`KNOWN_LEGACY_BUG_FIX` 全部在批准清单且证据齐全、`ACCEPTABLE_PRECISION_TAIL` 在阈值内且不触碰红线字段、结构/类型/行数检查全通过；一整套基线（样本 A~D + 关联契约用例）全部 PASS 才允许对账门禁放行。**对账修正方向原则**：对旧系统 Bug 的“修复”必须在新系统通过契约/单元测试证明是**纠正**而非绕过测试；旧系统保持只读，不允许为了对账通过反向修改旧代码/旧数据。

**典型样本差异预判/已知修复登记（供基线首次运行评审）**：

| 样本 | 可能出现的差异类型 | 初始分级建议 | 处理要求 |
|---|---|---|---|
| A 适配器 `DWD_AST_INFO` | 旧 `ReadDBMySQL.createPeriodSQL` 方言分页缺陷若冒烟覆盖到；`_TMP` 行数一致校验与 `IS_MODIFY='N'` 跳过语义；CK `_sign` 折叠后有效行差异 | 旧分页缺陷若影响结果→KNOWN_LEGACY_BUG_FIX（需 02 文档缺陷编号）；其余结构/行数差异→BLOCKER；舍入尾差→TAIL（仅非红线字段） | 先验证旧实现正确行数，再确认新实现逐行一致；不允许新实现静默过滤/补行 |
| B SQL 模型 `liq_asset_ratio_ptl_md` | `MAMAGERS` vs `MANAGERS` 列名差异（旧 notebook fallback 笔误）；`IN_SEC_TAGS` 顺序导致行顺序差异；`RAT` 百分比小数/百分值口径；空结果列头 | 列名差异：若生产真实列名为 `MANAGERS` 且新契约采用真实列名→KNOWN_LEGACY_BUG_FIX（登记）；若双方列名不一致→BLOCKER；行序差异→SET 模式忽略；`RAT` 口径按 schema 统一后比较 | 以生产 `JXD_DATAMODEL_FIELD`/READINFO 元数据确认真实列名与 `RAT` 单位后再冻结 schema |
| C `PRM_ST_0004_FXYZ_API` | 旧 `RiskFactorCalcServiceImpl` 用 `Double.valueOf` 中转导致超长小数尾差；`NV_LOSS_RATE` round6×100 与不同 round 顺序；`null→0.0` 默认；`code "0"` vs 新响应结构 | double 精度尾差在容差内→TAIL（若 `NV_LOSS_RATE` 为红线则收紧 profile）；`null→0` 若无契约声明→BLOCKER；旧结构到新结构化响应由适配层转换，字段映射缺失→BLOCKER | 原始层与导出层分别建 case；对 `TRIAL_NET_ASSET` 等除以 1e8 的展示值使用相同换算后再比；新实现必须用十进制计算 |
| D 压力测试 `STT_SCENE/TAG_ST_*` | `test_id` 生成方式差异（前端时间戳 vs ACL 幂等键）；执行时间戳/耗时字段差异；状态码 `02→01` vs 新状态机；部分写入/取消后数据 | `test_id`/时间戳/耗时列列 `ignoreColumns`（同时校验格式与唯一性/时序单调）；状态映射按 03 §4.1 冻结映射比较；部分写入差异若因取消/失败→按状态机预期视为已知差异需登记；结果表数值行差异→按数值红线 | 对账用同一业务日期 + 相同输入组合/情景；异步完成后再快照结果表；进度事件序列另建时序用例（seq 单调/阶段完备，不要求旧系统有） |

---

## 5. Phase 0 总准出检查表（Gate）

### 5.1 文档与契约（A 组）

| # | 检查项 | 证据/验收标准 | 通过（人工打勾） |
|---|---|---|---|
| A1 | 01～04 已生成并评审 | 四份文档在 `docs/phase0/` 存在且版本记录完整；评审会纪要/签字登记 | ☐ |
| A2 | 05 勘误清单全部确认并回写/挂接 | §0 E1～E15 每条有 owner、回写状态；01～04 中冲突表述已修正或链接本文 | ☐ |
| A3 | 术语/域名/状态枚举/事件名/缓存 Key/响应错误码统一 | §1.2 与 §2.3/2.4 的规范冻结；无“旧码透出/新名混用”遗留（Code Review 检查表） | ☐ |
| A4 | 02 SPI 契约冻结验收 C1～C11 全部通过或登记豁免 | 02 §6.1 清单已签字；`[待人工补充]` 项有责任人与截止日期（§5.6） | ☐ |
| A5 | 03 ACL/隔离/缓存回调契约冻结 | 03 §6.4 验收清单通过；`jxdatamid-acl` 模块落位到蓝图；`fin`/`fxjx_batch` 资源隔离配置模板评审通过 | ☐ |
| A6 | 04 归域/表主权/缓存规范落地映射 | 43 模块归域 0 遗漏；17 张多写表收口计划与批次 1-4 退出条件签字；缓存清单/Key/TTL 评审通过 | ☐ |

### 5.2 工程蓝图（B 组）

| # | 检查项 | 证据/验收标准 | 通过 |
|---|---|---|---|
| B1 | 后端 `risk-platform-backend` 目录树/模块依赖规则批准 | 本文 §2.1 经架构评审；POM parent/BOM、`kernel-api`、`jxdatamid-acl`、contracts/base/domain/boot 目录骨架在 Phase 1 首个仓库初始化提交中被采用（允许空模块/仅 POM 占位与门禁脚本） | ☐ |
| B2 | 包命名、统一响应、错误码分段、URL 规范冻结 | §2.2/2.3/2.4 经前后端/DBA/测试联合评审；OpenAPI 模板/错误码枚举清单评审通过 | ☐ |
| B3 | 轻/重启动装配方案通过可执行验证 | `light` 单进程启动与 `heavy` 拆分装配的配置校验器、切换/排空规则（02 §4.4.3）通过演练（可用最小骨架验证）；无硬编码 IP/Eureka/Nacos 依赖 | ☐ |
| B4 | 架构静态门禁 G1～G12 接入 CI | 门禁脚本/ArchUnit 规则集在仓库可跑，对“故意违规样本”能失败、对合法骨架通过；合并保护开启 | ☐ |
| B5 | 前端 `risk-platform-ui` Monorepo/路由权限/性能指标冻结 | §2.7～2.10 评审通过；`shared-ui`/`datamid-admin`/`risk-portal` 骨架初始化；虚拟滚动/图表性能基线工具与阈值接入 CI | ☐ |
| B6 | 新老共存代理路由方案评审通过 | §2.11 Nginx 路由表、灰度/回滚/清理门禁经运维评审；测试环境完成旧/新路由互通验证（含 SSE/WebSocket、cookie 会话） | ☐ |

### 5.3 黄金样本（C 组）

| # | 检查项 | 证据/验收标准 | 通过 |
|---|---|---|---|
| C1 | 四类黄金样本对象锁定且无歧义 | §3 A（adapter `DWD_AST_INFO`）、B（`liq_asset_ratio_ptl_md`）、C（`PRM_ST_0004_FXYZ_API`）、D（新压测异步 `st_test` 链路）的真实标识/路径/表/字段与工作区源码一致；`[待人工补充]` 运行时主键（生产 `SOURCEID/SOURCENAME`、`SCENE_ID`、`PORT_IDS` 当前有效组合、模型元数据行）由实施方在冒烟环境导出并回填到夹具 manifest | ☐ |
| C2 | 冒烟环境与数据快照就绪 | 冻结测试库快照（业务日期/租户）、旧/新可调用、`fin`/`fxjx_batch` 外部依赖可控/可 mock；脱敏数据不包含生产敏感信息 | ☐ |
| C3 | 样本验收脚本/命令可复现 | 每个样本有基线运行命令、耗时/资源记录、对账报告产物；旧/新结果均已归档 | ☐ |
| C4 | 垂直链路贯通预期通过 | Phase 1 完成首条垂直链路（旧 ETL/样本 A → SQL 模型样本 B → fin 查询样本 C → 压测样本 D）并产出对账报告 PASS（允许已批准的 Known Fix/精度尾差） | ☐ |

### 5.4 对账基线与金融精度（D 组）

| # | 检查项 | 证据/验收标准 | 通过 |
|---|---|---|---|
| D1 | 对账工具 I/O 与报告 Schema 冻结 | §4.1 输入 manifest/输出 report/退出码经评审；工具可在 CI 与本地运行；报告可复现、带快照 hash/git commit | ☐ |
| D2 | 类型/精度容差标准评审通过 | §4.2 各 category（金额/净值/收益率/占比/风险指标/价格/计数/日期等）容差表经业务+风险+财务+架构联合签字；红线字段清单确认（监管阈值/超限/定价净值/零值边界等）。**启动阶段可先以 `provisional` 临时基线（三方签字）放行，正式上线前转正**（见 §5.7/P7） | ☐ |
| D3 | 空值/NaN/日期/排序归约规则冻结 | §4.3 规则被实现为工具规范化模块并通过单元测试（含 null/0/NaN/Infinity/时区/边界/主键重复/空集用例） | ☐ |
| D4 | 差异分级与审批流程冻结 | §4.4 BLOCKER/KNOWN_LEGACY_BUG_FIX/ACCEPTABLE_PRECISION_TAIL 定义、审批表、证据要求、阈值（≤0.1% 尾差/红线不适用）经评审；已知修复候选清单（样本 A-D）登记且附 01-04 缺陷编号 | ☐ |
| D5 | 首次全量对账基线 PASS（Phase 1-B/上线前门禁，非 1-A 开工前置） | 样本 A～D 及关联契约用例对账报告 BLOCKER=0、Known Fix 全批准、尾差在阈值内且无红线字段尾差；报告归档并打基线标签 | ☐ |

### 5.5 组织/安全/环境（E 组）

| # | 检查项 | 证据/验收标准 | 通过 |
|---|---|---|---|
| E1 | 私有制品/依赖可复现（按阶段适用） | `batch-base:3.0.0.R`/`framework-core:3.1.0.R` 等私有制品补齐或替代方案确认（02 C11）；本地 `maven-repo`/`WEB-INF/lib` 策略明确；无 system scope 进入新工程。**该项仅阻断 `fxjx_batch`/`ycbatch` 相关模块开工，不阻断 Phase 1-A 骨架与底座**，按 P1 跟踪 | ☐ |
| E2 | 安全基线确认 | 新工程鉴权/权限码/脱敏日志/密钥管理/SSRF/上传/对外 `/interf/risk` 白名单收敛方案评审通过；旧 `.do` 绕过问题不复制；依赖漏洞扫描无高危阻断项 | ☐ |
| E3 | 环境与配额规划 | 轻/重部署资源配额（含 `fin` online/heavy、`fxjx_batch`、ACL worker）按 03 §5 评审通过；监控/日志/追踪/告警基线接入方案确认；回滚/降级演练通过 | ☐ |
| E4 | 变更与发布流程 | 新仓库分支保护、代码评审、`phase0-contract-freeze` 标签、基线/契约变更审批流程生效；老系统只读约束确认 | ☐ |
| E5 | 数据合规与归档 | 死亡表/实体/旧接口归档方案按 04 审批（含动态 SQL/外部消费人工确认）；敏感数据分类分级确认 | ☐ |

### 5.6 待人工补充项清单（Phase 0 收口仍需闭环，不阻塞蓝图；按阶段放行，阻断对应切片）

> 口径：本表事项按“必要性分级”管理——**不要求全部补齐才启动 Phase 1**；无资料阶段使用替代做法推进，待触及对应模块/环境前补齐。所有项保留责任角色与状态跟踪，未补齐项不得默认视为已验收。

| # | 事项 | 文档来源 | 必要性/影响范围 | 能否暂缓 | 最晚需要时点 | 暂无法提供时的替代做法 | 责任角色（建议）/状态 |
|---|---|---|---|---|---|---|---|
| P1 | `batch-base:3.0.0.R` / `framework-core:3.1.0.R` / `framework-data` 私有制品或源码补齐 | 01、02、03 | `fxjx_batch` 改造/编译与 `acl-fxjx-batch` 适配需要；不影响新后端骨架与 `fin` ACL（HTTP 对接现有服务） | 可暂缓 | 开始改造 `fxjx_batch` 或实现 `acl-fxjx-batch` 时（Batch 4/批处理切片前） | ACL 单测使用 HTTP 契约桩/录制响应；新工程不引入旧私有制品，不编译 `fxjx_batch` | 架构/制品库管理员 ☐ |
| P2 | 生产 `FXJX_BATCH` 真实日终任务名/`jobId=50` 映射、`SYS_BATCH_*` DDL 与 Writer/回调语义 | 01、03 | 仅 `ycbatch` 批处理迁移与回调事件接入需要 | 可暂缓 | `domain-stresstest`/批处理批次（Batch 4）前 | 按 03 号文档契约字段与 mock 回调事件先行；不直连未确认的批处理表 | 限额研发/DBA ☐ |
| P3 | Python `fin-framework`/`fin-baseline-py` 源码与 `fin-indicators` 生产模型元数据（`JXD_DATAMODEL_SINGLE/READINFO/FIELD`、`JXD_SINGLEMODEL_PARAMS`）特别是样本 B 的 `READ_DB_TYPE` 与真实字段名 | 03、05 §3.2 | 影响样本 B/C 的“真实结果对账”；不阻塞工程骨架、SPI/ACL 桩、契约测试与 mock 冒烟 | 部分暂缓 | 执行真实垂直冒烟（样本 B/C）与真数据对账前 | 先用已录制的旧结果/固定夹具驱动新 SPI 与对账工具，字段按 02 契约与样本脚本生成；缺字段名/库类型处保持 `[待人工补充]` 不猜测 | 算法组/DBA ☐ |
| P4 | 生产 `ADPT_INTERFACESOURCE` 真实标准任务（`SOURCEID/SOURCENAME/COLS 配置`）用于样本 A；生产 `ST_SCENE_CONF.SCENE_ID` 与可用 `PORT_IDS` 用于样本 D | 05 §3.1/3.4 | 仅真实环境跑样本 A/D 需要；任务结构、表、字段、DDL 已从源码确认 | 可暂缓 | 冒烟环境执行样本 A/D 前 | 测试库按 `adpt_interfacesource` DDL 克隆标准任务（样本 A）；按 `st_scene_conf` 约束构造合法情景/组合（样本 D）；补齐后替换夹具 | 实施/业务/DBA ☐ |
| P5 | 未知外部依赖：Oracle `PKG_CREDIT_STRESS_TEST` 源码/目标库、GBase/DB2 存量需求、HDFS 需求、Gateway 对旧路径路由与节点拓扑（`OLAP_IPS_KEY`/`BATCH_PY_IPS_KEY` 实际值）、`fin_indicators` 部署方式与健康探针、凭据治理（`config.json`/`user.keytab`） | 01、02、03 | 影响旧资产下线、部署路由与安全接入；不影响本地/测试环境新骨架开发 | 可暂缓 | 对应旧接口迁移、测试/生产环境联调与上线前 | 新工程用配置占位符/环境变量，不触碰这些旧能力；凭据使用测试环境独立密钥；节点列表用本地 stub 模拟 | 运维/安全/架构 ☐ |
| P6 | 疑似死表归档需要动态 SQL 审计与 DBA/外部消费确认（143 张）、`kill` 类 45 张活跃表重建核对、17 张多写表收口截止日 | 04 | 只影响主数据/监控/压测域迁移（Batch 2–4）；不影响 Phase 1-A 骨架与 base/kernel | 可暂缓 | 各域迁入新实体/Mapper 前（Batch 2–4） | 先按 04 号文档白名单建本域最小干净实体；旧表保持只读；归档前再做动态 SQL 审计；多写表先按“单写 owner + 过渡双写开关”开展 | DBA/业务域 owner ☐ |
| P7 | 对账红线阈值与 Known Legacy Bug 初始批准清单需业务/风险/财务/架构/测试联合签字；样本 schema（列/类型/精度/单位/主键/忽略列）冻结 | 05 §4 | **不建议长期悬空**：金融精度红线需业务/风险/财务确认；不阻塞工程骨架，但阻断财务数值类接口验收与正式对账基线 | 可“临时评审后暂缓” | 财务类计算接口合入前及首次正式对账前；建议在 Phase 1-B 开始前给出临时确认 | 采用本文 §4.2/§4.3 默认容差与归约规则作为**临时基线**，由架构+测试+业务代表签字并标注 `provisional`；正式阈值补齐后回归，禁止开发自行放宽；Known Bug 清单先列候选（§4.4）待批 | 业务+风险+架构+测试 ☐ |
| P8 | 旧版 `stresstestmanage` 下线窗口、旧表 `stt_scene*` 归档、`msgnotification` 下线与 `roundrobin` 删除确认 | 04、05 | 属于退场/清理工作，不影响新域建设 | 可暂缓 | 批次 4/旧页下线前 | 旧模块冻结新增写入，只读兼容；新压测域独立建设 | 产品/架构 ☐ |

### 5.7 冻结结论与启动 Phase 1 的判定规则（分阶段放行）

**核心原则**：Phase 0 的**契约冻结与 Phase 1 开工**不要求 P1–P8 全部到位；把“门禁”拆为“开工门禁（阶段 1-A）”与“阶段性门禁（1-B/1-C）”，未提供项按上表替代做法推进并在触及前补齐。

| 阶段 | 目标/范围 | 必须满足的 Gate | 针对 P1–P8 的前置要求 | 放行结论 |
|---|---|---|---|---|
| **Phase 1-A：骨架与底座开工**（可在契约冻结后立即开始） | 仓库初始化、Maven 模块骨架与门禁 G1–G12、`jxdatamid-spi`/`kernel-api`、`risk-platform-contracts`、`risk-platform-base`、缓存/队列/ACL 脚手架、前端 `risk-platform-ui` Monorepo/`shared-ui` 初始化、对账工具骨架与 mock 夹具 | A 组全部通过 + B 组全部通过 + C1 通过 + D1～D4 规范评审（允许临时基线，见 P7）+ E2/E3 方案确认 | **无 P1–P8 硬前置**；仅要求 P1–P8 均有责任人与计划时间登记；P7 若尚未正式签字须有 `provisional` 临时确认 | **可正式启动编码**（无需等待 P1–P8 补齐） |
| **Phase 1-B：垂直冒烟（真实数据）** | 样本 B/C 真实 `fin`/SQL 模型冒烟、样本 A 流水线骨架冒烟（可先 mock 环境后真环境）、样本 D 压测 ACL 状态机/SSE 冒烟 | C2/C3/C4 对应样本就绪 + D5 对账（可按样本分批，先样本 B/C 后 A/D）+ 1-A 成果 | 需要 **P3**（模型元数据/字段确认，样本 B/C）、**P4**（样本 A/D 真实任务/情景/组合）、**P7**（临时或正式阈值签字；红线条目不可开发自行放宽） | 样本级逐项放行；未到位的样本允许用夹具/mock 完成接口联调，但不得宣称真数据冒烟通过 |
| **Phase 1-C：业务域迁移 Batch 2–4** | 主数据/监控/业绩域迁移（Batch 2–3）、压测与批处理域迁移（Batch 4）、旧版退场 | 04 §1.4 各批次退出条件 + 对应域对账基线 PASS | 批次 2–3 前需要 **P6**（死表/多写表收口与白名单确认）；批次 3/压测前需要 **P5** 中的部署/路由与凭据配置；批次 4 前需要 **P1、P2、P5、P8** | 按 04 §1.4 逐批放行 |
| **上线前** | 生产灰度/切换 | E 组全部（E1 随涉及 `fxjx_batch` 的切片生效）+ 安全/依赖扫描 + 回滚演练 + 对账报告归档 | **P1–P8 全部闭环**（含正式 P7 签字定稿） | 允许上线 |

**契约冻结条件**：A 组全部通过 + B 组全部通过 + C1/C2 通过 + D1～D4 通过（P7 可先以 `provisional` 临时确认并经责任方签字）+ P1～P8 全部有责任人与明确计划时间（不要求内容已提供）→ 在 `risk-platform-backend`/`risk-platform-ui` 初始仓库打标签 `phase0-contract-freeze-v1.0`，登记本文件（§0 勘误+§1 术语+A/B/C/D 组规范）为基线 1.0；此后契约变更走 §5.4/§5.5 E4 的基线变更审批（PR + 影响分析 + 对账回归）。

**Phase 1 开工放行判定**：满足上表 **Phase 1-A** 行即可启动骨架与底座编码；建议启动顺序为：骨架与门禁（G1–G12）→ `jxdatamid-spi/kernel-api` 最小纵向切片 → 对账工具/夹具骨架（样本 B/C mock）→ Phase 1-B 真实冒烟（按 P3/P4/P7 到位顺序解锁样本 B/C、A、D）→ 其余域按 04 §1.4 批次迁移。**P1–P6、P8 中暂无法提供的事项不得阻塞 1-A**，在风险台账登记后等涉及对应模块时补充；P7 若长期未定，最大影响是财务数值类接口无法通过最终验收，因此应优先取得临时签字版本。

**阶段风险登记与升级规则**：任一 P 项在“最晚需要时点”前 5 个工作日仍无责任方答复/计划，升级到架构委员会决策（可选降级方案/替代实现/延期该切片），不得以“资料缺失”为由在无审批情况下放宽精度红线或跳过对账门禁。

**签字栏（人工）**：架构负责人 ______ 日期 ______；后端负责人 ______ 日期 ______；前端负责人 ______ 日期 ______；测试负责人 ______ 日期 ______；DBA/运维 ______ 日期 ______；业务/风险代表 ______ 日期 ______。
