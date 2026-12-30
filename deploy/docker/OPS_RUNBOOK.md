# Risk Platform 生产交付运维手册（Phase 4A）

> 适用范围：`risk-platform-backend` + `risk-platform-ui` 双仓库，Docker Compose 生产化交付。
> 所有命令默认在 `F:\company\risk-platform-backend\deploy\docker`（或标明为仓库根目录）执行。

## 1. 交付拓扑与服务端口

| 服务 | Compose 服务名 | 宿主机端口 | 容器端口 | 说明 |
| :--- | :--- | :---: | :---: | :--- |
| 门户 Nginx | `risk-portal` | `${PORTAL_PORT:-8080}` | 80 | 唯一推荐访问入口，反代 `/api/v1/**` |
| 后端应用 | `risk-app` | `${APP_PORT:-18080}` | 8080 | `-Dloader.path=/app/ext`，健康检查 `/actuator/health` |
| MySQL | `mysql` | `${MYSQL_PORT:-13306}` | 3306 | 业务库 `${MYSQL_DATABASE:-cebrisk}` |
| ClickHouse | `clickhouse` | `${CLICKHOUSE_HTTP_PORT:-18123}` / `${CLICKHOUSE_NATIVE_PORT:-19000}` | 8123 / 9000 | 分析库 `${CLICKHOUSE_DB:-chdb}` |
| Redis（可选） | `redis` | `${REDIS_HOST_PORT:-16379}` | 6379 | 仅 `--profile redis` 启用，256M 内存上限 |

`risk-app` 已固化 JVM 参数 `-XX:MaxRAMPercentage=70.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError`；4 个核心容器均配置 `deploy.resources.limits`、`restart: unless-stopped` 与 `json-file` 日志滚动（`max-size: 50m`、`max-file: 5`）。`../../ext` 以只读卷挂载到容器 `/app/ext`。

## 2. `lite` / `full` 双规格切换

- 轻量版 `deploy/docker/.env.lite.example`：仅开启 `masterdata`、`monitoring`、`integration`，关闭 `fivelevel`、`threelist`、`performance`、`stresstest`，缓存 `PLATFORM_CACHE_PROVIDER=caffeine`，适合 4C8G 单机。
- 完整版 `deploy/docker/.env.full.example`：开启全部 7 个垂直切片，缓存默认 `caffeine`，可叠加 `--profile redis` 切换集群缓存。

切换步骤（以 lite → full 为例）：

```powershell
cd F:\company\risk-platform-backend\deploy\docker
docker compose --env-file .env.full.example up -d --force-recreate risk-app
# 同时切换门户/数据库编排参数时：
docker compose --env-file .env.full.example up -d
```

校验：

```powershell
docker compose --env-file .env.lite.example config > $null
docker compose --env-file .env.full.example --profile redis config > $null
docker compose --env-file .env.full.example ps
curl.exe -s http://localhost:18080/actuator/health
```

`lite` 模式下被关闭切片的 Controller、DeleteGuard、DashboardWidget、路由与 `capabilities` 模块描述均不会注册（由 `DualEditionAssemblyTest` 自动化验证）。若需自定义环境，请复制 `.env.full.example` 为 `.env` 并修改 `FEATURES_*_ENABLED` 开关后执行 `docker compose --env-file .env up -d`。

## 3. Caffeine ↔ Redis 缓存切换

缓存实现由配置键 `platform.cache.provider` 控制，Compose 通过环境变量 `PLATFORM_CACHE_PROVIDER` 透传，默认 `caffeine`。

### 3.1 切换至 Redis 集群缓存模式

1. 编辑环境文件（如 `.env.full.example` 或 `.env`）：
   ```dotenv
   PLATFORM_CACHE_PROVIDER=redis
   REDIS_HOST=redis
   REDIS_PORT=6379
   REDIS_HOST_PORT=16379
   REDIS_PASSWORD=
   ```
2. 启用 `redis` Profile 启动/重建：
   ```powershell
   cd F:\company\risk-platform-backend\deploy\docker
   docker compose --env-file .env.full.example --profile redis up -d
   docker compose --env-file .env.full.example --profile redis ps
   ```
3. 验证：`redis` 容器为 `Up (healthy)`；`risk-app` 日志无 Redis 连接异常；`GET /api/v1/platform/dicts/sys/SYS_STATUS` 等缓存接口正常；可通过 `docker exec <redis容器> redis-cli PUBSUB CHANNELS` 观察 `platform:cache:invalidation` 频道。

### 3.2 切换回 Caffeine 本地缓存

1. 将环境文件中 `PLATFORM_CACHE_PROVIDER=caffeine`。
2. 重建 `risk-app`（无需启动 redis Profile，可随后 `docker compose --profile redis down --remove-orphans` 回收 Redis 容器，数据卷 `redis_data` 保留）：
   ```powershell
   docker compose --env-file .env.full.example up -d --force-recreate risk-app
   ```

说明：`caffeine` 模式为进程内 L1/L2/L3 八段式缓存；`redis` 模式由 `RedisCacheConfiguration` 装配 `RedisResultCache` 与 `CacheInvalidationBroadcaster`，通过 Redis Pub/Sub 广播 `DomainEvent` 缓存失效消息。切换期间不影响 MySQL/ClickHouse 持久化数据。`MANAGEMENT_HEALTH_REDIS_ENABLED` 默认 `false`（Caffeine 模式避免 Redis 健康探针导致 `/actuator/health` 降级）；Redis 健康后可按需设为 `true`。

## 4. 标品配置包导入 / 回滚 SOP

涉及接口（需携带 `Authorization: Bearer <accessToken>`，默认地址 `http://localhost:8080`）：

| 操作 | 方法与路径 |
| :--- | :--- |
| 导出标准 JSON 包 | `POST /api/v1/platform/config-packs/export` |
| Dry-Run 差分预览 | `POST /api/v1/platform/config-packs/import/dry-run` |
| 事务导入 | `POST /api/v1/platform/config-packs/import/apply` |
| 一键回滚 | `POST /api/v1/platform/config-packs/{historyId}/rollback` |

配置包覆盖四类标品配置：统一字典（`dictionaries`，支持 `sys`/`upms`/`jxu` 三轨）、监控指标规则（`monitoringRules`，`li_isup_indicator`）、报告模板（`reportTemplates`，`tm_custom_template`）、声明式语义视图（`semanticViews`，`dm_semantic_view` + `dm_semantic_field`）。包结构包含 `schemaVersion`、`checksum`（payload 的 SHA-256）与 `payload`；校验和不匹配会返回 `10001`。

推荐操作流程：

```bash
# 1. 获取 Token（示例通过门户验证码登录，生产请使用实际认证流程）
TOKEN="<accessToken>"

# 2. 从源环境导出
curl -s -X POST http://localhost:8080/api/v1/platform/config-packs/export \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"packName":"prod-config-pack"}' > pack.json

# 3. 目标环境 Dry-Run 差分预览（ADDED / MODIFIED / UNCHANGED）
curl -s -X POST http://localhost:8080/api/v1/platform/config-packs/import/dry-run \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  --data-binary @pack.json

# 4. 确认差异后正式事务导入，记录返回的 historyId（同时返回 packHistoryId）
curl -s -X POST http://localhost:8080/api/v1/platform/config-packs/import/apply \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  --data-binary @pack.json

# 5. 如需回滚（每个 historyId 仅允许回滚一次）
curl -s -X POST http://localhost:8080/api/v1/platform/config-packs/<historyId>/rollback \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{}'
```

回滚机制：`apply` 前会将本次新增/修改条目的前序快照写入 `sys_config_pack_history.snapshot_json`；回滚时按快照还原修改项并删除新增项，同时在历史表追加 `operation=ROLLBACK` 记录并将原记录 `rolled_back=1`。生产变更前仍建议先执行第 6 节备份。

## 5. `./ext` 客户外挂热部署

外挂契约位于 `risk-ext-api`，`risk-app` 通过 Spring Boot `PropertiesLauncher` 的 `-Dloader.path=/app/ext` 扫描 `/app/ext/*.jar`（Compose 已把仓库根目录 `ext/` 只读挂载至 `/app/ext`），主干代码零侵入。

生产级客户外挂样板位于 `tools/ext-customer-template/`，包含 `CustomerZgriskPushListener`（`ExternalRiskPushExt`，五级分类变更后按配置 Webhook 推送）与 `CustomerSsoAuthProvider`（`AuthProviderExt`，行内 SSO Header/Token HMAC 验签登录）。

```powershell
cd F:\company\risk-platform-backend

# 1. 编译外挂 JAR（零依赖 risk-app）
mvn -f tools/ext-customer-template/pom.xml clean package

# 2. 放入 ext 目录（运行期实际目录为仓库根目录 ext/）
Copy-Item tools\ext-customer-template\target\customer-ext-1.0.0-SNAPSHOT.jar ext\

# 3. 仅重启 risk-app 即完成热插拔（无需重新构建镜像）
cd deploy\docker
docker compose --env-file .env.full.example restart risk-app
docker compose --env-file .env.full.example logs --tail=100 risk-app
```

加载验证：`GET /api/v1/platform/capabilities` 应出现 `customer-ext` 模块；卸载时移除 `ext/` 下对应 JAR 后重启 `risk-app` 即可，主程序不受影响。

外挂配置键（通过环境变量或 Spring 配置注入）：

| 配置键 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `ext.zgrisk.enabled` | `true` | zgrisk 推送开关 |
| `ext.zgrisk.webhook-url` | 空 | Webhook 地址，空则跳过推送 |
| `ext.zgrisk.api-key` | 空 | 可选 `X-Api-Key` 请求头 |
| `ext.zgrisk.timeout-ms` | `3000` | 推送超时毫秒 |
| `ext.sso.enabled` | `true` | 是否接管登录（`@Primary AuthProviderExt`）；置 `false` 保留默认 DB 认证 |
| `ext.sso.shared-secret` | 空 | SSO HMAC-SHA256 共享密钥，启用时必填 |
| `ext.sso.token-header` | `X-SSO-Token` | Token 模式请求头 |
| `ext.sso.user-header` / `timestamp-header` / `signature-header` | `X-SSO-User` / `X-SSO-Timestamp` / `X-SSO-Signature` | Header 验签模式请求头 |
| `ext.sso.roles-header` / `tenant-header` | `X-SSO-Roles` / `X-SSO-Tenant` | 角色（逗号分隔）与租户请求头 |
| `ext.sso.default-tenant` | `ORG-ROOT` | 默认机构 |
| `ext.sso.max-clock-skew-seconds` | `300` | Header 时间戳允许偏差 |

> 注意：`CustomerSsoAuthProvider` 以 `@Primary` 注册，默认生效；上线初期若仍需使用 `padmin` 本地密码登录，请先设置 `ext.sso.enabled=false`，完成 SSO 联调后再打开。

## 6. 数据质量探针巡检与排障

- 规则与结果表：`sys_dq_rule`（Flyway `V4_1_0__init_dq_and_config_pack.sql` 内置 4 条规则种子）、`sys_dq_run_log`。
- 内置规则类型：`MISSING_VALUATION`（活跃组合当前平台日无 `dwd_val_detail`）、`DUPLICATE_PRIMARY_KEY`（主键重复）、`NULL_RATE_SPIKE`（关键列空值率突增）、`PLATFORM_DATE_CONSISTENCY`（`sys_date` 与 `jxu_sys_date` 双平台日一致）。
- 接口（`/api/v1/platform/dq`）：`GET /rules`、`POST /run`（可传 `{"bizDate":"yyyy-MM-dd"}`，缺省取平台日）、`GET /runs/latest`。
- 首页卡片：`DashboardWidgetExt` 注册 `widgetId="dq-health"`、`order=5`，最新巡检状态 `FAILED` 时前端标红预警。
- 定时巡检：默认每天 `01:00`（Spring 属性 `platform.dq.cron`，默认 `0 0 1 * * ?`），也可通过接口手工触发。

```bash
curl -s -X POST http://localhost:8080/api/v1/platform/dq/run \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{}'
curl -s http://localhost:8080/api/v1/platform/dq/runs/latest \
  -H "Authorization: Bearer $TOKEN"
```

常见排障：

| 现象 | 排查与处理 |
| :--- | :--- |
| 巡检规则 `FAILED` 且 `detail.error` 含 ClickHouse 连接信息 | 检查 `clickhouse` 容器健康状态与 `PLATFORM_CLICKHOUSE_*` 配置；确认 `chdb.dwd_val_detail` / `dwd_ptl_info` 表存在 |
| `MISSING_VALUATION` 报缺失组合 | 核对该组合是否在 `dwd_ptl_info` 活跃区间内，以及 `dwd_val_detail.VALID_DATE` 是否等于当前平台日；确认入湖 ETL 任务成功 |
| `PLATFORM_DATE_CONSISTENCY` 失败 | 查看 `GET /api/v1/platform/biz-date`，必要时由管理员执行 `POST /api/v1/platform/biz-date/advance` 修复双表平台日 |
| `NULL_RATE_SPIKE` 报某列突增 | 对照上一日期空值率排查上游字段映射/清洗；查看 `detail.rates` 与 `detail.spikeColumns` |
| 首页卡片未变红/无数据 | 确认 `dq-health` 卡片已注册、最新巡检已执行；查询 `SELECT * FROM sys_dq_run_log ORDER BY id DESC LIMIT 20` |
| 定时巡检未触发 | 检查 `risk-app` 日志与 `platform.dq.cron` 配置；可先手工 `POST /run` 验证规则本身 |

## 7. 备份与恢复 SOP

### 7.1 备份

在沙箱/生产 4 容器健康运行时执行（PowerShell 7 或 Windows PowerShell 5.1 均可）：

```powershell
cd F:\company\risk-platform-backend
powershell -ExecutionPolicy Bypass -File deploy\docker\backup.ps1
```

默认输出至 `deploy/docker/backups/<yyyyMMdd-HHmmss>/`：

- `<db>-mysql-<timestamp>.sql`：`mysqldump --single-transaction --routines --triggers --events` 逻辑备份；
- `<chdb>-clickhouse-schema.sql`：ClickHouse 各表 `SHOW CREATE TABLE` 结构快照；
- `clickhouse-row-counts.tsv`：ClickHouse 各表行数快照；
- `backup-manifest.json`：备份元数据清单（供恢复脚本定位文件）。

可选参数：`-BackupPath <目录>` 自定义输出目录；`-EnvFile <路径>` 指定环境文件（默认 `.env`，不存在回退 `.env.example`）；`-ComposeFile <路径>`。

### 7.2 恢复（破坏性覆盖，操作前务必二次确认）

```powershell
cd F:\company\risk-platform-backend
powershell -ExecutionPolicy Bypass -File deploy\docker\restore.ps1 `
  -BackupPath deploy\docker\backups\20261230-142221
```

执行内容：校验备份目录与 manifest/MySQL 备份文件非空 → 通过运行中的 `mysql` 容器导入逻辑备份并执行 `SELECT 1` 验证 → 若存在 ClickHouse 结构快照则通过 `clickhouse-client --multiquery` 恢复（可用 `-SkipClickHouse` 跳过）→ 轮询 `http://localhost:18080/actuator/health` 验证 `status=UP`（可用 `-SkipHealthCheck` 跳过，超时时间 `-HealthTimeoutSec` 默认 90s）。

恢复后检查：`docker compose ps` 容器均 `healthy`、`/actuator/health` 为 `UP`、关键业务接口与 `smoke-test.ps1` 冒烟通过。若只恢复 MySQL，执行 `restore.ps1 -BackupPath <目录> -SkipClickHouse`；ClickHouse 结构恢复遇到已存在同名对象时需先评估是否清理或改用增量迁移脚本（`deploy/docker/initdb/clickhouse/06_phase4a_clickhouse_narrow_mv.sql`）。

## 8. 性能压测与验收命令

```bash
cd F:\company\risk-platform-backend

# 轻量压测工具编译（JDK 17 HttpClient，无重型依赖）
mvn -f tools/perf-benchmark/pom.xml clean package

# 对运行中的 Docker 沙箱执行场景 A（看板吞吐/P95）与场景 B（舱壁隔离）
java -jar tools/perf-benchmark/target/perf-benchmark-1.0.0-SNAPSHOT.jar \
  --base-url http://localhost:8080 --duration-seconds 5 --threads 20

# 结果写入当前目录 perf-report.md；可用 --output 指定路径
# 其他参数：--username padmin --password Admin@12345 --captcha-code <code> --token <jwt>
#          --max-p95-ms 200 --max-degradation-percent 50 --background-threads 6
```

冒烟与全量回归：

```bash
powershell -ExecutionPolicy Bypass -File deploy\docker\smoke-test.ps1
mvn clean verify
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json
```
