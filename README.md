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
│  │  └─ features/               # 垂直切片：masterdata（主数据域）、integration（集成与导入导出域）、monitoring（风险监控域）、fivelevel（五级分类域）、threelist（三单管理域）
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
- 预留开关命名：`features.monitoring.enabled`、`features.fivelevel.enabled`、`features.threelist.enabled`、`features.performance.enabled`、`features.stresstest.enabled`（Phase 3B/3C/3D）。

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

## 8. Docker 一键部署与数据库瘦身（752→134）

### 8.1 数据库瘦身基线

- 基线共 752 张表（MySQL `cebrisk` 471 张 + ClickHouse `chdb` 281 张），瘦身后仅保留 Phase 1～3B 所需的 **134 张核心表**（MySQL 88 + ClickHouse 46），**瘦身 82.2%**。
- 初始化脚本（容器首次启动自动按序执行）：
  - `deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql`（88 张）、`02_demo_seed_mysql.sql`（幂等合成演示种子）
  - `deploy/docker/initdb/clickhouse/01_clickhouse_slim_ddl.sql`（46 张）、`02_demo_seed_clickhouse.sql`
  - 最终保留表清单与源码表引用查漏补缺记录：`deploy/docker/initdb/README_TABLES.md`
- `jx_acl_task`、`jx_acl_idempotency`、`jx_acl_cache_invalidation_log` 由 `risk-app` 启动时 Flyway 执行 `V1_0_0__init_jx_acl_tables.sql` 自动创建，不计入 88+46 张基线表。
- 保留历史表名/列名与排序键（如 `FUND_SORCE`、`CUSTER_NAME`、`REUSLT_FILE`、`rule_maped_logic`、`GRD_ID`、`LAST_PERIOD_BANLANCE`），不修改业务代码。

### 8.2 4 容器拓扑与端口

| 容器/服务 | 镜像/构建 | 宿主机端口 | 容器内端口 | 健康检查 | 数据卷/挂载 |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `mysql` | `mysql:8.0`（`--lower_case_table_names=1` + utf8mb4） | `13306` | `3306` | `mysqladmin ping` | `mysql_data`；`initdb/mysql` 只读挂载 |
| `clickhouse` | `clickhouse/clickhouse-server:24.8` | `18123` / `19000` | `8123` / `9000` | `clickhouse-client --query "SELECT 1"` | `ch_data`；`initdb/clickhouse` 只读挂载 |
| `risk-app` | 本仓库 `Dockerfile`（多阶段 + 非 root + `-Dloader.path=/app/ext`） | `18080` | `8080` | `GET /actuator/health` | `../../ext:/app/ext:ro` |
| `risk-portal` | 复用 `risk-platform-ui/deploy/docker/Dockerfile` | `8080` | `80` | `GET /` 返回 200 | Nginx upstream `risk-app:8080`，`/api/v1/acl/tasks/` 已关闭 `proxy_buffering` |

唯一推荐访问入口：`http://localhost:8080`；后端直连健康检查：`http://localhost:18080/actuator/health`。

### 8.3 一键启动 / 停止 / 重置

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

### 8.4 演示账号与数据说明

- `padmin / Admin@12345`：超级管理员（与 `phase2_task1_auth_seed.sql` 主键兼容），展示 15 个核心页面菜单。
- `demo / Admin@12345`：普通业务测试账号，按 `ROLE_BIZ` 仅展示业务切片菜单。
- 全部数据为合成演示数据（无真实客户/生产资产/生产密码）；`jxd_datamodel_datasource` 中沙箱演示 MySQL 连接为 `root/demo`，ClickHouse 为 `default/空密码`，生产环境必须覆盖为强凭据。
- 登录需图形验证码；`GET /api/v1/platform/capabilities` 等受保护接口需携带登录后返回的 Bearer Token（未认证返回 401/错误码 `70001`）。

### 8.5 Docker 环境变量（`deploy/docker/.env.example`）

| 变量 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `PORTAL_PORT` / `APP_PORT` | `8080` / `18080` | 门户与后端宿主机映射端口 |
| `MYSQL_PORT` / `CLICKHOUSE_HTTP_PORT` / `CLICKHOUSE_NATIVE_PORT` | `13306` / `18123` / `19000` | 数据库宿主机映射端口 |
| `DB_JDBC_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:mysql://mysql:3306/cebrisk?...` / `root` / `demo` | 容器内 MySQL 连接；`DB_PASSWORD` 默认与 Task 2 种子一致 |
| `PLATFORM_CLICKHOUSE_ENABLED` / `PLATFORM_CLICKHOUSE_JDBC_URL` / `PLATFORM_CLICKHOUSE_USERNAME` / `PLATFORM_CLICKHOUSE_PASSWORD` | `true` / `jdbc:ch://clickhouse:8123/chdb` / `default` / 空 | 容器内 ClickHouse 连接 |
| `CLICKHOUSE_DB` / `CLICKHOUSE_DEFAULT_ACCESS_MANAGEMENT` | `chdb` / `1` | 初始化 `chdb` 并允许容器网络访问 `default` 用户 |
| `PLATFORM_JWT_SECRET` / `PLATFORM_JWT_ISSUER` / `PLATFORM_JWT_ACCESS_TTL` / `PLATFORM_JWT_REFRESH_TTL` | 演示占位密钥 / `risk-platform` / `30m` / `7d` | JWT 参数，生产必须替换密钥 |
| `FEATURES_MASTERDATA_ENABLED` / `FEATURES_MONITORING_ENABLED` / `FEATURES_FIVELEVEL_ENABLED` / `FEATURES_THREELIST_ENABLED` / `FEATURES_INTEGRATION_ENABLED` | `true` | 5 个切片开关，可逐项置 `false` 验证能力裁剪 |
| `MANAGEMENT_HEALTH_DB_ENABLED` | `false` | 沙箱禁用内置 DB 组合健康检查（ClickHouse JDBC `isValid()` 不受支持）；MySQL/ClickHouse 由各自容器健康检查保障 |

容器内固定使用 `SPRING_PROFILES_ACTIVE=docker`（配置见 `risk-app/src/main/resources/application-docker.yml`），容器部署时 JVM 参数为 `-Dloader.path=/app/ext -jar /app/app.jar`。

### 8.6 冒烟脚本与人工点检

```bash
cd F:\company\risk-platform-backend

# PowerShell 7（推荐）
pwsh -File deploy/docker/smoke-test.ps1

# 仅安装 Windows PowerShell 5.1 时
powershell -ExecutionPolicy Bypass -File deploy\docker\smoke-test.ps1
```

脚本自动检查前端入口、`/actuator/health`、验证码/登录/JWT、`profile`/`capabilities`、15 个核心页面只读 API、`DEMO_INDICATOR_LIST` 只读 SQL 试跑与未认证 401（共 23 项），输出 `[PASS]`/`[FAIL]` 与耗时，全部通过退出码 `0`。10 分钟人工点检步骤见 `deploy/docker/SMOKE_CHECKLIST.md`。

### 8.7 国内镜像加速提示

- Docker Desktop → Settings → Docker Engine 的 `registry-mirrors` 可配置国内镜像地址（如 `https://docker.1ms.run`、`https://docker.m.daocloud.io`，按网络情况自行调整并重启 Docker）；若镜像站不可用可预拉取基础镜像或离线 `docker load`。
- Maven 首次镜像构建需下载依赖，可在 `~/.m2/settings.xml` 配置阿里云等国内 Maven 镜像源加速；后续构建会复用本地缓存。
- 前端 `pnpm` 依赖可配置 `npm config set registry https://registry.npmmirror.com`（或使用企业内网镜像）。
- 若宿主机 8080 已被其他服务占用，先停止占用进程或调整 `.env` 中 `PORTAL_PORT`（例如 `8090`），再执行 `docker compose up -d risk-portal`。

## 9. 验收测试命令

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
```
