# Phase 3A — TASK 5：前端核心主数据页、`shared-ui` 通用件、端到端验收与双仓库 README 维护

> **所属阶段**：Phase 3A 收口验收（前端核心链路 + 全量验证 + 文档同步）
> **前置依赖**：TASK 1 \~ TASK 4 全部完成

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）

1. 在 **`packages/shared-ui`** 补齐 2 个跨业务域高复用通用件：

   * `useTablePreference(tableId)`：对接 Phase 2 `/api/v1/platform/preferences/table-sort/{tableId}`（`sys_table_sort`），为 `<FinanceTable>` 自动持久化列排序与显隐。

   * `<QueryFilterBar>` 与 `<ImportExportBar>`：统一的折叠筛选条 + 模板下载 / Excel 上传弹窗 / 异步导出按钮（触发后提示右上角下载中心）。

2. 在 **`apps/risk-portal/src/pages/masterdata/`** 落地 **5 个核心主数据页**（严格对齐 TASK 2/3/4 真实 `/api/v1/md/**` 与 `/api/v1/integration/**` 接口）：

   * `PortfolioListPage.vue`（组合主数据：筛选、`<FinanceTable>` 虚拟表格、新增/编辑抽屉、导入导出弹窗）

   * `AssetListPage.vue`（标的信息与赎回计划子抽屉）

   * `ClassRulePage.vue`（左侧分类树 + 右侧维度规则/逻辑编辑）

   * `LabelSystemPage.vue`（标签列表、新增/编辑、批量加标弹窗）

   * `BenchmarkCurvePage.vue`（基准方案配置 + 收益率曲线查询与 `<FinanceChart>` 折线预览）

3. 在 `apps/risk-portal/src/router/` 按权限码（`md:*:view`）与 `capabilities` 动态挂载上述 5 条路由（仅当 `masterdata` 模块启用时显示菜单）。

4. **维护双仓库 `README.md`**：

   * 更新 `risk-platform-backend/README.md`：记录 `features/masterdata` 与 `features/integration` 切片开关、`ClickHouseDataSource` 双库配置项、`platform/export/` 与 `DomainEventPublisher` 用法、已知跳过表清单（3 张）。

   * 更新 `risk-platform-ui/README.md`：记录 `shared-ui` 新增的 `useTablePreference` / `<QueryFilterBar>` / `<ImportExportBar>` 及 5 个核心主数据页路由清单。

### Out-of-Scope（本 Task 严禁触碰）

* 不开发 `foreignderivative`、`leadperson`、`orgGroup`/`cardManage` 独立前端 CRUD 页（留待后续小迭代）。

* 不开发 Phase 3B/3C/3D 业务页面。

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`

* **新增** `packages/shared-ui/src/composables/useTablePreference.ts`

* **新增** `packages/shared-ui/src/components/QueryFilterBar.vue` & `ImportExportBar.vue`

* **修改** `packages/shared-ui/src/index.ts`（导出上述新增通用件）

* **新增** `apps/risk-portal/src/api/masterdataApi.ts`

* **新增** `apps/risk-portal/src/pages/masterdata/`（`PortfolioListPage.vue`、`AssetListPage.vue`、`ClassRulePage.vue`、`LabelSystemPage.vue`、`BenchmarkCurvePage.vue`）

* **修改** `apps/risk-portal/src/router/index.ts` & `guards.ts`（挂载 5 条主数据路由与权限校验）

* **新增** `apps/risk-portal/tests/masterdataPages.test.ts`

* **修改** `README.md`

### 后端仓库 `risk-platform-backend/`

* **修改** `README.md`

## 3. 详细技术规格

### 3.1 路由与权限码约定

* `/masterdata/portfolios` → `md:portfolio:view`

* `/masterdata/assets` → `md:asset:view`

* `/masterdata/classes` → `md:class:view`

* `/masterdata/labels` → `md:label:view`

* `/masterdata/benchmarks` → `md:benchmark:view`

### 3.2 性能与规范约束

* 所有大表统一使用 `<FinanceTable>` 并绑定 `useTablePreference`（行数 >200 自动虚拟滚动）。

* 收益率曲线图使用 `<FinanceChart>` 按需引入 ECharts 折线图，禁止全量 `import * as echarts`。

* 所有请求经 `@risk-platform/shared-ui` 的 `httpClient`，严禁直接 `import axios`。

## 4. 依赖与防回归约束

* 前端 `pnpm -r typecheck && pnpm -r lint && pnpm -r test` 必须零报错，Phase 2 既有登录、下载中心、`datamid-admin` 功能零回归。

* 后端 `mvn clean verify` 必须保持 100% 通过。

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 | 
| :--- | :--- | :--- | :--- | 
| T3A-5-01 | 正常 | 渲染 5 个核心主数据页并验证 Mock API 交互（筛选、分页、编辑抽屉、删除 `61001` 提示） | 无控制台报错，删除被守卫拦截时正确展示错误文案与 `traceId` | 
| T3A-5-02 | 正常/偏好 | 调整组合表列顺序/显隐并刷新页面 | `useTablePreference` 自动持久化并恢复列配置 | 
| T3A-5-03 | 正常/导入导出 | 在组合页点击上传导入 Excel（含校验错误明细）及点击异步导出 | 错误行明细弹窗清晰展示；异步导出提示前往下载中心 | 
| T3A-5-04 | 边界/开关 | 模拟 `capabilities` 不含 `integration` 时访问组合页 | `<ImportExportBar>` 自动隐藏导出按钮，主数据查询与编辑正常 | 
| T3A-5-05 | 文档 | 复核双仓库 `README.md` | 与 Phase 3A 实际新增包名、开关、路由、跳过表清单完全一致 | 

## 6. 完成定义（DoD）与可执行验收命令

### DoD

* 5 个核心主数据页、`shared-ui` 通用件、构建验证与双仓库 `README.md` 全部完成，Phase 3A 正式收口。

### 可执行验收命令

```
# 1. 前端全量校验与生产构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build

# 2. 后端全量回归与架构门禁
cd F:\company\risk-platform-backend
mvn clean verify


```