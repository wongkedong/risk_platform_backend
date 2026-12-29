# Phase 3A — TASK 1：底座 4 处缺口补齐与 `MasterDataReadContract` 契约

> **所属阶段**：Phase 3A（前置底座与契约冻结）
> **前置依赖**：Phase 2 全部完成且 `mvn clean verify` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **主应用 ClickHouse 数据源装配**：在 `platform/config/` 新增 `ClickHouseDataSource`（条件/配置驱动 `platform.clickhouse.*`），显式以 `@Qualifier("clickHouseDataSource")` 与主库 MySQL `PlatformDataSource` 区分，并提供可注入的 `ClickHouseCollapseWriter` Bean。
2. **公共流式导出工具 `platform/export/`**：提供 Excel（XLSX 流式）与 CSV 导出工具 `StreamExportWriter`，内置 **CSV 公式注入防护**（以 `=`、`+`、`-`、`@`、`\t`、`\r` 开头的单元格值前置单引号转义）。
3. **事务后领域事件桥接 `platform/event/`**：实现 `DomainEventPublisher`（基于 Spring `ApplicationEventPublisher` + `@TransactionalEventListener(phase = AFTER_COMMIT)`），将业务域发布的 `DomainEvent` 自动桥接给 `CacheInvalidationService`（触发 L1 精准失效）与 `./ext` 外挂监听者。
4. **升级 `ArchitectureGatesTest`**：新增对 `com.jxrisk.app.features..` 的垂直切片隔离规则：
   - 禁止不同业务切片之间直接依赖对方的 `internal`/`repository`/`infrastructure`/`controller` 包；
   - 禁止 `features/masterdata` 依赖 `features/integration`；
   - 禁止 `platform/` 反向依赖 `features/*`。
5. **在 `risk-ext-api` 发布 `MasterDataReadContract`**：定义供 Phase 3B/3C/3D 及 `integration` 消费的公开只读接口与 DTO（组合、标的、分类树、标签、基准/曲线查询）。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写具体 `masterdata` 或 `integration` 业务 Repository / Controller（留给 TASK 2~4）。
- 不修改现有 `cebrisk_2.sql` 或 ClickHouse 表结构。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `risk-ext-api/src/main/java/com/jxrisk/ext/api/masterdata/`（`MasterDataReadContract.java`、`PortfolioSummary.java`、`AssetSummary.java`、`ClassNodeView.java`、`LabelView.java`、`BenchmarkSummary.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/config/ClickHouseDataSource.java`（及配置属性绑定 `ClickHouseProperties.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/export/StreamExportWriter.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/event/DomainEventPublisher.java` & `CacheInvalidationEventListener.java`
- **修改** `risk-app/src/main/resources/application.yml`（先核对现有配置再增量补充 `platform.clickhouse.*` 与 `features.masterdata.enabled=true`、`features.integration.enabled=true`）
- **修改** `risk-app/src/test/java/com/jxrisk/app/ArchitectureGatesTest.java`（新增 `features.*` 切片边界规则）
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/export/StreamExportWriterTest.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/event/DomainEventBridgeTest.java`

---

## 3. 详细技术规格

### 3.1 `ClickHouseDataSource` 双库显式区分
- `PlatformDataSource`（MySQL）保持 `@Primary`，防止 Spring Boot 自动装配冲突。
- `ClickHouseDataSource` 使用 `@Qualifier("clickHouseJdbcTemplate")` / `@Qualifier("clickHouseDataSource")` 暴露；通过 `platform.clickhouse.enabled`（默认 `true`）控制启用。

### 3.2 `DomainEventPublisher` 与缓存联动
- `publishAfterCommit(DomainEvent event)`：若当前处于活动事务中，仅在事务 `AFTER_COMMIT` 阶段执行投递；若事务回滚，严禁触发 `CacheInvalidationService`；若无活动事务则立即同步投递。
- `CacheInvalidationEventListener` 根据 `event.affectedBizDates()` + `event.affectedResources()` 调用 `CacheInvalidationService` 执行 L1 精准失效并写入 `jx_acl_cache_invalidation_log`。

### 3.3 `MasterDataReadContract` 核心方法
- `findPortfoliosByIds(Collection<String> portIds, LocalDate bizDate)` → `List<PortfolioSummary>`
- `findAssetsByIds(Collection<String> secIds, LocalDate bizDate)` → `List<AssetSummary>`
- `getClassTree(String rootCode)` → `List<ClassNodeView>`
- `findLabelsByIds(Collection<String> labelIds)` → `List<LabelView>`
- `findBenchmarksByCodes(Collection<String> schemeIds)` → `List<BenchmarkSummary>`

---

## 4. 依赖与防回归约束

- `risk-ext-api` 新增 DTO 必须为不可变 `record`，严禁引用 `risk-app` 内部类或数据库实体。
- 所有 Phase 1 与 Phase 2 既有测试必须保持全绿。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3A-1-01 | 正常 | `StreamExportWriter` 导出含 `=SUM(A1:A2)`、`+123`、`-cmd`、`@foo` 的数据为 CSV | 危险前缀单元格均被前置单引号转义，Excel 正常打开无公式执行 |
| T3A-1-02 | 正常/事务 | 事务提交时调用 `publishAfterCommit`，与事务回滚时调用对比 | 提交后触发 L1 缓存失效；回滚时不触发任何失效 |
| T3A-1-03 | 门禁 | 模拟 `features.masterdata` import `features.integration` 或 `platform` import `features.*` | `ArchitectureGatesTest` 立即失败报错 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 4 个底座缺口与 `MasterDataReadContract` 全部落地，单测与升级后的架构门禁 100% 通过。

### 可执行验收命令
```bash
mvn test -pl risk-ext-api,risk-app -Dtest="StreamExportWriterTest,DomainEventBridgeTest,ArchitectureGatesTest"
```