# Phase 3D — TASK 1：新标准 MySQL 压测表（Flyway）、CK 增量 DDL 与配置核心

> **所属阶段**：Phase 3D（立新底座：干净的新标准压测 Schema 与配置 CRUD）
> **前置依赖**：Phase 3C 完成且 `mvn clean verify` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **新增 Flyway 迁移脚本 `V3_4_0__init_stresstest_tables.sql`**（干净的新标准 MySQL 表，全部 `utf8mb4_0900_ai_ci`、无历史拼写错误、含标准审计列 `created_by/created_at/updated_by/updated_at` 与逻辑删除 `deleted`）：
   - `st_scenario`（压测情景主表：情景编码、名称、类型【利率/信用利差/权益/流动性/综合】、冲击参数 `shock_params_json` JSON、状态）
   - `st_template`（压测模板表：模板编码、名称、绑定情景 ID 列表、输出指标配置 `output_indicators_json`、是否默认）
   - `st_liquidity_coeff`（流动性折算与赎回率系数表：资产大类/期限档位、折算系数 `BigDecimal(18,6)`、赎回冲击率 `BigDecimal(18,6)`、生效日）
   - `st_task_run`（压测任务实例表：`task_id`、模板/情景快照 JSON、业务日 `biz_date`、组合范围 `port_ids_json`、执行引擎 `engine_type`【`local-deterministic` / `fin-remote`】、状态、进度 0~100、错误信息、耗时）
   - `st_factor_calc_preset`（风险因子敏感度试算预设表：`riskfactorcalc` 参数模板）
2. **补齐 Docker 沙箱 CK 增量 DDL**：新增 `deploy/docker/initdb/clickhouse/05_phase3d_clickhouse_delta.sql`，仅包含 6 张压测结果与流动性宽表（`tag_st_port_ind_value`、`tag_st_asset_ind_value`、`tag_st_port_ind_value_exp`、`tag_st_tag_daily_result`、`tag_st_tag_static_result`、`tag_ptl_liquidity_risk`）。
3. **初始化 `features/stresstest` 切片**：
   - 在 `DomainEvent` 增补 `EVENT_STRESSTEST_CONFIG_CHANGED`、`EVENT_STRESSTEST_COMPLETED`。
   - 注册 `FeatureModuleDescriptor("stresstest", "压力测试域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.stresstest.enabled` 控制。
4. **实现配置 CRUD**：情景、模板、流动性系数、试算预设的增删改查，事务提交后发布 `EVENT_STRESSTEST_CONFIG_CHANGED` 触发 L1 缓存失效。
5. **注册 `EntityDeleteGuardExt`**：当组合被未归档的压测模板/任务引用时拦截主数据删除并返回 `GuardDecision.deny(...)`。

### Out-of-Scope（本 Task 严禁触碰）
- 不建任何旧版 `stt_*`、`tag_zjx*`、`st_ind_sub`、`scene_template*`、`scene_redeem_rate` 表。
- 不实现压测执行引擎与结果查询（留给 TASK 2、TASK 3）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `risk-app/src/main/resources/db/migration/V3_4_0__init_stresstest_tables.sql`
- **新增** `deploy/docker/initdb/clickhouse/05_phase3d_clickhouse_delta.sql`
- **修改** `risk-ext-api/src/main/java/com/jxrisk/ext/api/DomainEvent.java`
- **修改** `risk-app/src/main/resources/application.yml` & `application-docker.yml`（补充 `features.stresstest.enabled=true` 与 `features.stresstest.default-engine=local-deterministic`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/stresstest/StressTestModuleConfiguration.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/stresstest/config/`（`ScenarioRepository.java`、`TemplateRepository.java`、`LiquidityCoeffRepository.java`、`StressConfigService.java`、`StressConfigController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/stresstest/guard/StressTestDeleteGuard.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/stresstest/StressConfigSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/stresstest/config/...`）
- 情景：`GET/POST /scenarios`、`PUT/DELETE /scenarios/{scenarioId}`
- 模板：`GET/POST /templates`、`PUT/DELETE /templates/{templateId}`
- 流动性系数：`GET/POST /liquidity-coeffs`、`PUT/DELETE /liquidity-coeffs/{id}`
- 试算预设：`GET/POST /factor-presets`、`DELETE /factor-presets/{id}`
- 权限码：`stresstest:config:view`、`stresstest:config:write`；所有操作人取自 `CurrentUserContext`。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3D-1-01 | 正常 | Flyway 执行 `V3_4_0__init_stresstest_tables.sql` 并完成情景/模板/流动性系数 CRUD | 建表无报错，读写正常，提交后触发 `EVENT_STRESSTEST_CONFIG_CHANGED` |
| T3D-1-02 | 异常/守卫 | 删除被压测模板引用的组合 | `StressTestDeleteGuard` 拦截并返回 HTTP 409 + `61001` |
| T3D-1-03 | 门禁 | 运行 `ArchitectureGatesTest` | 零跨切片违规、零老包引用 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-ext-api,risk-app -Dtest="StressConfigSliceTest,ArchitectureGatesTest"
```