# Risk Platform Backend

## 1. 项目定位与目录结构

`risk-platform-backend` 是 Risk Platform 的后端平台仓库，已完成 Phase 1（数据中台微内核、方言与 SQL 模型、ETL 轻量队列、ACL 防腐层）与 Phase 2（统一 BCrypt + JWT 认证、合并 RBAC、机构/字典/双表平台日/用户偏好/下载中心等公共底座）。项目采用 **4 个核心标品模块 + 2 个独立工具工程** 的结构，由 `risk-app` 打包为单个可执行 JAR，通过 `PropertiesLauncher` 支持 `-Dloader.path=./ext` 客户外挂包加载。

```text
risk-platform-backend/
├─ datamid-spi/                  # 核心模块 1：数据中台 SPI 契约（零框架、零业务词）
│  └─ src/main/java/com/jxdatamid/spi/   # dialect / etl / executor / infra / model
├─ datamid-plugins/              # 核心模块 2：内置方言与 ETL 插件（MySQL / ClickHouse / 样本 A）
├─ risk-ext-api/                 # 核心模块 3：客户扩展点 SPI、ApiResponse、ErrorCode、领域事件
├─ risk-app/                     # 核心模块 4：Spring Boot 可执行应用（含 platform / datamid / acl）
│  ├─ src/main/java/com/jxrisk/app/
│  │  ├─ platform/               # auth、rbac、org、dict、bizdate、preference、download、cache、config、web、export、event
│  │  ├─ datamid/                # datasource、model、etl、plugin、queue、security、api
│  │  ├─ acl/                    # task、fin、batch、callback、inbound、log、api
│  │  └─ features/               # 垂直切片：masterdata（主数据域）、integration（集成与导入导出域）、monitoring（风险监控域）、fivelevel（五级分类域）、threelist（三单管理域）、performance（绩效归因与组合分析域）、stresstest（压力测试域）
│  └─ src/main/resources/
│     ├─ application.yml
│     └─ db/                     # Flyway 基线脚本与 phase2_task1_auth_seed.sql
├─ tools/
│  ├─ ext-smoke-sample/          # ./ext 客户外挂冒烟样板（独立打 JAR，不打入 risk-app.jar）
│  └─ reconciliation-tool/       # 金融精度自动化对账 CLI（夹具与 Schema 位于 fixtures/）
├─ docs/                         # Phase 0/1/2 规格与基线资料
├─ ext/                          # 运行期客户外挂目录（*.jar 不入库）
├─ plugins/（运行期创建）         # 运行期数据中台外部插件目录（按需创建）
└─ pom.xml                       # 父 POM：依赖管理与 Maven Enforcer 禁止依赖门禁
```

模块间单向依赖红线：`datamid-spi` ← `datamid-plugins` / `risk-ext-api` ← `risk-app`；`risk-app` 内 `platform`、`datamid`、`acl` 之间保持单向依赖并通过 Spring Modulith 无环校验。`tools/*` 不反向污染 `risk-app.jar`。

## 2. 环境要求

| 组件 | 要求 |
| :--- | :--- |
| JDK | 17（`maven.compiler.release=17`；更高版本 JDK 编译时需保证 source/target 17） |
| Maven | `3.8+` |
| 数据库 | MySQL 8.0（默认业务库 `cebrisk`，需包含 Phase 1 基线表与 Phase 2 平台表） |
| 可选组件 | ClickHouse（仅使用 ClickHouse 方言/折叠写入时需要）；算法节点与批处理服务按环境接入 |
| 中间件约束 | 默认轻量模式使用 Caffeine 本地缓存 + 数据库任务表队列，不依赖 Redis / Dubbo / Hazelcast / Ehcache / Nacos / Quartz（父 POM 的 Enforcer 规则会阻断被禁止依赖） |

基线 DDL 位于 `docs/phase0/cebrisk.sql`（及 `docs/phase0/cebrisk_2.sql` 口径），发布前由 DBA 按环境初始化。

## 3. 本地一键启动步骤

```bash
cd F:\company\risk-platform-backend

# 1) 全量构建、单测、架构门禁与打包
mvn clean package

# 2) 初始化数据库表结构后，按需执行测试/初始化管理员 BCrypt 种子脚本
#    脚本：risk-app/src/main/resources/db/seed/phase2_task1_auth_seed.sql
#    说明：该脚本不会随 Flyway 自动执行，由部署方在目标库手工执行并改为交付口令。

# 3) 轻量单进程启动（默认 --app.role=all，--jxdatamid.infra.mode=light，端口 8080）
java -jar risk-app/target/risk-app-1.0.0-SNAPSHOT.jar \
  --app.role=all --jxdatamid.infra.mode=light --server.port=8080
```

启动后验证：

```bash
curl -s http://127.0.0.1:8080/api/v1/auth/captcha
```

应返回 `ApiResponse` 且 `code="0"`，`data` 包含 `captchaId`、`imageBase64`、`expiresInSeconds`。若请求受保护接口未携带有效 Bearer Token，返回 HTTP 401 与错误码 `70001`。

多角色启动说明（`--app.role` 取值 `all|biz|datamid|worker`）：

- `jxdatamid.infra.mode=light`（默认）：本地缓存/队列为单进程模式，**只允许 `--app.role=all`**；若使用 `biz`/`datamid`/`worker` 等非 `all` 角色，`AppRoleValidator` 会在启动阶段拒绝并输出非法模式组合提示。
- 多角色拆分必须显式切换 `--jxdatamid.infra.mode=heavy`，例如：

```bash
java -jar risk-app/target/risk-app-1.0.0-SNAPSHOT.jar --app.role=biz --jxdatamid.infra.mode=heavy
```

带客户外挂包启动：

```bash
java -Dloader.path=./ext -jar risk-app/target/risk-app-1.0.0-SNAPSHOT.jar \
  --app.role=all --jxdatamid.infra.mode=light
```

前端 `risk-platform-ui` 开发服务器默认将 `/api` 代理至 `http://127.0.0.1:8080`；生产环境由 Nginx 托管 SPA 并反代 `/api/v1/**`（见前端仓库 `deploy/nginx/risk-platform.conf`）。

## 4. 核心配置/环境变量表

所有配置均可通过 Spring Boot 标准方式覆盖（命令行 `--key=value` 或环境变量，环境变量名为配置键的大写下划线形式）。生产密钥与数据库口令必须由部署环境注入，禁止提交明文。

| 配置键 | 环境变量示例 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `server.port` | `SERVER_PORT` | `8080` | HTTP 服务端口 |
| `app.role` | `APP_ROLE` | `all` | 角色：`all` / `biz` / `datamid` / `worker` |
| `jxdatamid.infra.mode` | `JXDATAMID_INFRA_MODE` | `light` | `light` 仅允许 `all`；多角色拆分使用 `heavy` |
| `jxdatamid.metadata.jdbc-url` | `JXDATAMID_METADATA_JDBC_URL` | `jdbc:mysql://127.0.0.1:3306/cebrisk?...` | 平台元数据库连接 |
| `jxdatamid.metadata.username` | `JXDATAMID_METADATA_USERNAME` | `root` | 元数据库账号 |
| `jxdatamid.metadata.password` | `JXDATAMID_METADATA_PASSWORD` | 空 | 元数据库口令（由环境注入） |
| `jxdatamid.plugin-dir` | `JXDATAMID_PLUGIN_DIR` | `./plugins` | 数据中台外部插件 JAR 目录 |
| `jxdatamid.sql.allowed-tables` | `JXDATAMID_SQL_ALLOWED_TABLES` | 空 | SQL 安全校验表白名单扩展 |
| `platform.security.jwt.secret` | `PLATFORM_JWT_SECRET` | 开发占位值 | JWT 签名密钥（HS 系列），生产必须覆盖为高强度随机值 |
| `platform.security.jwt.issuer` | `PLATFORM_JWT_ISSUER` | `risk-platform` | JWT 签发者 |
| `platform.security.jwt.access-token-ttl` | `PLATFORM_JWT_ACCESS_TTL` | `30m` | Access Token 有效期 |
| `platform.security.jwt.refresh-token-ttl` | `PLATFORM_JWT_REFRESH_TTL` | `7d` | Refresh Token 有效期 |
| `platform.security.captcha.enabled` | `PLATFORM_CAPTCHA_ENABLED` | `true` | 图形验证码开关 |
| `platform.security.captcha.ttl` | `PLATFORM_CAPTCHA_TTL` | `2m` | 验证码有效期（校验后即删防重放） |
| `platform.security.captcha.length` | `PLATFORM_CAPTCHA_LENGTH` | `4` | 验证码长度 |
| `platform.security.lock.max-failures` | `PLATFORM_LOCK_MAX_FAILURES` | `5` | 连续失败锁定阈值 |
| `platform.security.lock.lock-duration` | `PLATFORM_LOCK_DURATION` | `30m` | 账号锁定时间 |
| `platform.clickhouse.enabled` | `PLATFORM_CLICKHOUSE_ENABLED` | `true` | 主应用 ClickHouse 数据源装配开关（`ClickHouseDataSource`） |
| `platform.clickhouse.jdbc-url` | `PLATFORM_CLICKHOUSE_JDBC_URL` | `jdbc:ch://127.0.0.1:8123/chdb` | 主应用 ClickHouse JDBC 地址（双库显式绑定，MySQL 仍为 `@Primary`） |
| `platform.clickhouse.username` / `password` | `PLATFORM_CLICKHOUSE_USERNAME` / `PLATFORM_CLICKHOUSE_PASSWORD` | `default` / 空 | ClickHouse 账号与口令（口令由环境注入） |
| `platform.clickhouse.max-pool-size` | `PLATFORM_CLICKHOUSE_MAX_POOL_SIZE` | `4` | ClickHouse 连接池上限（懒建连，不阻塞启动） |
| `platform.clickhouse.connection-timeout-ms` | `PLATFORM_CLICKHOUSE_CONNECTION_TIMEOUT_MS` | `5000` | ClickHouse 连接超时毫秒数 |
| `platform.clickhouse.cluster-enabled` / `cluster-name` | `PLATFORM_CLICKHOUSE_CLUSTER_ENABLED` / `PLATFORM_CLICKHOUSE_CLUSTER_NAME` | `false` / 空 | ClickHouse 集群开关与集群名（透传给折叠写入器） |
| `features.masterdata.enabled` | `FEATURES_MASTERDATA_ENABLED` | `true` | 主数据域垂直切片开关（必开 SSOT，注册 `masterdata` capability） |
| `features.integration.enabled` | `FEATURES_INTEGRATION_ENABLED` | `true` | 集成域垂直切片开关（关闭时 `integration` Bean/路由不注册，capabilities 不返回） |
| `features.integration.import.max-file-size-bytes` | `FEATURE_INTEGRATION_IMPORT_MAX_FILE_SIZE_BYTES` | `10485760` | 组合导入 Excel 单文件大小上限（字节） |
| `features.integration.risk-inbound.api-secret` | `RISK_INBOUND_API_SECRET` | 空 | `/interf/risk/**` 入站 API 签名密钥（HMAC-SHA256，部署环境必须注入） |
| `features.integration.risk-inbound.replay-window` | — | `5m` | `/interf/risk/**` 入站签名时间戳防重放窗口（默认 ±5 分钟） |
| `features.monitoring.enabled` | `FEATURES_MONITORING_ENABLED` | `true` | 风险监控域垂直切片开关（关闭时配置/运行期 Bean、路由、守卫与首页卡片不注册） |
| `features.fivelevel.enabled` | `FEATURES_FIVELEVEL_ENABLED` | `true` | 五级分类域垂直切片开关（关闭时 Bean、路由、守卫与首页卡片不注册） |
| `features.threelist.enabled` | `FEATURES_THREELIST_ENABLED` | `true` | 三单管理域垂直切片开关（关闭时 Bean、路由、守卫与首页卡片不注册） |
| `features.performance.enabled` | `FEATURES_PERFORMANCE_ENABLED` | `true` | 绩效归因与组合分析域垂直切片开关（关闭时 `performance` Bean、路由、守卫与首页卡片不注册，`capabilities` 不返回 `performance`） |
| `features.stresstest.enabled` | `FEATURES_STRESSTEST_ENABLED` | `true` | 压力测试域垂直切片开关（关闭时 `stresstest` Bean、路由、守卫与首页卡片均不加载，`capabilities` 不返回 `stresstest`） |
| `features.stresstest.default-engine` | `FEATURES_STRESSTEST_DEFAULT_ENGINE` | `local-deterministic` | 压测默认执行引擎：`local-deterministic`（本地确定性 BigDecimal 引擎，沙箱默认）或 `fin-remote`（经 `FinAsyncStressAdapter` 对接外部 `fin` 节点） |
| `features.stresstest.task-timeout` | — | `10m` | 压测任务超时熔断阈值 |
| `features.stresstest.local-phase-delay-ms` | — | `0` | 本地确定性引擎阶段延时（仅沙箱/测试用于演示 SSE 进度推进） |
| `acl.fin.online.nodes` / `acl.fin.heavy.nodes` | 通过配置文件/外部化配置注入 | 空列表 | 算法服务在线/重型节点 |
| `acl.batch.base-url` | — | `http://127.0.0.1:8214` | 批处理服务地址 |
| `acl.callback.hmac-secret` | `ACL_CALLBACK_HMAC_SECRET` | 空 | 批处理回调 HMAC 密钥（部署环境注入） |
| `acl.persistence.jdbc-url` | `ACL_PERSISTENCE_JDBC_URL` | 空 | ACL 持久化数据源（空则复用平台数据源） |
| `acl.persistence.username` | `ACL_PERSISTENCE_USERNAME` | 空 | ACL 持久化账号 |
| `acl.persistence.password` | `ACL_PERSISTENCE_PASSWORD` | 空 | ACL 持久化口令 |
| `loader.path`（JVM 参数） | `-Dloader.path=./ext` | — | 客户外挂包目录，扫描 `*.jar` 并加载自动配置 |

**认证初始化说明**：

- 认证体系为 Spring Security 6 无状态过滤链 + BCrypt 密码哈希（`sys_users.PASSWORD` 为 60 位 BCrypt 哈希）+ 标准 JWT（Access + Refresh），服务端身份唯一来源为已验签 JWT（`CurrentUserContext`），不信任请求参数中的自报身份。
- 管理员初始化脚本：`risk-app/src/main/resources/db/seed/phase2_task1_auth_seed.sql`，仅用于测试/初始化环境，手工执行；脚本将管理员置为 BCrypt 哈希并启用（`ADMINFLAG='S'`、`EFFECTFLAG='E'`）。初始口令由交付方在部署时重置，不得在生产保留默认值。
- 认证相关表：`sys_users`、`tm_user_lock`、`sys_users_pwd_his`、`sys_captcha_code`；RBAC 表：`tm_sys_role`、`tm_sys_userrole`、`tm_module`（合并 `GD-ZHFX` 与 `TICM-ZT`）、`tm_module_btn`、`tm_role_module_permit`、`tm_role_btn_permit`。
- 认证 API：`GET /api/v1/auth/captcha`、`POST /api/v1/auth/login`、`POST /api/v1/auth/refresh`、`POST /api/v1/auth/logout`、`POST /api/v1/auth/password`；用户画像与能力：`GET /api/v1/platform/profile`、`GET /api/v1/platform/capabilities`。
- 错误码对齐：`70001`（未登录，401）、`70002`（令牌无效，401）、`70003`（无权限，403）、`70004`（账号锁定，423）、`10001`（验证码/参数错误，400）。

## 5. 插件/外挂扩展指南

### 5.1 数据中台插件（`./plugins`）

- 加载器：`risk-app` 中的 `DualSourcePluginManager` 先加载 classpath 内置插件，再按文件名顺序扫描 `${jxdatamid.plugin-dir:./plugins}/*.jar`。
- 隔离策略：外部 JAR 由 `PluginIsolatedClassLoader` 以 child-first 加载，`java.*`、`javax.*`、`jakarta.*`、`com.jxdatamid.spi.*`、`org.slf4j.*` 父优先；相同 `pluginId` 的重复插件会被阻断并输出冲突路径。
- 内置插件：`datamid-plugins` 提供 MySQL 方言插件、ClickHouse 方言插件（含标准 `_sign` 折叠写入）、PostgreSQL 桩插件，以及样本 A ETL 插件（`JdbcChunkReaderPlugin`、`DwdAstInfoProcessorPlugin`、`ClickHouseIdempotentWriterPlugin`）。
- 插件清单与冲突诊断可通过 `GET /api/v1/admin/plugins` 查看，外部插件到货后放入 `./plugins/`（或 `--jxdatamid.plugin-dir` 指定目录）并重启即可生效。
- 扩展 SPI 定义在 `datamid-spi`（`DataSourceDialectSpi`、`EtlReaderSpi`、`EtlProcessorSpi`、`EtlWriterSpi`、`EtlWholeTaskSpi`、`ModelExecutorSpi`）；Spring 注解、旧包名与禁用金融业务域词严禁进入 `datamid-spi` / `datamid-plugins`。

### 5.2 客户外挂包（`./ext`）

- 外挂契约位于 `risk-ext-api`：`FeatureModuleDescriptor`、`AuthProviderExt`、`DashboardWidgetExt`、`EntityDeleteGuardExt`、`DomainEvent`、`ApiResponse`、`ErrorCode` 等。
- `risk-app` 使用 Spring Boot `PropertiesLauncher` 打包，`-Dloader.path=./ext` 会加载 `./ext/*.jar` 中通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册的自动配置；移除 `./ext` 下 JAR 后主程序仍可零报错启动。
- 冒烟样板 `tools/ext-smoke-sample` 注册 `FeatureModuleDescriptor(moduleId="cust-smoke")`、覆盖 `DashboardWidgetExt` 并挂载 `GET /api/v1/ext/smoke/ping`；加载后 `GET /api/v1/platform/capabilities` 会自动多出 `cust-smoke` 模块。
- 自定义认证提供方：在 `./ext` 外挂包中注册 `@Primary` 的 `AuthProviderExt` Bean，即可接管登录认证（如行内 SSO/IAM），无需修改主干；默认实现为 `DefaultDbAuthProvider`（BCrypt 校验 `sys_users`）。
- 外部风险推送扩展 `ExternalRiskPushExt`（`risk-ext-api`）：定义 `providerId()`、`order()`、`enabled()`、`supports(DomainEvent)` 与 `onRiskEvent(DomainEvent)`。客户自研的 `zgrisk` 等推送实现放入 `./ext/` 外挂 JAR，通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册为 Bean 即可；主干不包含任何客户专属 HTTP 推送代码。`EVENT_FIVELEVEL_CHANGED`、`EVENT_THREELIST_CHANGED` 等事件在业务事务 `AFTER_COMMIT` 后由 `ExternalRiskPushDispatcher` 按 `order` 依次分发。

```bash
cd F:\company\risk-platform-backend
mvn -f tools/ext-smoke-sample/pom.xml clean package
mkdir -p ./ext
cp tools/ext-smoke-sample/target/cust-smoke-*.jar ./ext/

java -Dloader.path=./ext -jar risk-app/target/risk-app-1.0.0-SNAPSHOT.jar \
  --app.role=all --jxdatamid.infra.mode=light --server.port=18080

curl -s http://127.0.0.1:18080/api/v1/platform/capabilities
```

> 说明：`ext/*.jar` 已在 `.gitignore` 中忽略，运行期外挂包不入库；`ext-smoke-sample` 与 `reconciliation-tool` 为独立工程，不会被打入 `risk-app.jar`。

### 5.3 架构门禁与防回归

- 父 POM `maven-enforcer-plugin` 禁止 Dubbo、Hazelcast、Ehcache、Eureka、Nacos、Quartz、system scope 及旧包名依赖。
- `risk-app/src/test/java/com/jxrisk/app/ArchitectureGatesTest.java` 强制：`datamid-spi` 纯净性（仅 JDK/SLF4J 与自身、无 SQL 类型/框架注解、无禁用金融业务词）、`datamid-plugins` 不依赖 Spring/旧包名、仓库源码不出现旧包名引用、`platform`/`datamid`/`acl` 单向依赖、Spring Modulith 无模块环、`features/masterdata` 不依赖 `features/integration` 或下游业务域、`features/integration` 不直写 `dwd_ptl_info`/`dwd_ast_info`。
- 严禁重新引入旧系统认证/会话兼容组件，服务端身份不得读取请求参数中的 `curUser`。

## 6. Phase 3A 垂直切片（masterdata / integration）

### 6.1 切片目录与开关

- `features/masterdata/`（必开，`features.masterdata.enabled=true`）：组合 `portfolio`、标的 `asset`、分类 `classinfo`、标签 `label`、基准/卡片配置 `config`、曲线与衍生品 `market`、牵头人 `leadperson`；统一对外暴露 `/api/v1/md/**` 与只读契约 `MasterDataReadContract`。删除组合/标的/分类节点/标签依次调用所有 `EntityDeleteGuardExt`，任一拦截返回错误码 `61001`（HTTP 409）。
- `features/integration/`（可开关，`features.integration.enabled=true|false`）：`portimport` 组合导入（强制调用 `masterdata` 写入命令，禁止直写 `dwd_ptl_info`）、`export` 统一异步导出（`/api/v1/integration/exports/py|itb` + `export_task` 队列）；关闭时全部 Bean 与路由不注册。
- 全站 7 个垂直切片开关（`features.masterdata.enabled`、`features.integration.enabled`、`features.monitoring.enabled`、`features.fivelevel.enabled`、`features.threelist.enabled`、`features.performance.enabled`、`features.stresstest.enabled`）均已落地；除 masterdata 为必开 SSOT 切片外，其余均可按能力裁剪。

### 6.2 双库数据源（`ClickHouseDataSource`）

- 主应用新增 `platform/config/ClickHouseDataSource.java`，显式装配 `clickHouseDataSource`（`HikariDataSource`）、`clickHouseJdbcTemplate`、`clickHouseCollapseWriter`（`ClickHouseCollapseWriter`）三个 Bean；MySQL 平台数据源保持 `@Primary`。
- 所有跨库 Repository 必须通过 `@Qualifier` 显式选择 MySQL 或 `clickHouseDataSource`，严禁隐式路由；ClickHouse 写入统一走 `clickHouseCollapseWriter`（自动探测 `system.tables.partition_key`，空分区不拼 `PARTITION`）。
- 配置前缀 `platform.clickhouse.*`（见第 4 节配置表）。

### 6.3 公共导出与领域事件

- `platform/export/StreamExportWriter`：流式 CSV/XLSX 导出公共工具，CSV 单元格自动经 `sanitizeCsvCell` 防护公式注入（`=`、`+`、`-`、`@`、`\t`、`\r` 前置单引号），XLSX 仅写纯文本单元格。
  ```java
  StreamExportWriter.writeCsv(out, headers, rows, true);
  StreamExportWriter.writeXlsx(out, "sheet", headers, rows);
  ```
- `platform/event/DomainEventPublisher.publishAfterCommit(DomainEvent)`：在事务提交后发布领域事件；`CacheInvalidationEventListener` 使用 `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)` 桥接 `CacheInvalidationService`，按 `affectedBizDates`/`affectedResources` 精准失效 L1 缓存并写失效审计日志。无活动事务时同步执行。

### 6.4 已知跳过表清单（`[待核实表归属]`）

以下 3 张表在 MySQL 与 ClickHouse 基线中均不存在 DDL，Phase 3A 跳过对应子接口与 SQL，未编造字段：

- `dwd_ind_label_cfg`
- `tag_international_business`
- `ptl_portfolio_authority`

Phase 3B 继续跳过以下基线缺失表（对应子接口标注 `[待核实表归属]`，未编造字段）：

- `rsk_event_para_rel`
- `tag_risk_manager_feedback_his`

五级分类字典表 `ptl_fiveclass_dictcod` / `ptl_fiveclass_dictlis` 不纳入 Flyway 建表，统一走 Phase 2 `UnifiedDictService`。

## 7. Phase 3B 垂直切片（monitoring / fivelevel / threelist）

### 7.1 三个独立可开关切片

| 切片 | 开关 | 核心能力 | 主要接口前缀 |
| :--- | :--- | :--- | :--- |
| `features/monitoring` | `features.monitoring.enabled` | 指标定义、指标参数（MySQL SSOT）、可视化配置、组合监控点/产品包、自动关联、个性化条件、特定资产分类；概览/趋势、风险分析、整改跟踪、监控日志 | `/api/v1/monitoring/config/**`、`/api/v1/monitoring/runtime/**` |
| `features/fivelevel` | `features.fivelevel.enabled` | 五级分类查询、单条/批量确认、历史批次快照（`tag_five_classify_his`）、风险日志、字典查询、异步导出；通过 `MasterDataAssetCommand` 回写资产属性，严禁直写 `dwd_ast_info` | `/api/v1/fivelevel/**` |
| `features/threelist` | `features.threelist.enabled` | 三单汇总（`tag_three_summary`，保留 `CUSTER_NAME`、`AMOUNT_CHANGE` 非空约束）、三单明细（`tag_three_list`，保留 `LAST_PERIOD_BANLANCE`）、批次折叠切换（`tag_three_batch`，`ORDER BY IS_VALID`）、部门责任人、风险日志（`RISK_TYPE=0/1` 补齐另一侧 `'0'`）、异步导出 | `/api/v1/threelist/**` |

- 三个切片均注册 `FeatureModuleDescriptor` 并受开关控制；关闭时对应 Bean、REST 路由、`EntityDeleteGuardExt` 删除守卫、`DashboardWidgetExt` 首页卡片（`monitoring-overview`、`fivelevel-summary`、`threelist-summary`）全部不注册，`/api/v1/platform/capabilities` 不返回该模块。
- 切片之间严格隔离：仅允许通过 `risk-ext-api` 契约与 `DomainEvent` 协作，禁止直接依赖对方内部类或 Repository；配置变更事务提交后发布域事件触发 L1 精准缓存失效。
- 删除守卫：主数据组合/标的被监控规则、五级分类或三单明细引用时，`EntityDeleteGuardExt` 拦截删除并由主数据服务返回错误码 `61001`（HTTP 409）。
- 五级分类字典统一切换为 Phase 2 `UnifiedDictService`；`li_specific_asset_type` 以 MySQL（18 列，PK `SPECIFIC_ID`）为唯一写主权（SSOT），事务提交后由 `AFTER_COMMIT` 领域事件监听器调用 `ClickHouseCollapseWriter` 折叠同步至 ClickHouse（19 列 `CollapsingMergeTree(_sign)`），回滚事务不同步。

### 7.2 `/interf/risk` 入站 API 签名鉴权

- 老系统免鉴权白名单已彻底废除，`/interf/risk/**` 不再放行无签名请求，必须携带以下请求头：
  - `X-Api-Key`：调用方标识（配置 `features.integration.risk-inbound.api-key` 时强制匹配）；
  - `X-Timestamp`：Unix 秒或毫秒时间戳，须在 `features.integration.risk-inbound.replay-window`（默认 ±5 分钟）内；
  - `X-Signature`：`HMAC-SHA256(secret, timestamp + "." + rawBody)` 的十六进制串（可带 `sha256=` 前缀）。
- 密钥通过 `features.integration.risk-inbound.api-secret` / `RISK_INBOUND_API_SECRET` 注入；验签失败统一返回 HTTP 401 + `ApiResponse(code="70001")`。请在部署环境配置强随机密钥，严禁使用空密钥或默认值。

### 7.3 外部风险推送（`ExternalRiskPushExt` 外挂指南）

1. 在客户外挂工程中引入 `risk-ext-api` 依赖，实现 `com.jxrisk.ext.api.ExternalRiskPushExt` 接口（`providerId`、`order`、`enabled`、`supports`、`onRiskEvent`）。
2. 在实现类上添加 Spring 配置并按需注册 Bean，将外挂工程打包为 JAR 放入 `./ext/`，确保包含 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 自动配置入口。
3. 使用 `-Dloader.path=./ext` 启动 `risk-app`。五级分类确认/批量变更、三单变更等事务提交后发布 `DomainEvent`（如 `EVENT_FIVELEVEL_CHANGED`、`EVENT_THREELIST_CHANGED`、`EVENT_SPECIFIC_ASSET_CHANGED`），平台在 `AFTER_COMMIT` 后分发给所有 `enabled()` 且 `supports(event)` 的外挂实现；事务回滚不会触发推送。

### 7.4 跳过的基线缺失表

Phase 3B 跳过 `rsk_event_para_rel`、`tag_risk_manager_feedback_his`（`[待核实表归属]`）；`ptl_fiveclass_dictcod` / `ptl_fiveclass_dictlis` 不纳入 Flyway，五级分类字典统一走 `UnifiedDictService`。

## 8. Phase 3C 垂直切片（performance）

### 8.1 切片目录与开关

`features/performance/` 聚焦原 `limit_manage` 的 5 个绩效与组合分析模块（`userscaleconfig`、`competitiongroup`、`ptlwinrateanalysis`、`incomeDecompose`、`ptlreport`），注册 `FeatureModuleDescriptor("performance", "绩效归因与组合分析域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.performance.enabled` / `FEATURES_PERFORMANCE_ENABLED` 控制（默认 `true`）：

| 子包 | 能力 | 主要接口前缀 |
| :--- | :--- | :--- |
| `scale/` | `user_scale_config` 规模分档 CRUD（校验 6 个非空列、阈值严格递增与区间不重叠） | `/api/v1/performance/scale-configs` |
| `group/` | 同业竞争组、成员对比与排名只读查询（显式投影 `SHARPE_MEDIAN_*`/`CALMAR_MEDIAN_*`、`SHARP_*`/`KARMA_*`），组合属性经 `MasterDataReadContract` 补全 | `/api/v1/performance/competition-groups` |
| `winrate/` | 绩效/风险/胜率宽表只读查询（`tag_ptl_perform_daily`/`tag_ptl_risk_daily`/`tag_ptl_fin_daily`），L1 缓存与事件失效 | `/api/v1/performance/winrate` |
| `attribution/` | 收益分解与 Brinson/Campisi/HM/TM/CL 归因结果只读查询、`tm_campisi_mapping` 维护与异步重算触发 | `/api/v1/performance/attribution` |
| `report/` | `ptlreport` 面板/历史快照/卡片/评论/表单列/模板/收藏/产品分类配置 CRUD、ClickHouse 合规只读查询、服务端 HTML 白名单净化与异步导出 | `/api/v1/performance/reports` |
| `guard/` | `PerformanceDeleteGuard`（组合被报告面板/收藏引用时拦截删除）与首页卡片 `PerformanceDashboardWidget`（`performance-summary`，`order=20`） | — |

- 切片开关关闭时：上述全部 Bean、REST 路由、`EntityDeleteGuardExt` 守卫、`DashboardWidgetExt` 首页卡片与 `EVENT_PERFORMANCE_CONFIG_CHANGED` / `EVENT_REPORT_CHANGED` 发布链路均不注册，`GET /api/v1/platform/capabilities` 不包含 `performance`；`PerformanceToggleTest` 覆盖该边界。
- 列表/查询接口均使用显式列投影（严禁 `SELECT *`），所有批处理产出表（`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_fin_daily`、`tag_ptl_performance_rank`、`tag_ptl_asset_*`、`tag_ptl_group*` 及全部 Brinson/Campisi/HM/TM/CL 结果表）保持严格只读，Java 侧不重写实时归因公式。
- 报告内容 `ptl_panel_info.CONTENT` 与 `ptl_report_his_info.CONTENT` 入库与透出均经 `HtmlSanitizer` 白名单净化（剥离 `<script>`/`<iframe>`/`on*` 事件属性/`javascript:` 协议）；报告/组合绩效导出统一经 `StreamExportWriter` 与 `export_task`（保留遗留列 `REUSLT_FILE`）在下载中心查看。

### 8.2 Phase 3C 增量瘦身表计数

在 `phase3B_A` 精简基线（MySQL 88 + ClickHouse 46 = 134 张）基础上增量补齐 **36 张**表（MySQL **10** + ClickHouse **26**），累计 **170 张**（MySQL 98 + ClickHouse 72）：

- MySQL 增量 10 张（`deploy/docker/initdb/mysql/03_phase3c_mysql_delta.sql`）：`ptl_panel_info`、`ptl_report_his_info`、`ptl_card_info`、`ptl_card_comment_info`、`ptl_current_card_form_cols`、`tm_chart_panel_collect`、`tm_custom_template`、`user_scale_config`、`tm_campisi_mapping`、`ptl_kind_conf_info`。
- ClickHouse 增量 26 张（`deploy/docker/initdb/clickhouse/03_phase3c_clickhouse_delta.sql`）：`tag_ptl_group`、`tag_ptl_group_fund`、`tag_ptl_performance_rank`、`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_fin_daily`、`tag_ptl_asset_allt`、`tag_ptl_asset_contribute`、`tag_perform_brinson_ptl`、`tag_perform_brinson_sector`、`tag_perform_campisi_bond`、`tag_perform_campisi_ptl`、`tag_perform_cl_ptl`、`tag_perform_hm_ptl`、`tag_perform_tm_ptl`、`tag_ptl_performance_brinson`、`tag_ptl_sector_brinson`、`tag_bond_campisi`、`tag_campisi_bond`、`tag_bond_campisi_pierce`、`tag_campisi_attrib_analysis`、`sys_campisi_mapping_table`、`dwd_ptl_manager_record`、`tag_ptl_exceeded_ind_daily`、`tag_ptl_liquidity_risk`、`ptl_report_his_compliance_info`。
- 沙箱合成种子：`deploy/docker/initdb/mysql/04_phase3c_demo_seed_mysql.sql`（幂等，含 4 个绩效菜单及超级管理员授权、3 条规模分档、3 条 Campisi 映射、2 个面板/历史快照、模板/卡片/评论/收藏样本）与 `deploy/docker/initdb/clickhouse/04_phase3c_demo_seed_clickhouse.sql`（3 个组合 20 个交易日多日时序、Brinson/Campisi/资产贡献/同业组与排名样本，`_sign=1`，日期对齐 `2026-12-30`）。

### 8.3 归因表锁定口径（1A）

- TASK 2 定点只读核对结果：老 `api/incomeDecompose` Mapper XML 仅查询 `tm_sttc_datadict`，老 `api/ptlwinrateanalysis` Mapper XML 仅查询 `cfg_ptl_cycle`/`dwd_ptl_info`，均未内嵌 Brinson / Campisi SQL；因此生产读取锁定至 Phase 3C 增量 DDL，且全部只读。
- Brinson 口径：`tag_ptl_performance_brinson` 与 `tag_ptl_sector_brinson` 为主查询，`tag_perform_brinson_ptl` / `tag_perform_brinson_sector` 作为遗留兼容结果一并返回 `sourceTable` 标记；归因模型读取 `tag_perform_cl_ptl` / `tag_perform_hm_ptl` / `tag_perform_tm_ptl`。
- Campisi 口径：组合/个券取 `tag_perform_campisi_ptl` / `tag_perform_campisi_bond`；`tag_campisi_bond` 按单日 `PARTITION BY VALID_DATE` 分区且查询强制 `VALID_DATE BETWEEN ? AND ?`；`tag_bond_campisi_pierce` 保留 `SEC_ID Nullable(String)`；其余读取 `tag_bond_campisi` 与 `tag_campisi_attrib_analysis`；资产配置/贡献读取 `tag_ptl_asset_allt` / `tag_ptl_asset_contribute`。
- 双库映射表分离：`tm_campisi_mapping`（MySQL，PK `DECISION_RULES`）显式绑定 `PlatformDataSource`；`sys_campisi_mapping_table`（ClickHouse）仅保留建表，不混用数据源。
- 宽表防坑：`tag_ptl_perform_daily` 显式投影拼写异常列 `SHARP_RTIO_THIS`；`tag_ptl_risk_daily` 同时保留 `SEMIVAR_*` 与 `SEMI_VAR_*` 及 9 个 `WIN_RATE_*` 列；`tag_ptl_group` 使用 `SHARPE_MEDIAN_*`/`CALMAR_MEDIAN_*`，`tag_ptl_group_fund` 使用 `SHARP_*`/`KARMA_*`；所有 SQL 均显式列投影，无 `SELECT *`、无写 SQL。

### 8.4 跳过与禁止触碰的遗留表

- 基线缺失跳过：`dwd_brinson_data`（MySQL 与 ClickHouse 基线均无 DDL，未编造字段）。
- 明确抛弃不迁移：`ptl_portfolio`、`ptl_user_port`、`ptl_sec_valution`、`li_mst_bank_netvalue`（组合/标的/估值/银行净值统一走 `MasterDataReadContract` 与 `dwd_val_detail`，默认组合走平台偏好服务）。
- 严禁引入垃圾表：`tag_ptl_perform_dailysr0bcxmk`（随机后缀）、`tag_bond_campisi_bak_*`、`dwd_ptl_group_fund_old`、`dwt_ptl_group_process`（`Log` 引擎）等。
- 严禁写入批处理产出表：`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_fin_daily`、`tag_ptl_performance_rank`、`tag_ptl_asset_*`、`tag_ptl_group*` 及全部 Brinson/Campisi/HM/TM/CL 结果表。

## 9. Phase 3D 压力测试域（stresstest）与 Phase 3 收口

### 9.1 切片目录、开关与双引擎

`features/stresstest/` 为 Phase 3D 压力测试垂直切片，注册 `FeatureModuleDescriptor("stresstest", "压力测试域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.stresstest.enabled` / `FEATURES_STRESSTEST_ENABLED` 控制（默认 `true`）：关闭时 `stresstest` 全部 Bean、REST 路由、`EntityDeleteGuardExt` 守卫与 `DashboardWidgetExt` 首页卡片（`stresstest-summary`，`order=30`）均不加载，`GET /api/v1/platform/capabilities` 不返回 `stresstest`。

| 子包 | 能力 | 主要接口前缀 |
| :--- | :--- | :--- |
| `config/` | 情景/模板/流动性折算系数/试算预设 CRUD（`st_scenario`、`st_template`、`st_liquidity_coeff`、`st_factor_calc_preset`），事务提交后发布 `EVENT_STRESSTEST_CONFIG_CHANGED` 触发 L1 缓存失效 | `/api/v1/stresstest/config/**` |
| `engine/` | `StressExecutionEngine` SPI、`LocalDeterministicStressEngine`（`local-deterministic`）、`FinRemoteStressEngine`（`fin-remote`）、`StressEngineRouter` 与 `RiskFactorCalcService`（`riskfactorcalc` 同步敏感度试算） | `/api/v1/stresstest/factor-calc/simulate` |
| `task/` | 任务编排（`st_task_run`）、`DbLocalTaskQueue` `fin-heavy` 异步执行、取消/超时熔断、`AclTaskEventStore` SSE 进度与 `EVENT_STRESSTEST_COMPLETED` | `/api/v1/stresstest/tasks`、`/api/v1/acl/tasks/{taskId}/events` |
| `result/` | `tag_st_*` 与 `tag_ptl_liquidity_risk` 只读薄适配、`CALC_PROC` 可解释性下钻、报告汇总与 `StreamExportWriter` / `export_task` 异步导出 | `/api/v1/stresstest/results/**` |
| `guard/` | `StressTestDeleteGuard`（组合被压测模板/任务引用时拦截删除）与首页卡片 `StressTestDashboardWidget` | — |

权限码：配置域 `stresstest:config:view` / `stresstest:config:write`，任务域 `stresstest:task:view`，结果域 `stresstest:result:view`；所有操作人取自 `CurrentUserContext`。

双引擎切换：

- `local-deterministic`（默认，`features.stresstest.default-engine=local-deterministic`）：全程 `BigDecimal` 6 位小数 half-up，确定性计算利率平行冲击 $\Delta P \approx -D_{mod}\cdot\Delta y\cdot NAV$、信用利差扩大、权益净值回撤与流动性赎回/覆盖率，落盘组合级/资产级结果并生成人类可读 `CALC_PROC`。
- `fin-remote`（`features.stresstest.default-engine=fin-remote` 或提交任务时显式 `engineType=fin-remote`）：桥接 Phase 1 `FinAsyncStressAdapter` 向外部 `fin` 节点提交异步压测任务并同步状态，支持取消与超时熔断。
- 配置方式：环境变量 `FEATURES_STRESSTEST_DEFAULT_ENGINE` 或启动参数 `--features.stresstest.default-engine=...`；单次任务也可在 `POST /api/v1/stresstest/tasks` 中指定 `engineType`。

### 9.2 V3_4_0 新标准压测表与 CK 读模型

MySQL 状态与 ClickHouse 分析彻底分离，交互配置与任务状态只落 MySQL（Flyway `V3_4_0__init_stresstest_tables.sql`，全部 `utf8mb4_0900_ai_ci`、标准审计列 `created_by/created_at/updated_by/updated_at` 与逻辑删除 `deleted`）：

| MySQL 表 | 说明 |
| :--- | :--- |
| `st_scenario` | 压测情景主表：情景编码、名称、类型（`RATE`/`CREDIT_SPREAD`/`EQUITY`/`LIQUIDITY`/`COMPOSITE`）、冲击参数 JSON、状态 |
| `st_template` | 压测模板表：绑定情景 ID 列表、输出指标配置、组合范围与默认标记 |
| `st_liquidity_coeff` | 流动性折算系数表：资产大类/期限档位、`conversion_coeff`、`redemption_shock_rate`、生效日 |
| `st_task_run` | 压测任务实例表：`task_id`、模板/情景快照 JSON、业务日、组合范围、执行引擎、状态、进度、耗时 |
| `st_factor_calc_preset` | 风险因子敏感度试算预设表 |

ClickHouse 仅保留 6 张无分区 `CollapsingMergeTree(_sign)` 结果与流动性读模型（`deploy/docker/initdb/clickhouse/05_phase3d_clickhouse_delta.sql`，所有查询显式 `@Qualifier("clickHouseJdbcTemplate")` 绑定与显式列投影，严禁 `SELECT *`）：`tag_st_port_ind_value`（72 列，保留 `AVG_REMAIN_DURAION_CTH`、`P_INVESTER_PERCENT`、`I_INVESTER_PERCENT` 与非空 `NEXT_OPEN_START_DATE`）、`tag_st_asset_ind_value`（57 列，保留 `MDATE` 与 `OUPON_SPECIES`）、`tag_st_port_ind_value_exp`（13 列，含 `CALC_PROC`）、`tag_st_tag_daily_result`（`VALID_DATE` 为 `DateTime`）、`tag_st_tag_static_result`、`tag_ptl_liquidity_risk`（82 列）。

### 9.3 旧版压测彻底下线清单（2A）

- 不迁移旧版 `stresstestmanage` 代码，不建任何历史旧表：`stt_*`（25 张）、`sttc_systemparameter`、`tag_zjx*`（4 张）共 30 张旧表，外加 `simulated_combination`、`var_sign` 一律清退。
- 明确禁止新建/引用：`stt_*`、`tag_zjx*`、`st_ind_sub`（`Log` 引擎）、`scene_template*`、`scene_redeem_rate`；所有情景、模板、冲击参数、流动性系数、任务状态必须在 MySQL `st_*` 表维护，严禁写入 ClickHouse。

### 9.4 Docker 沙箱种子与开关验收

- MySQL 种子：`deploy/docker/initdb/mysql/05_phase3d_demo_seed_mysql.sql`（幂等，含 3 个压测核心页面 `tm_module` 菜单与超级管理员 `tm_role_module_permit` 授权、3 个情景【利率+50bp / 信用利差+80bp / 流动性高赎回】、2 个模板、4 条流动性折算系数与 1 条已完成历史任务 `ST_DEMO_HIST_001`）。
- ClickHouse 种子：`deploy/docker/initdb/clickhouse/05_phase3d_demo_seed_clickhouse.sql`（对应 `ST_DEMO_HIST_001` 的 `tag_st_port_ind_value`、`tag_st_asset_ind_value`、`tag_st_port_ind_value_exp`（含 `CALC_PROC`）与 `tag_ptl_liquidity_risk` 样本，全部 `_sign=1`）。
- 开关独立启停集成测试：`StressTestToggleTest`（`features.stresstest.enabled=false` 时 `stresstest` 路由/守卫/首页卡片均不加载，`capabilities` 无 `stresstest`）。
- `deploy/docker/smoke-test.ps1` 已追加 Phase 3D 探测项：情景/模板列表、提交 1 次 `local-deterministic` 压测任务、轮询至 `SUCCEEDED`、校验结果与 `CALC_PROC`、`factor-calc/simulate` 试算。

### 9.5 Phase 3 全域金融精度自动化对账回归套件

`tools/reconciliation-tool/fixtures/phase3-suite/` 提供覆盖 4 个阶段域的标准基线夹具（每组 `old.json` / `new.json` + Schema + `manifest.json`）与固化容差配置 `tolerance-profile.json`：

- 3A（主数据估值/基准权重）、3B（监控指标值/五级分类余额/三单敞口）、3C（绩效收益率/夏普/Brinson/Campisi 归因）、3D（压测损益/净值回撤/流动性覆盖率）。
- 统一金融容差：金额 $\le 0.01$、比率/收益率 $\le 10^{-6}$、日期/枚举零容差；一键回归命令输出 Markdown/JSON 对账报告：

```bash
cd F:\company\risk-platform-backend
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json
```

预期 4 组域对账全部 `PASS`、`blockers=0`、`tails=0`、退出码 `0`，报告输出至 `target/recon-report/report.md` 与 `report.json`。

## 10. Docker 一键部署与数据库瘦身（752→134）

### 10.1 数据库瘦身基线

- 基线共 752 张表（MySQL `cebrisk` 471 张 + ClickHouse `chdb` 281 张），瘦身后仅保留 Phase 1～3B 所需的 **134 张核心表**（MySQL 88 + ClickHouse 46），**瘦身 82.2%**。
- 初始化脚本（容器首次启动自动按序执行）：
  - `deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql`（88 张）、`02_demo_seed_mysql.sql`（幂等合成演示种子）
  - `deploy/docker/initdb/clickhouse/01_clickhouse_slim_ddl.sql`（46 张）、`02_demo_seed_clickhouse.sql`
  - 最终保留表清单与源码表引用查漏补缺记录：`deploy/docker/initdb/README_TABLES.md`
- `jx_acl_task`、`jx_acl_idempotency`、`jx_acl_cache_invalidation_log` 由 `risk-app` 启动时 Flyway 执行 `V1_0_0__init_jx_acl_tables.sql` 自动创建，不计入 88+46 张基线表。
- 保留历史表名/列名与排序键（如 `FUND_SORCE`、`CUSTER_NAME`、`REUSLT_FILE`、`rule_maped_logic`、`GRD_ID`、`LAST_PERIOD_BANLANCE`），不修改业务代码。

### 10.2 4 容器拓扑与端口

| 容器/服务 | 镜像/构建 | 宿主机端口 | 容器内端口 | 健康检查 | 数据卷/挂载 |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `mysql` | `mysql:8.0`（`--lower_case_table_names=1` + utf8mb4） | `13306` | `3306` | `mysqladmin ping` | `mysql_data`；`initdb/mysql` 只读挂载 |
| `clickhouse` | `clickhouse/clickhouse-server:24.8` | `18123` / `19000` | `8123` / `9000` | `clickhouse-client --query "SELECT 1"` | `ch_data`；`initdb/clickhouse` 只读挂载 |
| `risk-app` | 本仓库 `Dockerfile`（多阶段 + 非 root + `-Dloader.path=/app/ext`） | `18080` | `8080` | `GET /actuator/health` | `../../ext:/app/ext:ro` |
| `risk-portal` | 复用 `risk-platform-ui/deploy/docker/Dockerfile` | `8080` | `80` | `GET /` 返回 200 | Nginx upstream `risk-app:8080`，`/api/v1/acl/tasks/` 已关闭 `proxy_buffering` |

唯一推荐访问入口：`http://localhost:8080`；后端直连健康检查：`http://localhost:18080/actuator/health`。

### 10.3 一键启动 / 停止 / 重置

```bash
cd F:\company\risk-platform-backend\deploy\docker
cp -n .env.example .env
docker compose up -d --build
docker compose ps
```

在仓库根目录执行等价命令：

```bash
# 启动/重建
docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env up -d --build

# 停止并保留数据卷
docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env down

# 重置数据卷（删除 mysql_data / ch_data，下次 up 重新执行 initdb 建表与种子）
docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env down -v
```

### 10.4 演示账号与数据说明

- `padmin / Admin@12345`：超级管理员（与 `phase2_task1_auth_seed.sql` 主键兼容），展示 22 个核心页面菜单（Phase 1～3B 15 个 + Phase 3C 绩效 4 个 + Phase 3D 压测 3 个）。
- `demo / Admin@12345`：普通业务测试账号，按 `ROLE_BIZ` 仅展示业务切片菜单。
- 全部数据为合成演示数据（无真实客户/生产资产/生产密码）；`jxd_datamodel_datasource` 中沙箱演示 MySQL 连接为 `root/demo`，ClickHouse 为 `default/空密码`，生产环境必须覆盖为强凭据。
- 登录需图形验证码；`GET /api/v1/platform/capabilities` 等受保护接口需携带登录后返回的 Bearer Token（未认证返回 401/错误码 `70001`）。

### 10.5 Docker 环境变量（`deploy/docker/.env.example`）

| 变量 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `PORTAL_PORT` / `APP_PORT` | `8080` / `18080` | 门户与后端宿主机映射端口 |
| `MYSQL_PORT` / `CLICKHOUSE_HTTP_PORT` / `CLICKHOUSE_NATIVE_PORT` | `13306` / `18123` / `19000` | 数据库宿主机映射端口 |
| `DB_JDBC_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:mysql://mysql:3306/cebrisk?...` / `root` / `demo` | 容器内 MySQL 连接；`DB_PASSWORD` 默认与 Task 2 种子一致 |
| `PLATFORM_CLICKHOUSE_ENABLED` / `PLATFORM_CLICKHOUSE_JDBC_URL` / `PLATFORM_CLICKHOUSE_USERNAME` / `PLATFORM_CLICKHOUSE_PASSWORD` | `true` / `jdbc:ch://clickhouse:8123/chdb` / `default` / 空 | 容器内 ClickHouse 连接 |
| `CLICKHOUSE_DB` / `CLICKHOUSE_DEFAULT_ACCESS_MANAGEMENT` | `chdb` / `1` | 初始化 `chdb` 并允许容器网络访问 `default` 用户 |
| `PLATFORM_JWT_SECRET` / `PLATFORM_JWT_ISSUER` / `PLATFORM_JWT_ACCESS_TTL` / `PLATFORM_JWT_REFRESH_TTL` | 演示占位密钥 / `risk-platform` / `30m` / `7d` | JWT 参数，生产必须替换密钥 |
| `FEATURES_MASTERDATA_ENABLED` / `FEATURES_MONITORING_ENABLED` / `FEATURES_FIVELEVEL_ENABLED` / `FEATURES_THREELIST_ENABLED` / `FEATURES_PERFORMANCE_ENABLED` / `FEATURES_STRESSTEST_ENABLED` / `FEATURES_INTEGRATION_ENABLED` | `true` | 7 个切片开关，可逐项置 `false` 验证能力裁剪 |
| `FEATURES_STRESSTEST_DEFAULT_ENGINE` | `local-deterministic` | 压测默认执行引擎，可切换为 `fin-remote` |
| `MANAGEMENT_HEALTH_DB_ENABLED` | `false` | 沙箱禁用内置 DB 组合健康检查（ClickHouse JDBC `isValid()` 不受支持）；MySQL/ClickHouse 由各自容器健康检查保障 |
| `MANAGEMENT_HEALTH_REDIS_ENABLED` | `false` | 默认 Caffeine 模式禁用 Redis 健康探针，避免未启用 `redis` Profile 时 `/actuator/health` 降级；启用 Redis 缓存后可按需设为 `true` |

容器内固定使用 `SPRING_PROFILES_ACTIVE=docker`（配置见 `risk-app/src/main/resources/application-docker.yml`），容器部署时 JVM 参数为 `-Dloader.path=/app/ext -jar /app/app.jar`。

### 10.6 冒烟脚本与人工点检

```bash
cd F:\company\risk-platform-backend

# PowerShell 7（推荐）
pwsh -File deploy/docker/smoke-test.ps1

# 仅安装 Windows PowerShell 5.1 时
powershell -ExecutionPolicy Bypass -File deploy\docker\smoke-test.ps1
```

脚本自动检查前端入口、`/actuator/health`、验证码/登录/JWT、`profile`/`capabilities`、15 个核心页 + 5 个 Phase 3C 绩效子域只读 API、`DEMO_INDICATOR_LIST` 只读 SQL 试跑、未认证 401，以及 Phase 3D 探测项（情景/模板列表、提交 1 次 `local-deterministic` 压测任务并轮询至 `SUCCEEDED`、结果与 `CALC_PROC` 校验、`factor-calc/simulate` 试算）与 Phase 4A 探测项（语义视图查询、数据质量规则/巡检/最新结果、标品配置包导出与 Dry-Run、窄表监控/绩效/压测看板）（共 42 项），输出 `[PASS]`/`[FAIL]` 与耗时，全部通过退出码 `0`。10 分钟人工点检步骤见 `deploy/docker/SMOKE_CHECKLIST.md`。

### 10.7 国内镜像加速提示

- Docker Desktop → Settings → Docker Engine 的 `registry-mirrors` 可配置国内镜像地址（如 `https://docker.1ms.run`、`https://docker.m.daocloud.io`，按网络情况自行调整并重启 Docker）；若镜像站不可用可预拉取基础镜像或离线 `docker load`。
- Maven 首次镜像构建需下载依赖，可在 `~/.m2/settings.xml` 配置阿里云等国内 Maven 镜像源加速；后续构建会复用本地缓存。
- 前端 `pnpm` 依赖可配置 `npm config set registry https://registry.npmmirror.com`（或使用企业内网镜像）。
- 若宿主机 8080 已被其他服务占用，先停止占用进程或调整 `.env` 中 `PORTAL_PORT`（例如 `8090`），再执行 `docker compose up -d risk-portal`。

## 11. 验收测试命令

```bash
cd F:\company\risk-platform-backend

# Docker 一键冒烟（4 容器健康运行状态下执行）
pwsh -File deploy/docker/smoke-test.ps1

# 全仓库构建、单测、垂直冒烟与架构门禁（Phase 2 收口必跑）
mvn clean verify

# 单独复核架构门禁
mvn test -pl risk-app -Dtest=ArchitectureGatesTest

# 分域回归命令
mvn test -pl risk-app -Dtest="*Auth*,*Rbac*,*Acl*,ArchitectureGatesTest"
mvn test -pl risk-app -Dtest="PlatformServicesTest,*Admin*,ArchitectureGatesTest"
mvn test -pl datamid-plugins,risk-app -Dtest="*Dialect*,*Sql*,*Model*,ArchitectureGatesTest"
mvn test -pl datamid-plugins,risk-app -Dtest="*Cache*,*Queue*,*Plugin*,*Etl*,ArchitectureGatesTest"

# 客户外挂样板独立构建
mvn -f tools/ext-smoke-sample/pom.xml clean package

# 自动化对账工具构建与黄金夹具运行
mvn -f tools/reconciliation-tool/pom.xml clean package
java -jar tools/reconciliation-tool/target/reconciliation-tool-*.jar \
  --manifest tools/reconciliation-tool/fixtures/manifest.json \
  --output-dir target/recon-report

# Phase 3 全域金融精度对账回归（3A/3B/3C/3D 四组域夹具）
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json

# 压测切片开关启停与对账门禁
mvn test -pl risk-app,tools/reconciliation-tool -Dtest="StressTestToggleTest,DiffEngineTest,ArchitectureGatesTest"
```

## 12. Phase 4A 底座质变与交付套件

Phase 4A 在保持 Phase 3 对账基线与 7 个垂直切片隔离门禁全绿的前提下，完成性能质变、声明式语义引擎、低实施成本三件套与 Docker 生产化编排。

### 12.1 ClickHouse 窄表预聚合与资源舱壁隔离

- 新增 `deploy/docker/initdb/clickhouse/06_phase4a_clickhouse_narrow_mv.sql`：4 张主题窄表 + 物化视图 `ads_monitoring_overview_daily` / `ads_performance_rank_narrow` / `ads_fivelevel_summary_daily` / `ads_stresstest_summary`，与既有宽表读模型并存。
- 高频看板读路径（`OverviewRepository`、`WinRateRepository`、`FiveLevelRepository`、`StressResultRepository`）优先读窄表；窄表无数据、未部署或 `platform.clickhouse.narrow-views-enabled=false` 时自动降级宽表。
- 资源舱壁隔离（`platform/resilience/`）：`BulkheadExecutor` 提供独立有界线程池与并发信号量——`query-fast`（默认 32 并发，10s）、`compute-heavy`（默认 2 并发，可配）、`export-stream`（默认 4 并发，10m）；打满时快速返回错误码 `50301`（HTTP 429/503），不拖死交互查询。配置前缀 `platform.resilience.*`（环境变量 `PLATFORM_RESILIENCE_*` 已在 `application-docker.yml` 透传）。
- 双模缓存：`platform.cache.provider=caffeine|redis`（环境变量 `PLATFORM_CACHE_PROVIDER`），默认 `caffeine`；`redis` 模式接入 Spring Data Redis 与 Pub/Sub（频道 `platform:cache:invalidation`）广播 `DomainEvent` 缓存失效。

### 12.2 声明式语义视图与指标配置引擎

- Flyway `V4_0_0__init_semantic_engine.sql` 创建 `dm_semantic_view` / `dm_semantic_field`，并预置 `v_portfolio_kpi_overview`（组合绩效窄表）与 `v_monitoring_alert_feed`（监控预警明细）两个标准视图。
- 接口 `/api/v1/datamid/semantic`：`GET/POST /views`、`PUT/DELETE /views/{viewCode}`（权限 `datamid:semantic:write`）、`POST /views/{viewCode}/query`（安全白名单列名 + 预编译参数下推、字典翻译与 `BigDecimal` 精度格式化、受 `query-fast` 舱壁保护）、`POST /views/{viewCode}/export`（流式导出并接入下载中心）。
- 前端 `risk-platform-ui` 的 `packages/datamid-admin` 已挂载极简 `SemanticViewAdminPage.vue`（列表 / 预览试跑 / 一键导出）入口。

### 12.3 低实施成本三件套

- Flyway `V4_1_0__init_dq_and_config_pack.sql` 创建 `sys_dq_rule`、`sys_dq_run_log`、`sys_config_pack_history`，并预置 4 条开箱即用数据质量规则种子。
- 标准入湖数据质量探针（`platform/dq/`）：内置缺估值（`MISSING_VALUATION`）、主键重复（`DUPLICATE_PRIMARY_KEY`）、关键列空值率突增（`NULL_RATE_SPIKE`）、双平台日一致性（`PLATFORM_DATE_CONSISTENCY`）4 类规则；接口 `GET /api/v1/platform/dq/rules`、`POST /api/v1/platform/dq/run`、`GET /api/v1/platform/dq/runs/latest`，支持定时巡检（`platform.dq.cron`，默认 `0 0 1 * * ?`），结果落库并通过 `DashboardWidgetExt` 注册 `dq-health`（`order=5`）在首页标红预警。
- 标品配置包（`platform/configpack/`）：`POST /api/v1/platform/config-packs/export`（导出统一字典/监控指标规则/报告模板/声明式语义视图，含 `schemaVersion` 与 payload SHA-256 `checksum`）、`POST /api/v1/platform/config-packs/import/dry-run`（`ADDED`/`MODIFIED`/`UNCHANGED` 差分）、`POST /api/v1/platform/config-packs/import/apply`（事务导入并留存前序快照）、`POST /api/v1/platform/config-packs/{historyId}/rollback`（按历史快照一键回滚）。
- 生产级 `./ext` 客户外挂脚手架（`tools/ext-customer-template/`）：仅 `provided` 依赖 `risk-ext-api` 与 Spring Boot 自动装配，包含 `CustomerZgriskPushListener`（`ExternalRiskPushExt`，五级分类变更 Webhook 推送）与 `CustomerSsoAuthProvider`（`AuthProviderExt`，行内 SSO Header/Token HMAC 验签）；编译后放入 `ext/`，由 `risk-app` 的 `PropertiesLauncher` 通过 `-Dloader.path=/app/ext` 热插拔加载：

```bash
mvn -f tools/ext-customer-template/pom.xml clean package
copy tools\ext-customer-template\target\customer-ext-1.0.0-SNAPSHOT.jar ext\
```

### 12.4 Docker 生产化双规格与备份恢复

- `deploy/docker/docker-compose.yml`：4 个核心容器配置 `deploy.resources.limits` CPU/内存硬限、`json-file` 日志滚动（`50m`×5）、`restart: unless-stopped`；`risk-app` 固化 `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError` 并挂载 `../../ext:/app/ext:ro`；新增可选 `redis` Profile（`profiles: ["redis"]`，镜像 `redis:7-alpine`，带健康检查与 256M 内存上限），配合 `PLATFORM_CACHE_PROVIDER=redis` 启用集群缓存。
- 双规格预设：`deploy/docker/.env.lite.example`（轻量版：仅 `masterdata`/`monitoring`/`integration` + `caffeine`）、`deploy/docker/.env.full.example`（完整版：全部 7 个切片 + 可选 Redis Profile）。
- 备份恢复：`deploy/docker/backup.ps1` 导出 MySQL（`mysqldump --single-transaction`）与 ClickHouse 表结构/行数快照至 `deploy/docker/backups/<timestamp>/`；`deploy/docker/restore.ps1 -BackupPath <目录>` 安全恢复并轮询 `/actuator/health` 健康校验。生产运维 SOP 见 `deploy/docker/OPS_RUNBOOK.md`。
- 双规格装配自动化测试 `DualEditionAssemblyTest` 验证 `lite` 仅含 3 个切片，`fivelevel`/`threelist`/`performance`/`stresstest` 控制器、DeleteGuard、DashboardWidget、路由与 `capabilities` 零残留。

### 12.5 Phase 4A 验收与性能压测命令

```bash
cd F:\company\risk-platform-backend

# 后端全量回归、架构门禁与打包
mvn clean verify

# Phase 3 全域金融精度对账回归
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json

# 轻量性能压测工具编译（JDK 17 HttpClient，无 JMeter/Gatling 依赖）
mvn -f tools/perf-benchmark/pom.xml clean package

# 对运行中的 Docker 沙箱执行场景 A（看板吞吐/P95）与场景 B（舱壁隔离）
java -jar tools/perf-benchmark/target/perf-benchmark-1.0.0-SNAPSHOT.jar \
  --base-url http://localhost:8080 --duration-seconds 5 --threads 20
# 输出性能报告：perf-report.md

# 双规格 Docker 配置校验
cd deploy/docker
docker compose --env-file .env.lite.example config > /dev/null
docker compose --env-file .env.full.example --profile redis config > /dev/null
```

Docker 冒烟脚本 `deploy/docker/smoke-test.ps1` 已增量覆盖 Phase 4A 探测项：语义视图查询（`v_portfolio_kpi_overview`）、数据质量探针规则与巡检/最新结果、标品配置包导出与 Dry-Run 差分、窄表看板接口（监控概览 / 绩效排名 / 压测摘要）。

## 13. Phase 4B 饱满演示数据与全系统重构收官

Phase 4B 在不改动后端 REST API 契约、Flyway 基线与 `phase3-suite` 对账基准的前提下，新增两份幂等演示种子脚本，为前端双主题驾驶舱与 17 个业务页提供真实生产观感的沙箱数据：

- **`deploy/docker/initdb/mysql/07_phase4b_rich_demo_seed_mysql.sql`**：全部使用 `INSERT IGNORE` 与固定演示主键，不覆盖 Phase 1～4A 既有种子；新增 10 个演示监控指标（`IND_P4B_001`～`IND_P4B_010`）及阈值参数、固定值映射、组合监控点绑定与产品包、特定资产类型、整改主单/明细、提醒事件、监控日志、压测情景/模板（`ST_DEMO_RICH_*`）/流动性系数与压测任务历史。
- **`deploy/docker/initdb/clickhouse/07_phase4b_rich_demo_seed_clickhouse.sql`**：在 `dwd_ptl_info` 写入 **20 个演示组合**（`P4B_PTL_*`，覆盖固收/混合/权益/现金/量化/FOF/可转债/指数增强/宏观对冲等策略）、`dwd_ast_info` **30+ 个演示标的**（`P4B_AST_*`）、**45 个连续交易日**（2026-12-03～2026-12-30，含 `DEMO_PTL_001` 早期日期补齐）的 `tag_ptl_perform_daily` / `tag_ptl_risk_daily` / `tag_ptl_fin_daily`、市场收益率曲线与报价、监控点值（正常/预警/审批/违规分布）、五级分类与历史、三单汇总/明细，以及带真实可读 `CALC_PROC` 公式的压测组合/资产/解释结果（`ST_DEMO_RICH_001`）；写入后自动触发 Phase 4A 物化视图 `ads_*` 聚合，既有对账夹具不受影响。
- **演示与验收**：按 10.3 节重建 Docker 沙箱（`docker compose down -v && docker compose up -d --build`）后，initdb 自动加载两份 `07_phase4b` 种子；为保障全新数据卷首次初始化时压测/4B 种子可先于应用 Flyway 落库，补充 `deploy/docker/initdb/mysql/04_phase3d_mysql_delta.sql`（与 `V3_4_0__init_stresstest_tables.sql` 表结构一致，并将该迁移建表语句改为幂等 `IF NOT EXISTS`，不改变任何表/列定义）。执行 `pwsh -File deploy/docker/smoke-test.ps1`（仅安装 Windows PowerShell 5.1 时使用 `powershell.exe -ExecutionPolicy Bypass -File deploy\docker\smoke-test.ps1`）可完成 4 容器健康、认证/能力守卫、17 业务页只读接口、压测任务与 Phase 4A/4B 探测项全链路验收（实测 `42/42 passed, 0 failed`），登录门户 `http://localhost:8080`（`padmin / Admin@12345`）即可体验驾驶舱 45 天连续曲线、20+ 组合与双主题 17 业务页。
- **重构收官状态**：Phase 1～4B 全部完成——后端 7 个垂直切片（主数据/集成/风险监控/五级分类/三单管理/绩效归因/压力测试）、ClickHouse 窄表与物化视图、资源舱壁隔离、声明式语义引擎、数据质量探针、配置包、Docker `lite`/`full` 双规格编排与 Phase 4B 饱满演示数据均已交付；前端双主题金融 Design System、统一通用件、驾驶舱与 17 个业务页交互精修完成，双主题 × 双分辨率 × 双规格验收记录见前端仓库 `docs/UI_VISUAL_QA_CHECKLIST.md`。整套新风险绩效平台重构正式收官。

