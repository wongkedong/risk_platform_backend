# Phase 1 — TASK 1：4 模块骨架、架构门禁、`datamid-spi` 与 `risk-ext-api`

> **所属阶段**：Phase 1（前置基座，所有后续 Task 的编译与门禁依赖）
> **前置依赖**：无

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 初始化 `risk-platform-backend` 父 POM 与 4 个标品 Maven 模块：`datamid-spi`、`datamid-plugins`、`risk-ext-api`、`risk-app`。
2. 配置 `risk-app` 使用 Spring Boot `PropertiesLauncher` 打包（支持 `-Dloader.path=./ext` 外挂扩展）与 `--app.role=all|biz|datamid|worker` 角色启动校验器。
3. 落地构建期静态门禁：Maven Enforcer（黑名单依赖拦截）+ ArchUnit / Spring Modulith 架构单元测试（校验 SPI 纯净度、零业务词、零老包、单向模块依赖）。
4. 完整实现 `datamid-spi` 纯 Java 契约接口与不可变值对象（Record/Enum）。
5. 完整实现 `risk-ext-api` 业务扩展点契约（`FeatureModuleDescriptor`、`AuthProviderExt`、`DashboardWidgetExt`、`EntityDeleteGuardExt`、`ApiResponse<T>`、5 位错误码枚举、`CacheEnvelope`、标准领域事件模型）。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写任何数据库方言实现、JDBC 连接池代码或 MyBatis Mapper（留给 TASK 2）。
- 不编写任何缓存/队列运行时实现或插件类加载器实现（留给 TASK 3）。
- 不编写 `fin`/`fxjx_batch` HTTP 客户端或 Controller（留给 TASK 4）。
- 不修改 `../legacy/` 下任何文件。

---

## 2. 涉及文件清单

所有路径均相对于新仓库根目录 `risk-platform-backend/`：
- **新增** `pom.xml`（父 POM：JDK 17、Spring Boot 3.5.x BOM、Spring Modulith BOM、Maven Enforcer 插件配置）
- **新增** `datamid-spi/pom.xml`（仅允许 `slf4j-api`）
- **新增** `datamid-spi/src/main/java/com/jxdatamid/spi/model/`（`PluginDescriptor.java`、`ExecutionContext.java`、`TabularResult.java`、`TaskState.java`、`AsyncReceipt.java`、`DataRecord.java`、`ProcessOutcome.java`）
- **新增** `datamid-spi/src/main/java/com/jxdatamid/spi/dialect/`（`DataSourceType.java`、`DataSourceConfig.java`、`DataSourceDialectSpi.java`）
- **新增** `datamid-spi/src/main/java/com/jxdatamid/spi/executor/`（`ModelEngineType.java`、`ModelSpec.java`、`ModelExecutorSpi.java`）
- **新增** `datamid-spi/src/main/java/com/jxdatamid/spi/etl/`（`EtlReaderSpi.java`、`EtlProcessorSpi.java`、`EtlWriterSpi.java`、`EtlWholeTaskSpi.java`）
- **新增** `datamid-spi/src/main/java/com/jxdatamid/spi/infra/`（`ResultCacheSpi.java`、`TaskQueueSpi.java`、`DistributedLockSpi.java`、`CacheEnvelope.java`）
- **新增** `datamid-plugins/pom.xml`（空壳，仅依赖 `datamid-spi` provided）
- **新增** `risk-ext-api/pom.xml`（依赖 `datamid-spi` 与 `jakarta.validation-api`）
- **新增** `risk-ext-api/src/main/java/com/jxrisk/ext/api/`（`ApiResponse.java`、`PageResult.java`、`ErrorCode.java`、`FeatureModuleDescriptor.java`、`AuthProviderExt.java`、`DashboardWidgetExt.java`、`EntityDeleteGuardExt.java`、`DomainEvent.java`）
- **新增** `risk-app/pom.xml`（配置 `spring-boot-maven-plugin` 使用 `ZIP` layout 即 `PropertiesLauncher`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/RiskPlatformApplication.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/config/AppRoleValidator.java`（校验 `--app.role` 与 `jxdatamid.infra.mode` 合法组合）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/web/GlobalExceptionHandler.java` & `CapabilityController.java`（暴露 `GET /api/v1/platform/capabilities`）
- **新增** `risk-app/src/main/resources/application.yml`
- **新增** `risk-app/src/test/java/com/jxrisk/app/ArchitectureGatesTest.java`（ArchUnit + Spring Modulith 静态门禁测试）

---

## 3. 详细技术规格

### 3.1 Maven Enforcer 黑名单规则
在父 POM 与 `datamid-spi/pom.xml` 中强制阻断以下坐标进入依赖树：
- 全局禁用：`org.apache.dubbo:*`、`com.alibaba:dubbo`、`com.hazelcast:*`、`net.sf.ehcache:*`、`org.ehcache:*`、`org.springframework.cloud:spring-cloud-starter-netflix-eureka*`、`com.alibaba.cloud:spring-cloud-starter-alibaba-nacos*`、`org.quartz-scheduler:*`，以及任何 `<scope>system</scope>` 依赖。
- `datamid-spi` 额外禁用：`org.springframework*:*`、`org.mybatis*:*`、`com.fasterxml.jackson*:*`、`com.mysql*:*`、`com.clickhouse*:*`、`org.postgresql:*`。

### 3.2 `datamid-spi` 核心契约约束
- **`TaskState`（8 态）**：`PENDING_SUBMIT`, `QUEUED`, `RUNNING`, `CANCELLING`, `SUCCEEDED`, `FAILED`, `CANCELLED`, `TIMEOUT`；提供 `boolean isTerminal()` 方法。
- **`ExecutionContext`**：不可变 `record`，包含 `executionId`, `traceId`, `tenantId`, `bizDate` (`LocalDate`), `batchNo`, `operatorId`, `params` (`Map<String, Object>`), `sqlParams` (`Map<String, Object>`), `maxRows`, `queryTimeoutMs`, `forced` (`boolean`)。
- **`TabularResult`**：包含 `List<ColumnMeta> columns`, `List<Map<String, Object>> rows`, `long totalRows`, `boolean truncated`, `Map<String, Object> metrics`。
- **`DataSourceDialectSpi`**：声明 `supportedType()`, `testConnection(config)`, `probeMetadata(config, sql)`, `queryReadOnly(config, sql, namedParams, offset, limit, maxRows)`, `batchWrite(config, writePlan)`。方法签名**严禁**出现 `java.sql.*` 类型。
- **`EtlReaderSpi` / `EtlProcessorSpi` / `EtlWriterSpi` / `EtlWholeTaskSpi`**：`Reader`/`Writer` 实现 `AutoCloseable`，按 `chunkSize` 分块流式读写；`EtlWholeTaskSpi` 作为复杂聚合（如老 `adapter` `GroupBasic`/`zipFields`）逃生舱，需声明 `executionScope = TASK_SCOPE` 与内存预算。
- **`ResultCacheSpi` / `TaskQueueSpi` / `DistributedLockSpi`**：`ResultCacheSpi` 必须支持 `CacheEnvelope` 读写、按前缀/标签 L1 淘汰、按命名空间 L2 淘汰及 `incrementEpoch(namespace)` L3 兜底。

### 3.3 `risk-ext-api` 契约与统一响应
- **`ApiResponse<T>`**：静态工厂 `ok(T data)`（`code="0"`）与 `fail(ErrorCode code, String detail)`；统一附带 `traceId` 与 `ISO-8601 (Asia/Shanghai)` 时间戳。
- **`ErrorCode`**：严格按 5 位分段定义枚举（`10001` 参数非法、`10409` 幂等冲突、`20001` 模型不存在、`20002` SQL 安全拒绝、`20003` 不支持方言、`20004` 模型循环引用、`30001~30004` ETL 异常、`40001~40005` `fin` ACL 异常、`50001~50003` 批处理异常、`80001` 缓存降级、`90000` 系统异常）。
- **`FeatureModuleDescriptor`**：`record(String moduleId, String name, String version, List<String> requiredModules, boolean enabled)`；`CapabilityController` 汇总所有注册的 `FeatureModuleDescriptor` Bean 供 `GET /api/v1/platform/capabilities` 返回。

### 3.4 `--app.role` 与 `PropertiesLauncher` 规则
- 支持 `app.role` 取值：`all`（默认，轻量单进程全量启动）、`biz`、`datamid`、`worker`。
- `AppRoleValidator` 在应用启动阶段（`ApplicationRunner` 或 `EnvironmentPostProcessor`）校验：当 `jxdatamid.infra.mode=light` 且 `app.role != all` 时，拒绝启动并打印明确错误提示（防止轻量单机缓存/队列在多进程模式下误用导致数据不一致）。

---

## 4. 依赖与防回归约束

- 本 Task 为初始骨架，无前序代码回归风险，但必须确保 `ArchitectureGatesTest` 成为后续所有 Task 的强制 CI 守门员。
- ArchUnit 必须包含“零金融业务词扫描”测试：扫描 `datamid-spi` 下所有类名、字段名、枚举常量，命中禁用词（`portfolio`、`limit`、`stresstest`、`fivelevel`、`risk`、`brinson`、`campisi`）即测试失败。
- ArchUnit 必须校验全仓库零 `com.jixu.*`、`com.joyintech.*`、`com.cebwm.*` 导入。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T1-01 | 正常 | 执行全量 `mvn clean verify` | 4 个模块编译通过，打出 `risk-app.jar`，Enforcer 与 ArchUnit 全部通过 |
| T1-02 | 正常 | 以默认 `--app.role=all --jxdatamid.infra.mode=light` 启动 `risk-app.jar` | 启动成功，请求 `GET /api/v1/platform/capabilities` 返回 `code="0"` 与已激活模块列表 |
| T1-03 | 异常/边界 | 以 `--app.role=worker --jxdatamid.infra.mode=light` 启动 | `AppRoleValidator` 阻断启动并输出非法模式组合提示 |
| T1-04 | 边界/门禁 | 检查 `datamid-spi` 依赖树 | 仅含 JDK 与 `slf4j-api`，无任何 Spring/JDBC/Jackson/老框架传递依赖 |
| T1-05 | 异常/门禁 | 在 `datamid-spi` 临时添加一个含 `portfolioId` 字段的类或引入 `spring-core` | `ArchitectureGatesTest` 或 `mvn enforcer:enforce` 立即失败报错 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 4 个 Maven 模块与门禁全部就绪，`risk-app.jar` 使用 `PropertiesLauncher` 打包且可正常启动响应健康检查与能力清单接口。

### 可执行验收命令
```bash
# 1. 全量编译、Enforcer 依赖黑名单校验与 ArchUnit 架构门禁测试
mvn clean verify

# 2. 验证 datamid-spi 纯净度（检查输出中不含 spring/mybatis/jdbc/jackson）
mvn dependency:tree -pl datamid-spi

# 3. 验证 PropertiesLauncher 打包产物（应包含 PropertiesLauncher 启动器类）
jar tf risk-app/target/risk-app-*.jar | grep PropertiesLauncher

# 4. 启动轻量模式冒烟并验证 capabilities 端点
java -jar risk-app/target/risk-app-*.jar --app.role=all --jxdatamid.infra.mode=light --server.port=18080 &
curl -s http://localhost:18080/api/v1/platform/capabilities
```