# Phase 2 — TASK 4：`packages/datamid-admin` 中台配置管理端核心页面

> **所属阶段**：Phase 2（中台运维前端闭环，紧扣 Phase 1 真实接口）
> **前置依赖**：TASK 2（后端管理端接口）、TASK 3（`shared-ui` 基座）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `packages/datamid-admin` 中实现 **5 个紧扣 Phase 1/2 真实接口的中台管理页**：
   - **数据源管理页（`DatasourceListPage.vue`）**：列表展示 `jxd_datamodel_datasource`（脱敏）、一键连通性探测（调用 `POST /api/v1/admin/datasources/{id}/test` 展示延迟与状态）。
   - **模型调试与试跑页（`ModelPlaygroundPage.vue`）**：左侧模型列表（单模型/复合模型），右侧查看 SQL 模板与参数定义、动态填写参数、调用 `POST /api/v1/platform/models/{modelCode}/query` 在线试跑，使用 `<FinanceTable>` 展示 `TabularResult` 与耗时/缓存命中指标。
   - **ETL 插件与跑批页（`EtlPluginPage.vue`）**：展示已加载内置与 `./plugins/` 外部插件元信息（含冲突诊断警告）、支持手工触发样本 A（`DWD_AST_INFO`）任务并分页查看执行日志。
   - **ACL 异步任务监控页（`AclTaskMonitorPage.vue`）**：实时展示 `jx_acl_task` 8 态任务列表，点击任务展开详情抽屉，通过 `useTaskProgress`（SSE）实时刷新进度条与阶段日志，支持一键中止（`POST /api/v1/acl/tasks/{taskId}/cancel`）。
   - **缓存治理与失效审计页（`CacheAuditPage.vue`）**：分页展示 `jx_acl_cache_invalidation_log`（L1/L2/L3 级别与事件 ID），支持管理员受控按命名空间手动清理缓存。
2. 导出标准化路由注册入口 `createDatamidAdminRoutes()`，使 `datamid-admin` 既可直接内嵌到 `apps/risk-portal`，又保持零业务域耦合。

### Out-of-Scope（本 Task 严禁触碰）
- 不开发老 `dataportal` 的自助取数拖拽器、血缘图谱、指标树编辑器等无后端接口的页面。
- 不依赖 `apps/risk-portal` 的任何状态或布局组件。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-ui/`：
- **修改** `packages/datamid-admin/package.json`（仅依赖 `@risk-platform/shared-ui`、`element-plus`、`vue`、`vue-router`）
- **新增** `packages/datamid-admin/src/index.ts`（导出 `createDatamidAdminRoutes` 与模块元信息）
- **新增** `packages/datamid-admin/src/api/datamidApi.ts`（封装 `/api/v1/admin/**`、`/api/v1/platform/models/**`、`/api/v1/acl/tasks/**`）
- **新增** `packages/datamid-admin/src/pages/DatasourceListPage.vue`
- **新增** `packages/datamid-admin/src/pages/ModelPlaygroundPage.vue`
- **新增** `packages/datamid-admin/src/pages/EtlPluginPage.vue`
- **新增** `packages/datamid-admin/src/pages/AclTaskMonitorPage.vue`
- **新增** `packages/datamid-admin/src/pages/CacheAuditPage.vue`
- **新增** `packages/datamid-admin/tests/datamidAdmin.test.ts`（路由导出与核心页面组件渲染单测）

---

## 3. 详细技术规格

### 3.1 路由与权限码约定
`createDatamidAdminRoutes()` 返回标准 `RouteRecordRaw[]`，每条路由必须声明 `meta: { title, domain: 'datamid', permission }`：
- `/datamid/datasources` → `datamid:datasource:view`
- `/datamid/models` → `datamid:model:view`
- `/datamid/etl` → `datamid:etl:view`
- `/datamid/tasks` → `datamid:task:view`
- `/datamid/cache` → `datamid:cache:view`

### 3.2 交互与边界规则
- 所有表格必须使用 `@risk-platform/shared-ui` 的 `<FinanceTable>`，严禁在页面手写原生大表渲染。
- 模型试跑页需展示 `truncated` 截断提示（当返回行数触及 `maxRows` 上限时）及 `metrics.cacheHit` 标签。
- ACL 任务监控页中，仅对 `QUEUED`/`RUNNING` 态任务激活“中止”按钮，点击需二次确认，防止误操作；收到 SSE `terminal` 事件自动刷新列表状态。

---

## 4. 依赖与防回归约束

- `packages/datamid-admin` 严禁 import `apps/risk-portal` 或任何金融业务域概念代码。
- 严禁在组件内直接调用 `axios` 或硬编码后端主机/端口（所有请求走相对路径 `/api/v1/...`）。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-4-01 | 正常 | 渲染 5 个核心管理页并调用 Mock API | 全部页面正常加载、无控制台报错，表格与状态标签正确渲染 |
| T2-4-02 | 正常 | 模型试跑页传入参数执行查询，模拟返回 `TabularResult(truncated=true)` | `<FinanceTable>` 正确渲染动态列头与数据，并展示截断与耗时提示 |
| T2-4-03 | 正常/SSE | 任务监控页打开运行中任务抽屉，模拟 SSE 推送 `progress` → `terminal` | 进度条实时更新至终态，中止按钮自动置灰禁用 |
| T2-4-04 | 边界/解耦 | 执行 `pnpm --filter @risk-platform/datamid-admin typecheck && lint` | 零类型错误、零跨应用反向依赖 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 5 个中台核心管理页全部完成，路由导出干净解耦，类型检查、lint 与单测全绿。

### 可执行验收命令
```bash
pnpm --filter @risk-platform/datamid-admin typecheck
pnpm --filter @risk-platform/datamid-admin lint
pnpm --filter @risk-platform/datamid-admin test
```