# Phase 3C — TASK 1：增量瘦身 DDL、`userscaleconfig` 与 `competitiongroup`

> **所属阶段**：Phase 3C（切片初始化、增量沙箱 DDL 与基础配置/同业组子域）
> **前置依赖**：Phase 3B 与 3B_A 完成且 `mvn clean verify` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **补齐 Phase 3C 增量瘦身 DDL**（联动 `phase3B_A` 的 `deploy/docker/initdb/`）：
   - 新增 `deploy/docker/initdb/mysql/03_phase3c_mysql_delta.sql`：从 `cebrisk_2.sql` 抽取 Phase 3C 所需的 10 张 MySQL 表（`ptl_panel_info`、`ptl_report_his_info`、`ptl_card_info`、`ptl_card_comment_info`、`ptl_current_card_form_cols`、`tm_chart_panel_collect`、`tm_custom_template`、`user_scale_config`、`tm_campisi_mapping`、`ptl_kind_conf_info`），全部使用 `CREATE TABLE IF NOT EXISTS`。
   - 新增 `deploy/docker/initdb/clickhouse/03_phase3c_clickhouse_delta.sql`：从 `chdb` CSV 抽取 Phase 3C 所需的绩效/风险/财务/归因/排名/同业组及合规辅助表（明确剔除所有随机后缀、`_test`、`_bak`、`_old` 与 `Log` 引擎垃圾表）。
2. **初始化 `features/performance` 切片**：
   - 在 `DomainEvent` 增补 `EVENT_PERFORMANCE_CONFIG_CHANGED`、`EVENT_REPORT_CHANGED` 常量。
   - 注册 `FeatureModuleDescriptor("performance", "绩效归因与组合分析域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)` 控制。
3. **实现 `userscaleconfig`（用户规模分档配置）**：MySQL 读写 `user_scale_config`（校验 6 个非空无默认列与分档区间不重叠），变更事务提交后发布 `EVENT_PERFORMANCE_CONFIG_CHANGED` 触发 L1 缓存失效。
4. **实现 `competitiongroup`（同业竞争组）**：显式绑定 ClickHouse 只读查询 `tag_ptl_group`（60 列，`SHARPE_MEDIAN_*`/`CALMAR_MEDIAN_*`）、`tag_ptl_group_fund`（50 列，`SHARP_*`/`KARMA_*`）、`tag_ptl_performance_rank`（25 列，`START_DATE`/`END_DATE` 为 `DateTime`），组合基础属性通过 `MasterDataReadContract` 补全。
5. **注册 `EntityDeleteGuardExt`**：当组合被 `ptl_panel_info` / `tm_chart_panel_collect` 引用时拦截主数据删除并返回 `GuardDecision.deny(...)`。

### Out-of-Scope（本 Task 严禁触碰）
- 不纳入 `ptl_portfolio`、`ptl_user_port`、`ptl_sec_valution`、`li_mst_bank_netvalue`、`dwd_brinson_data`。
- 不实现胜率、归因与报告子域（留给 TASK 2、TASK 3）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `deploy/docker/initdb/mysql/03_phase3c_mysql_delta.sql`
- **新增** `deploy/docker/initdb/clickhouse/03_phase3c_clickhouse_delta.sql`
- **修改** `risk-ext-api/src/main/java/com/jxrisk/ext/api/DomainEvent.java`
- **修改** `risk-app/src/main/resources/application.yml` & `application-docker.yml`（补充 `features.performance.enabled=true`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/performance/PerformanceModuleConfiguration.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/performance/scale/`（`ScaleConfigRepository.java`、`ScaleConfigService.java`、`ScaleConfigController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/performance/group/`（`CompetitionGroupRepository.java`、`CompetitionGroupService.java`、`CompetitionGroupController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/performance/guard/PerformanceDeleteGuard.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/performance/PerformanceScaleAndGroupTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/performance/...`）
- 规模分档：`GET /scale-configs`、`POST /scale-configs`、`PUT /scale-configs/{id}`、`DELETE /scale-configs/{id}`（权限码 `performance:scale:view` / `performance:scale:write`）
- 同业竞争组：`GET /competition-groups`（分页查 `tag_ptl_group`）、`GET /competition-groups/{groupId}/funds`（查 `tag_ptl_group_fund` 成员对比）、`GET /competition-groups/ranks`（查 `tag_ptl_performance_rank`，注意 `START_DATE`/`END_DATE` 为 `DateTime`）

### 3.2 精度与防坑约束
- 所有收益、夏普、卡玛、排名百分比数值统一使用 `BigDecimal`，严禁 `double`/`float`。
- `CompetitionGroupRepository` 显式列投影，严禁 `SELECT *`；严禁对 `tag_ptl_group*` 与 `tag_ptl_performance_rank` 执行写操作。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3C-1-01 | 正常 | 新增/修改/删除 `user_scale_config` 分档 | 正常落库 MySQL，提交后触发 `EVENT_PERFORMANCE_CONFIG_CHANGED` L1 失效 |
| T3C-1-02 | 异常/校验 | 提交区间重叠的规模分档 | 返回错误码 `10001`（参数非法），不落库 |
| T3C-1-03 | 正常/只读 | 查询同业竞争组列表、成员对比与排名 | 显式投影 `SHARP_*`/`SHARPE_MEDIAN_*` 列名正确，结合 `MasterDataReadContract` 补全组合名 |
| T3C-1-04 | 门禁 | 运行 `ArchitectureGatesTest` | 零跨切片违规、零老包引用 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-ext-api,risk-app -Dtest="PerformanceScaleAndGroupTest,ArchitectureGatesTest"
```