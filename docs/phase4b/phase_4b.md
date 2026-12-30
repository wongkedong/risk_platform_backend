# Phase 4B 全局规格总纲（全站金融风 UI 精修、双主题体系与交付收官）

> **阶段定位**：Spec-Driven Development — Phase 4B（整套新风险绩效平台重构的最终收官阶段：视觉质感跃升、交互下钻升级与饱满演示数据）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1～4A 全部完成：7 个垂直切片、CK 主题窄表/物化视图、舱壁隔离、声明式语义引擎、低实施成本三件套、`lite`/`full` Docker 生产化编排与压测基线）
> - 前端仓库 `risk-platform-ui/`（Phase 2～4A 完成：`packages/shared-ui` 含现有 `tokens.css` 与 `useTheme.ts`、`packages/datamid-admin`、`apps/risk-portal` 含 17 个业务页 + `LoginPage`/`HomePage`/`ForbiddenPage`/`PortalLayout`/`DownloadCenterDrawer`）

---

## 1. 背景与目标

Phase 4A 已完成后端性能质变与低成本交付底座建设。Phase 4B 聚焦**不改动后端业务契约**的前提下，以轻量、零包袱的方式一次性完成全站前端视觉与交互升级：

1. **双主题金融 Design System（纯 CSS Token 驱动，零重复模板）**：
   - **`light`（机构投研终端 · 浅）**：高信息密度、清爽浅灰底 `#f3f5f9`、纯白卡片 + 1px 清晰边框 `#dfe4ec`、深海蓝主色 `#1f5eff`，适合日常 Windows 办公屏长时间风控/绩效分析。
   - **`dark`（机构投研终端 · 深）**：深靛炭黑底 `#0f141d`、高对比柔光语义色，适合弱光环境与长时间盯盘。
   - **金融专业性底线**：两套主题下所有金额、收益率、权重、回撤数值**一律强制 `tabular-nums` 等宽右对齐**，遵循国内金融语义（涨/超限红、跌/安全绿）。
2. **通用件与门户壳层升级**：升级 `FinanceTable`、`FinanceChart`（双主题动态重绘）、`QueryFilterBar`，新增 `KpiMetricStrip.vue` 与 `DetailDrawer.vue`；重塑 `LoginPage.vue`、`PortalLayout.vue`（顶部明暗双态切换器、全局业务日与 `lite`/`full` 徽标）与 `DownloadCenterDrawer.vue`。
3. **机构级驾驶舱与饱满沙箱数据（2A）**：将 `HomePage.vue` 升级为高管风控绩效总览驾驶舱；在后端 `deploy/docker/initdb/` 新增 `07_phase4b_rich_demo_seed`（45 个交易日连续曲线/净值、20+ 组合/资产与多级预警样本），让图表与虚拟滚动大表呈现真实生产观感。
4. **核心业务前台交互精修（3B）**：精修 `apps/risk-portal/src/pages/` 下 4 大业务域的 KPI 摘要条、右侧详情抽屉、宽表列分组冻结与 **`CALC_PROC` 公式可解释性步骤抽屉**。

---

## 2. 非目标（Out-of-Scope，严防越界）

- **不引入第三套皮肤或毛玻璃材质**：仅维护 `light` / `dark` 双主题，严禁使用大面积 `backdrop-filter` 模糊层导致 166 列宽表虚拟滚动掉帧或弹窗层级错位。
- **不修改 `packages/datamid-admin` 页面源码（3B）**：中台运维页通过共享 `tokens.css` 与 `shared-ui` 通用件被动受益，本期不单独改写其页面模板。
- **不修改后端 REST API 契约与 `phase3-suite` 对账基准**：新增 `07_phase4b_rich_demo_seed` 严禁破坏 Phase 1～4A 既有种子主键与对账结果。
- **不引入重型新 UI 框架**：严禁替换 Element Plus 或引入第三方全量图标/图表库，保持构建产物体积轻量可控。

---

## 3. 双主题核心 Design Token 基准（挂载于 `packages/shared-ui/src/theme/tokens.css`）

| Token | `light`（终端浅） | `dark`（终端深） | 说明 |
| :--- | :--- | :--- | :--- |
| `--fin-bg` | `#f3f5f9` | `#0f141d` | 页面画布底色 |
| `--fin-surface` | `#ffffff` | `#161c28` | 卡片/表格/抽屉主表面 |
| `--fin-surface-muted` | `#f8fafc` | `#1c2433` | 次级表面与表头底色 |
| `--fin-border` | `#dfe4ec` | `#2a3445` | 1px 清晰结构边框 |
| `--fin-primary` | `#1f5eff` | `#5b8dff` | 深海金融蓝主色 |
| `--fin-up` / `--fin-danger` | `#d93025` | `#ff6b5e` | 涨 / 违规 / 超限红 |
| `--fin-down` / `--fin-success` | `#12805c` | `#35c79a` | 跌 / 正常 / 通过绿 |
| `--fin-warning` | `#d97706` | `#f5a524` | 预警 / 关注琥珀橙 |
| `--fin-radius` / `--fin-radius-sm` | `6px` / `4px` | `6px` / `4px` | 利落紧凑圆角 |
| `--fin-cell-height` | `34px` | `34px` | 高密度表格行高 |

---

## 4. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_4b_01_TASK1_DESIGN_SYSTEM_AND_SHELL.md` | 双主题 `tokens.css`/`useTheme.ts` 精修、`shared-ui` 通用件升级与新增、壳层与登录页重塑 | Phase 4A 完成 |
| **TASK 2** | `phase_4b_02_TASK2_EXECUTIVE_DASHBOARD_AND_RICH_SEED.md` | `HomePage.vue` 机构级驾驶舱重塑 + 后端 `07_phase4b_rich_demo_seed` 饱满时序数据 | 依赖 TASK 1 |
| **TASK 3** | `phase_4b_03_TASK3_BUSINESS_WORKBENCH_POLISH.md` | 4 大业务域 17 个核心页面信息密度、详情抽屉、宽表分组与 `CALC_PROC` 交互精修 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_4b_04_TASK4_VISUAL_QA_AND_DELIVERY_CLOSEOUT.md` | 双主题全页对比度与分辨率巡检、双规格视觉验收与双仓库 `README.md` 最终收官 | 依赖 TASK 1 ~ 3 |