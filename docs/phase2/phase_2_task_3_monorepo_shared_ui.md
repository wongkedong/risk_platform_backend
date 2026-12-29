# Phase 2 — TASK 3：`risk-platform-ui` Monorepo 与 `packages/shared-ui` 金融级组件基座

> **所属阶段**：Phase 2（前端工程底座）
> **前置依赖**：无（可与 TASK 1/2 并行启动）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `F:\company\risk-platform-ui\` 初始化独立 Git 仓库与 **pnpm Monorepo**（`pnpm-workspace.yaml`、`tsconfig.base.json`、ESLint + Prettier + Stylelint）。
2. 建立 3 个 Workspace 包：`packages/shared-ui`（`@risk-platform/shared-ui`）、`packages/datamid-admin`（空壳占位）、`apps/risk-portal`（空壳占位）。
3. 完整建设 `packages/shared-ui`：
   - **视觉与主题**：Element Plus + Tailwind CSS 金融工作台令牌（支持明暗模式切换、紧凑高密度排版 `size="small"`、等宽数字 `tabular-nums`）。
   - **高性能虚拟表格 `<FinanceTable>`**：基于 `@tanstack/vue-table` + `@tanstack/vue-virtual` 实现，支持万级行流畅滚动、左右固定列、列显隐与排序持久化钩子、表尾汇总行。
   - **图表封装 `<FinanceChart>`**：ECharts 5 按需注册（严禁全量引入），内置 ResizeObserver 自适应、明暗主题同步与卸载自动 `dispose`。
   - **网络与实时通道**：统一 `httpClient`（自动注入 Bearer Token、Token 过期无感刷新、统一 `ApiResponse` 解包、`ErrorCode` 友好提示与 `traceId` 展示）、`useTaskProgress`（SSE `EventSource` 订阅 + 断线指数退避重连 `2s→5s→10s→30s`）。
   - **金融工具与权限**：`formatAmount` / `formatPercent` / `formatNav`（千分位、单位换算、防浮点显示异常）、`v-permission` 按钮权限指令与 `usePermission`。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写具体中台管理业务页（留给 TASK 4）。
- 不编写登录页、工作台主框架与 Nginx 配置（留给 TASK 5）。
- 不引入 Vue 2 老代码或任何付费表格库。

---

## 2. 涉及文件清单

所有路径相对于新前端仓库 `risk-platform-ui/`：
- **新增** `package.json`、`pnpm-workspace.yaml`、`tsconfig.base.json`、`eslint.config.js`、`.prettierrc`
- **新增** `packages/shared-ui/package.json`、`packages/shared-ui/src/index.ts`
- **新增** `packages/shared-ui/src/theme/`（`tokens.css`、`useTheme.ts`）
- **新增** `packages/shared-ui/src/api/`（`httpClient.ts`、`types.ts`、`errorMap.ts`）
- **新增** `packages/shared-ui/src/composables/`（`useTaskProgress.ts`、`usePermission.ts`、`useDict.ts`）
- **新增** `packages/shared-ui/src/components/`（`FinanceTable.vue`、`FinanceChart.vue`、`StatusTag.vue`、`DictSelect.vue`）
- **新增** `packages/shared-ui/src/utils/finance.ts`（金额/净值/百分比/日期格式化）
- **新增** `packages/shared-ui/src/directives/permission.ts`
- **新增** `packages/shared-ui/tests/`（`finance.test.ts`、`httpClient.test.ts`、`FinanceTable.test.ts`）
- **新增** `packages/datamid-admin/package.json`、`apps/risk-portal/package.json`（最小占位）

---

## 3. 详细技术规格

### 3.1 `httpClient` 与统一契约
- 严格对齐后端 `ApiResponse<T>`：`code === "0"` 直接返回 `data`；`70001`/`70002` 触发刷新 Token 或跳转登录；`70003` 提示无权限；其余 5 位错误码经 `errorMap.ts` 展示友好文案并附带 `traceId` 复制按钮。
- 禁止任何业务包直接 `import axios`，ESLint 规则 `no-restricted-imports` 强制拦截 `axios` 与全量 `echarts`。

### 3.2 `<FinanceTable>` 虚拟滚动硬指标
- 行数 `> 200` 自动启用虚拟化，固定行高（默认 `36px`），DOM 中渲染的行节点数恒定 `<= 可视区行数 + 20`。
- 对外暴露 `tableId` 属性，支持传入列排序/显隐读写回调（对接 TASK 2 的 `sys_table_sort` 接口）。

### 3.3 `useTaskProgress`（SSE 实时订阅）
- 订阅 `GET /api/v1/acl/tasks/{taskId}/events/stream`，监听 `snapshot`、`progress`、`heartbeat`、`terminal` 四类事件，按 `seq` 去重。
- 收到 `terminal` 事件自动关闭连接；网络断开时记录 `Last-Event-ID` 按 `2s → 5s → 10s → 30s` 退避重连，组件卸载时自动清理连接。

---

## 4. 依赖与防回归约束

- `packages/shared-ui` 严禁依赖 `packages/datamid-admin` 或 `apps/risk-portal`。
- Node 版本锁定 `>= 20`，pnpm `>= 9`，`pnpm typecheck` 与 `pnpm lint` 必须零报错。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-3-01 | 正常 | 运行 `pnpm install && pnpm typecheck && pnpm lint` | 依赖安装、TS 类型检查与 ESLint（含禁止裸引 axios/全量 echarts 规则）全部通过 |
| T2-3-02 | 性能/边界 | `<FinanceTable>` 渲染 10,000 行 × 20 列模拟持仓数据 | 实际挂载 DOM 行节点数 `<= 60`，首屏渲染耗时 `< 800ms` |
| T2-3-03 | 正常/精度 | `finance.ts` 格式化大额金额、净值（4 位）、百分比（小数转 %）及 `null`/`undefined` | 无科学计数法、无浮点尾数异常，空值统一展示 `"-"` |
| T2-3-04 | 异常 | 模拟接口返回 `code="70001"`、`code="40004"` 及 SSE 断线重连 | 正确触发登出/错误提示，SSE 按退避策略重连并在 `terminal` 后关闭 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- `risk-platform-ui` Monorepo 骨架与 `shared-ui` 全部组件/工具单测通过，lint 与 typecheck 全绿。

### 可执行验收命令
```bash
# 在 risk-platform-ui 目录下执行
pnpm install --frozen-lockfile || pnpm install
pnpm -r typecheck
pnpm -r lint
pnpm --filter @risk-platform/shared-ui test
```