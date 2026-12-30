# Phase 4C — TASK 2：前端双空间（业务工作台 vs `/admin/**` 管理控制台）分离

> **所属阶段**：Phase 4C（前端业管彻底分离）
> **前置依赖**：TASK 1（后端返回 `workspaces` 与按空间分组菜单）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **双路由空间彻底分离**（`apps/risk-portal/src/router/index.ts` & `guards.ts`）：
   - **业务工作台（`/`）**：仅挂载驾驶舱、主数据、风险监控、五级分类、三单、绩效归因、压力测试路由；
   - **管理控制台（`/admin/**`）**：将所有系统管理与 `datamid-admin` 运维页统一迁移至 `/admin/**` 前缀下（`/admin` 默认落入管理概览或数据源管理页）；
   - **路由守卫**：登录后根据 `authStore.workspaces` 自动落入对应空间；纯业务用户直访 `/admin/**` 拦截跳转 `/403`；纯管理员直访业务路由拦截跳转 `/admin`。
2. **双布局与视觉区分**：
   - 新增 `apps/risk-portal/src/layouts/AdminLayout.vue`（或在 `PortalLayout.vue` 中按当前空间彻底拆分菜单源与顶栏状态）：
     - 业务工作台：侧边栏**纯粹只显示业务菜单**，多标签页独立存储（`bizTabs`）；
     - 管理控制台：侧边栏**纯粹只显示管理/中台菜单**，顶栏清晰标注 `管理控制台` 标识，侧边栏采用略深一档的中性色带做一眼区分，多标签页独立存储（`adminTabs`）。
   - **空间切换按钮**：仅当 `authStore.workspaces` 同时包含 `BUSINESS` 和 `ADMIN` 时，在顶栏右侧显示明确的 **`管理控制台` ↔ `业务工作台`** 文字按钮；单空间账号完全隐藏该按钮。

### Out-of-Scope（本 Task 严禁触碰）
- 不改动各业务页内部表单与表格逻辑（视觉去 AI 化与输入框修复统一在 TASK 3 完成）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-ui/`：
- **修改** `apps/risk-portal/src/stores/authStore.ts`（增加 `workspaces`、`activeWorkspace`、`bizTabs`/`adminTabs` 隔离）
- **修改** `apps/risk-portal/src/router/index.ts` & `guards.ts`（分离 `/` 与 `/admin/**` 路由树）
- **修改** `apps/risk-portal/src/layouts/PortalLayout.vue`
- **新增** `apps/risk-portal/src/layouts/AdminLayout.vue`
- **新增** `apps/risk-portal/tests/workspaceSeparation.test.ts`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4C-2-01 | 正常/隔离 | 模拟 `analyst` 登录 | 只渲染业务菜单，无「管理控制台」切换按钮，直访 `/admin/datasources` 跳 `/403` |
| T4C-2-02 | 正常/隔离 | 模拟 `sysadmin` 登录 | 自动进入 `/admin`，只渲染管理/中台菜单，无业务菜单 |
| T4C-2-03 | 正常/切换 | 模拟 `admin` 在业务与管理空间来回切换 | 侧边栏与多标签页严格隔离，不混排 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r test
```