# Phase 4A — TASK 2：`datamid` 声明式语义视图与指标配置引擎

> **所属阶段**：Phase 4A（“开发变简单”核心：70% 常规查询与报表从写 CRUD 转向配语义）
> **前置依赖**：TASK 1（资源舱壁隔离 `query-fast` 与窄表体系就绪）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **新增 Flyway 迁移脚本 `V4_0_0__init_semantic_engine.sql`**（干净的标准 MySQL 表）：
   - `dm_semantic_view`（语义视图主表：`view_code`、名称、目标数据源 `mysql|clickhouse`、主表/窄表名、默认排序、权限码 `required_permission`、是否支持导出、状态、版本号）
   - `dm_semantic_field`（语义字段与指标口径表：`view_code`、物理列名、展示名、字段类型 `STRING|DECIMAL|DATE|ENUM`、聚合/表达式口径、绑定字典编码 `dict_code`、是否可筛选、小数位、列宽、排序）
2. **实现声明式语义执行引擎**（`datamid/semantic/`）：
   - **安全 SQL 下推编译器**：根据 `dm_semantic_view` + `dm_semantic_field` 元数据与前端传入的动态筛选/分页/排序参数，使用**严格白名单列名校验 + 预编译参数绑定**生成只读 SQL，下推至 ClickHouse 或 MySQL 执行（严禁字符串拼接用户输入，杜绝 SQL 注入）；
   - **自动字典翻译与精度格式化**：查询结果自动调用 `UnifiedDictService` 附加字典中文标签，数值统一按 `BigDecimal` 与配置小数位输出；
   - **权限与舱壁集成**：执行前自动校验 `required_permission`，并受 TASK 1 `query-fast` 舱壁保护；
   - **一键流式导出**：任意已注册的语义视图自动支持 `POST /api/v1/datamid/semantic/views/{viewCode}/export`，直接复用 `platform/export/StreamExportWriter` 与 `export_task` 下载中心。
3. **内置 2 个开箱即用的标准语义视图种子**：在迁移或沙箱种子中预置 `v_portfolio_kpi_overview`（组合绩效窄表视图）与 `v_monitoring_alert_feed`（监控预警明细视图），验证零手写 Controller 即可完成查询与导出。
4. **前端最简入口（不做视觉精修）**：在 `packages/datamid-admin` 新增 1 个极简的 `SemanticViewAdminPage.vue`（列表 + 预览试跑 + 一键导出），供研发与实施人员直接配置和验证语义视图。

### Out-of-Scope（本 Task 严禁触碰）
- 不替换 Phase 3A～3D 已写好的核心业务 Controller（新引擎用于增量报表/查询与后续新需求）。
- 不允许语义视图执行任何 `INSERT`/`UPDATE`/`DELETE`/`DROP` 写操作。

---

## 2. 涉及文件清单

### 后端仓库 `risk-platform-backend/`
- **新增** `risk-app/src/main/resources/db/migration/V4_0_0__init_semantic_engine.sql`
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/semantic/`（`SemanticViewRepository.java`、`SemanticSqlCompiler.java`、`SemanticQueryService.java`、`SemanticViewController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/datamid/semantic/SemanticEngineTest.java`

### 前端仓库 `risk-platform-ui/`
- **新增** `packages/datamid-admin/src/pages/SemanticViewAdminPage.vue`（最简配置与试跑页，挂载至 `datamid-admin` 路由）

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/datamid/semantic/...`）
- 元数据管理：`GET/POST /views`、`PUT/DELETE /views/{viewCode}`（权限码 `datamid:semantic:write`）
- 统一查询：`POST /views/{viewCode}/query`（接收 `{ filters, sorts, pageNo, pageSize }`，返回标准 `PageResult` + 列元信息）
- 统一导出：`POST /views/{viewCode}/export`（返回 `AsyncReceipt`）

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4A-2-01 | 正常 | 通过 API 注册一个新语义视图并调用 `/query` 与 `/export` | 零手写业务代码即可完成分页筛选、字典翻译与异步导出 |
| T4A-2-02 | 安全/注入 | 在 `filters` 或 `sorts` 中传入非法列名 `1=1; DROP TABLE` | `SemanticSqlCompiler` 白名单校验立即拒绝，返回错误码 `10001` |
| T4A-2-03 | 安全/权限 | 无 `required_permission` 的用户查询受保护语义视图 | 返回 HTTP 403 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="SemanticEngineTest,ArchitectureGatesTest"
```