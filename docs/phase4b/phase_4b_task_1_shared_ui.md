# Phase 4B — TASK 1：双主题设计系统、`shared-ui` 通用件升级与门户壳层重塑

> **所属阶段**：Phase 4B（设计系统地基与壳层质感升级）
> **前置依赖**：Phase 4A 完成且 `pnpm -r test` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **精修 `packages/shared-ui/src/theme/`（`light` / `dark` 双主题）**：
   - `tokens.css`：在现有 `--fin-*` 与 `--el-*` 桥接基础上，补齐 Element Plus 表格、抽屉、弹窗、标签页、表单控件在紧凑金融密度（`34px` 行高、`6px/4px` 圆角、`13px` 基准字号）下的统一视觉覆盖，消除默认宽松后台感。
   - `useTheme.ts`：保持干净的 `'light' | 'dark'` 双态切换与 `localStorage` 持久化，同步更新 `html.dark` 与 `data-theme`。
2. **升级并新增 `packages/shared-ui/src/components/` 高复用通用件**：
   - 升级 `FinanceTable.vue`：数值列默认启用 `.fin-tabular-nums` 等宽右对齐、表头新增“列显隐与排序”轻量 Popover 按钮（对接 `useTablePreference`）、优化空状态与加载骨架屏。
   - 升级 `FinanceChart.vue`：内置 `light` / `dark` 两套 ECharts 机构金融配色盘与网格/Tooltip 样式，监听主题变化自动平滑重绘；内置空态与加载占位。
   - 升级 `QueryFilterBar.vue`：支持多条件折叠展开与常用快捷日期预设（当日 / 近7日 / 近30日 / 年初至今）。
   - **新增 `KpiMetricStrip.vue`**：顶部横向 KPI 指标摘要带（标题、等宽大号主值、环比/较昨日涨跌箭头与金融语义色、支持点击联动筛选）。
   - **新增 `DetailDrawer.vue`**：统一右侧详情穿透抽屉（头部实体标识、状态徽标、分段信息区、底部操作区）。
3. **重塑门户壳层与登录页**（`apps/risk-portal/src/`）：
   - `LoginPage.vue`：左右分栏现代机构登录页（左侧品牌与平台核心能力概览、右侧清晰卡片式登录表单 + 验证码 + 明暗主题切换）。
   - `PortalLayout.vue`：精致可折叠侧边栏、顶部全局状态条（显示当前平台业务日、`lite`/`full` 规格徽标、明暗主题切换按钮、下载中心入口与用户信息）、多标签页栏质感升级。
   - `DownloadCenterDrawer.vue`：优化导出任务进度条、状态标签与一键下载视觉层级。

### Out-of-Scope（本 Task 严禁触碰）
- 不新增第三套主题，不使用 `backdrop-filter` 毛玻璃效果。
- 不修改 `HomePage.vue` 及 17 个业务页面内容（留给 TASK 2、TASK 3）。
- 不修改 `packages/datamid-admin` 页面源码（3B）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-ui/`：
- **修改** `packages/shared-ui/src/theme/tokens.css` & `useTheme.ts`
- **修改** `packages/shared-ui/src/components/FinanceTable.vue`、`FinanceChart.vue`、`QueryFilterBar.vue`
- **新增** `packages/shared-ui/src/components/KpiMetricStrip.vue`、`DetailDrawer.vue`
- **修改** `packages/shared-ui/src/index.ts`（导出新增通用件）
- **修改** `apps/risk-portal/src/pages/LoginPage.vue`、`layouts/PortalLayout.vue`、`components/DownloadCenterDrawer.vue`
- **新增/更新** `packages/shared-ui/tests/themeAndComponents.test.ts`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4B-1-01 | 正常/主题 | 切换 `light` ↔ `dark` 并刷新页面 | `data-theme` 与 `html.dark` 准确同步，`FinanceChart` 自动重绘无报错 |
| T4B-1-02 | 正常/通用件 | 渲染 `KpiMetricStrip` 与 `DetailDrawer` 并验证数值列 `.fin-tabular-nums` | 等宽右对齐生效，抽屉打开/关闭与插槽渲染正常 |
| T4B-1-03 | 正常/壳层 | 渲染 `LoginPage` 与 `PortalLayout`（含业务日、`lite`/`full` 徽标与下载中心） | 零控制台报错，权限菜单与下载中心抽屉交互正常 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
```