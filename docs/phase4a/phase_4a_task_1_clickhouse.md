# Phase 4A — TASK 1：ClickHouse 主题窄表/物化视图、资源舱壁隔离与 Caffeine/Redis 双模缓存

> **所属阶段**：Phase 4A（性能质变核心底座）
> **前置依赖**：Phase 3D 完成且 `mvn clean verify` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **新增 4 张 ClickHouse 主题窄表与物化视图**（`deploy/docker/initdb/clickhouse/06_phase4a_clickhouse_narrow_mv.sql`）：
   - `ads_monitoring_overview_daily` + `mv_monitoring_overview_daily`：按 `(SUP_DATE, SUP_FREQUENCY, SUP_STAT)` 预聚合 `li_isup_point_val` 预警/审批/违规计数，加速监控概览看板。
   - `ads_performance_rank_narrow` + `mv_performance_rank_narrow`：从 `tag_ptl_perform_daily`（558 列）与 `tag_ptl_risk_daily`（483 列）抽取核心 18 列高频展示指标（净值、日/年化收益、最大回撤、夏普、胜率），按 `toYYYYMM(VALID_DATE)` 分区，彻底避开 500 列宽表扫描。
   - `ads_fivelevel_summary_daily` + `mv_fivelevel_summary_daily`：按 `(BATCH_DATE, FUND_SORCE, PERIOD_REVIEW_RES)` 预聚合五级分类资产笔数与余额。
   - `ads_stresstest_summary` + `mv_stresstest_summary`：按 `(TEST_ID, PORT_ID)` 抽取压测核心 12 列摘要指标（净资产、轻/中/重度净值跌幅与流动性覆盖率）。
2. **高频看板读路径切换（带安全降级）**：改造 `OverviewRepository`、`WinRateRepository`、`FiveLevelRepository`、`StressResultRepository` 的高频汇总查询优先读取上述窄表；若窄表无数据或未开启 `platform.clickhouse.narrow-views-enabled`（默认 `true`），自动降级回原宽表查询，保证平滑兼容。
3. **查询 vs 重计算资源舱壁隔离**（`platform/resilience/`）：
   - 建立独立有界线程池与并发信号量：`query-fast`（交互查询，超时 10s）、`compute-heavy`（压测/重算，最大并发可配，默认 2）、`export-stream`（流式导出，最大并发可配，默认 4）；
   - 重型任务队列满时快速拒绝并返回标准错误码 `50301`（HTTP 429/503），严禁拖死交互查询线程池。
4. **Caffeine ↔ Redis 双模缓存切换验收**：
   - 通过 `platform.cache.provider=caffeine|redis` 实现无缝切换（默认 `caffeine` 零外部依赖；`redis` 模式接入 Spring Data Redis + Pub/Sub 广播 `DomainEvent` 失效消息）；
   - 编写双模一致性测试，验证 `DomainEvent` 发布后缓存精准失效。

### Out-of-Scope（本 Task 严禁触碰）
- 不修改现有宽表 DDL 或破坏 `phase3-suite` 对账基线。
- 不实现声明式语义引擎（留给 TASK 2）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `deploy/docker/initdb/clickhouse/06_phase4a_clickhouse_narrow_mv.sql`
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/resilience/`（`WorkloadBulkheadProperties.java`、`WorkloadBulkheadConfiguration.java`、`BulkheadExecutor.java`）
- **新增/修改** `risk-app/src/main/java/com/jxrisk/app/platform/cache/`（`RedisCacheConfiguration.java`、`CacheInvalidationBroadcaster.java`）
- **修改** `risk-app/src/main/resources/application.yml` & `application-docker.yml`（新增 `platform.clickhouse.narrow-views-enabled`、`platform.resilience.*`、`platform.cache.provider`）
- **修改** 高频看板 Repository（`OverviewRepository`、`WinRateRepository`、`FiveLevelRepository`、`StressResultRepository`）增加窄表优先读路径
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/resilience/WorkloadBulkheadTest.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/cache/DualCacheProviderTest.java`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4A-1-01 | 正常/CK | 在干净 CK 执行 `06_phase4a_clickhouse_narrow_mv.sql` 并插入样本数据 | 4 张窄表与物化视图自动聚合，查询结果与宽表聚合误差为 `0` |
| T4A-1-02 | 韧性/隔离 | 打满 `compute-heavy` 信号量时并发发起 20 个 `query-fast` 请求 | `compute-heavy` 超限请求返回 `50301`，`query-fast` 全部在 100ms 内正常返回 |
| T4A-1-03 | 正常/缓存 | 分别在 `caffeine` 与 `redis`（Mock/容器）模式下触发 `DomainEvent` 失效 | 两种模式均精准清除对应八段式缓存 Key |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="WorkloadBulkheadTest,DualCacheProviderTest,ArchitectureGatesTest"
```