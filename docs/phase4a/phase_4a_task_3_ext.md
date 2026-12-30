# Phase 4A — TASK 3：低实施成本三件套（数据质量探针 + 标品配置包 + 生产级 `./ext` 脚手架）

> **所属阶段**：Phase 4A（“实施成本骤降”核心交付套件）
> **前置依赖**：TASK 1、TASK 2 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **新增 Flyway 迁移脚本 `V4_1_0__init_dq_and_config_pack.sql`**：
   - `sys_dq_rule` & `sys_dq_run_log`（入湖数据质量探针规则与巡检结果表）
   - `sys_config_pack_history`（标品配置包导入导出历史与回滚快照表）
2. **套件 1：标准入湖数据质量探针**（`platform/dq/`）：
   - 内置 4 类开箱即用的标准金融入湖自检规则：**缺估值检测**（活跃组合在当前平台日无 `dwd_val_detail`）、**主键重复检测**、**关键列空值率突增检测**、**双平台日一致性检测**（`sys_date` vs `jxu_sys_date`）；
   - 支持手动触发或按日巡检，结果落库 `sys_dq_run_log` 并注册 `DashboardWidgetExt`（`widgetId="dq-health"`，`order=5`）在首页标红预警。
3. **套件 2：标品配置包版本化导入导出**（`platform/configpack/`）：
   - 支持将 **统一字典、监控指标规则、报告模板、声明式语义视图** 打包导出为带 `schemaVersion`、`checksum`（SHA-256）的标准 JSON 配置包；
   - 导入支持 **Dry-Run 差分预览**（返回 `ADDED` / `MODIFIED` / `UNCHANGED` 清单），正式导入在事务内执行并自动留存前序快照，支持按 `packHistoryId` 一键回滚。
4. **套件 3：生产级 `./ext` 客户外挂脚手架**（`tools/ext-customer-template/`）：
   - 基于 `risk-ext-api` 编写独立可编译的 Maven 外挂工程，包含两个真实交付样板：
     - `CustomerZgriskPushListener`（实现 `ExternalRiskPushExt`，演示五级分类变更后按配置 Webhook 推送）；
     - `CustomerSsoAuthProvider`（实现 `AuthProviderExt`，演示行内 SSO Header/Token 验签登录）；
   - 打包产物放入 `ext/` 后，验证 `risk-app` 通过 `PropertiesLauncher`（`-Dloader.path=/app/ext`）热插拔加载，主干代码零侵入。

### Out-of-Scope（本 Task 严禁触碰）
- 不将任何客户专属逻辑写进 `risk-app` 主干。
- 不为数据质量或配置包编写复杂前端大屏（仅在 `datamid-admin` 挂最简触发/导入导出入口，视觉留 4B）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `risk-app/src/main/resources/db/migration/V4_1_0__init_dq_and_config_pack.sql`
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/dq/`（`DataQualityRuleRepository.java`、`DataQualityProbeService.java`、`DataQualityController.java`、`DataQualityDashboardWidget.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/configpack/`（`ConfigPackSnapshotRepository.java`、`ConfigPackService.java`、`ConfigPackController.java`）
- **新增** `tools/ext-customer-template/`（`pom.xml`、`CustomerZgriskPushListener.java`、`CustomerSsoAuthProvider.java`、`CustomerExtAutoConfiguration.java`、`AutoConfiguration.imports`、`README.md`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/DeliveryKitSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约
- 数据质量探针（`/api/v1/platform/dq/...`）：`GET /rules`、`POST /run`（触发巡检）、`GET /runs/latest`
- 标品配置包（`/api/v1/platform/config-packs/...`）：`POST /export`（导出 JSON 包）、`POST /import/dry-run`（差分预览）、`POST /import/apply`（事务导入）、`POST /{historyId}/rollback`（一键回滚）

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4A-3-01 | 正常/DQ | 模拟某组合缺当日估值后执行 `POST /api/v1/platform/dq/run` | 探针精准检出并记录 `FAILED` 状态与明细，`dq-health` 首页卡片标红 |
| T4A-3-02 | 正常/配置包 | 导出配置包 → 修改规则 → `dry-run` → `apply` → `rollback` | `dry-run` 准确列出差异；`rollback` 后数据库恢复至导入前状态 |
| T4A-3-03 | 正常/外挂 | 编译 `tools/ext-customer-template` 为 JAR 并验证自动装配 | 零报错编译，仅依赖 `risk-ext-api`，不依赖 `risk-app` |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="DeliveryKitSliceTest,ArchitectureGatesTest"
mvn -f tools/ext-customer-template/pom.xml clean package
```