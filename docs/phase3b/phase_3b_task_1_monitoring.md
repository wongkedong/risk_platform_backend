# Phase 3B — TASK 1：`risk-ext-api` 增量契约与 `features/monitoring` 配置核心

> **所属阶段**：Phase 3B（契约增量 + 监控配置侧垂直切片）
> **前置依赖**：Phase 3A 全部完成且 `mvn clean verify` 全绿
> **定点参考老源码（仅只读核对规则）**：
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/superviseindicator/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/rsksupervisionindicatorparam/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/portfolioindicator/`

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **向后兼容补齐 `risk-ext-api` 契约**：
   - 新增 `MasterDataAssetCommand`（供 `fivelevel` 安全回写 `dwd_ast_info` 五级分类属性，并在 `features/masterdata` 实现）。
   - 在 `MasterDataReadContract` 增补默认方法 `findPortfoliosByCriteria(PortfolioQueryCriteria criteria)`（返回 `List<PortfolioSummary>`，供自动关联与概览筛选）。
   - 新增 `ExternalRiskPushExt`（定义 `zgrisk` 等外部风险推送外挂监听点）。
   - 在 `DomainEvent` 补充事件类型常量：`EVENT_MONITORING_RULE_CHANGED`、`EVENT_SPECIFIC_ASSET_CHANGED`、`EVENT_FIVELEVEL_CHANGED`、`EVENT_THREELIST_CHANGED`。
2. **初始化 `features/monitoring` 切片**：注册 `FeatureModuleDescriptor("monitoring", "风险监控域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.monitoring.enabled` 控制。
3. **按 SCC2 DAG 分层实现配置侧 7 个子域**：
   - 指标定义（`li_isup_indicator`）、指标参数（`li_isup_indicator_para`、`li_isup_indicator_para_dtl` **强制锁 MySQL**、`li_isup_fix_recode`）、可视化配置（`visualconfig` 仅调参数命令，禁直写参数 Mapper）、组合监控点与产品包（`li_portfolio_indicator`、`li_portfolio_package`、`li_portfolio_package_dtl`）、自动关联规则（`li_ptl_param_pool_config`、`li_rule_*`）、个性化条件（`li_individ_condition*`、`li_individ_special_stage`、`li_individ_asset_del`、`li_individ_unite`）、特定资产分类（`li_specific_asset_type` **MySQL SSOT + `AFTER_COMMIT` 事件同步 CK**）。
4. **注册 `EntityDeleteGuardExt` 删除守卫**：当组合或标的被 `li_portfolio_indicator` 或 `li_individ_asset_del` 引用时拦截删除并返回 `GuardDecision.deny(...)`。

### Out-of-Scope（本 Task 严禁触碰）
- 不跳过/不编造 `rsk_event_para_rel` 表。
- 不实现监控概览、风险分析、整改、监控日志（留给 TASK 2）。
- 不实现 `fivelevel`、`threelist`（留给 TASK 3、TASK 4）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `risk-ext-api/src/main/java/com/jxrisk/ext/api/masterdata/MasterDataAssetCommand.java`
- **新增** `risk-ext-api/src/main/java/com/jxrisk/ext/api/ExternalRiskPushExt.java`
- **修改** `risk-ext-api/src/main/java/com/jxrisk/ext/api/masterdata/MasterDataReadContract.java`（增加 `default` 方法）
- **修改** `risk-ext-api/src/main/java/com/jxrisk/ext/api/DomainEvent.java`（增加事件常量）
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/masterdata/asset/MasterDataAssetCommandImpl.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/monitoring/MonitoringModuleConfiguration.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/features/monitoring/config/`（`IndicatorController.java`、`IndicatorService.java`、`IndicatorParamService.java`、`PortfolioIndicatorService.java`、`IndividuationService.java`、`SpecificAssetService.java`、`SpecificAssetCkSyncListener.java`、`MonitoringDeleteGuard.java` 及对应 Repository）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/monitoring/MonitoringConfigSliceTest.java`

---

## 3. 详细技术规格

### 3.1 真实 MySQL 约束与双库同步
- `li_isup_indicator_para_dtl` 读写显式绑定 MySQL `PlatformDataSource`（绝不可走 ClickHouse 同名 `TinyLog` 表）。
- `li_isup_fix_recode` 保留历史表名拼写。
- 写 `li_isup_indicator`、`li_individ_condition_line`、`li_individ_special_stage`、`li_individ_condition_custom` 前自动填充创建/更新审计字段与非空必填校验。
- `SpecificAssetCkSyncListener` 监听 `EVENT_SPECIFIC_ASSET_CHANGED`（`AFTER_COMMIT`），调用 `ClickHouseCollapseWriter` 将最新 `li_specific_asset_type` 折叠写入 CK。

### 3.2 REST API 契约（`/api/v1/monitoring/config/...`）
- 指标：`GET/POST /indicators`、`PUT /indicators/{indId}`、`GET/PUT /indicators/params`、`GET /indicators/params/{paraCode}/fix-records`
- 组合监控：`GET/POST /portfolio-indicators`、`GET/POST /packages`、`POST /auto-relate/execute`
- 个性化：`GET/POST /individ/conditions`、`GET/POST /individ/special-stages`、`POST /individ/excluded-assets`
- 特定资产：`GET/POST /specific-assets`、`PUT /specific-assets/{specificId}`

---

## 4. 依赖与防回归约束

- 必须升级/保持 `ArchitectureGatesTest` 校验：`features.monitoring` 严禁直引 `features.masterdata` 内部类或 `features.fivelevel`/`features.threelist`。
- 事务提交后发布 `EVENT_MONITORING_RULE_CHANGED` 触发 L1 缓存失效。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3B-1-01 | 正常 | 创建监控指标、参数（确认走 MySQL）、绑定组合监控点 | 正常落库并触发 `EVENT_MONITORING_RULE_CHANGED` L1 失效 |
| T3B-1-02 | 正常/同步 | 新增/修改 `li_specific_asset_type` | MySQL 事务提交后触发 `SpecificAssetCkSyncListener` 同步至 CK；事务回滚则不同步 |
| T3B-1-03 | 异常/守卫 | 删除已被 `li_portfolio_indicator` 引用的组合 | `MonitoringDeleteGuard` 拦截返回 HTTP 409 + 错误码 `61001` |
| T3B-1-04 | 门禁 | 运行 `ArchitectureGatesTest` | 零跨切片违规、零 SCC2 循环依赖 |

---

## 6. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-ext-api,risk-app -Dtest="MonitoringConfigSliceTest,ArchitectureGatesTest"
```