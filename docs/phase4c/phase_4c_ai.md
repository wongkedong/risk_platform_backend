# Phase 4C 全局规格总纲（业管双空间分离 + 去 AI 化视觉清洗与输入框专项修复）

> **阶段定位**：Spec-Driven Development — Phase 4C（上线验收前关键体验与权限合规修复）
> **前置基线**：Phase 4B 已完成（双仓库结构就绪，Docker 4 容器沙箱可运行）
> **核心问题**：
> 1. 管理员/中台运维页面与普通业务页面混排在同一侧边栏与同一组多标签页中，不符合银行/资管合规与日常使用习惯；
> 2. 前端存在明显的“AI 生成感”：滥用 Emoji 图标、卡片留白与渐变浮夸、视觉层级不克制；
> 3. **几乎所有页面的输入框（`el-input` / `el-select` / `el-date-picker`）存在高度不一、标签换行错位、宽度失衡、暗黑模式边框/文字发灰等问题**。

---

## 1. 目标与改造原则

1. **单点登录、双空间隔离（不拆双前端仓库）**：
   - 保留同一套 Vue 3 SPA 与统一登录页，但通过后端 `PERMITFLAG`（`A` 管理 / `B` 业务 / `C` 公用）与前端路由前缀（业务 `/` vs 管理 `/admin/**`）彻底分离**业务工作台**与**管理控制台**。
   - 两套空间的**侧边栏菜单、首页、多标签页（Tabs）状态完全独立**，严禁混排。
2. **零 Emoji 与去 AI 化铁律**：
   - **全站 `src/` 目录严禁出现任何 Unicode Emoji 字符**（包括菜单、标题、按钮、KPI 卡片、状态标签、空态文案、登录页），统一替换为 Element Plus 线性 SVG 图标或纯文本。
   - 移除浮夸的渐变背景、大阴影、霓虹高亮色和多余装饰徽章；回归**克制、方正、高信息密度、1px 清晰边框**的专业金融软件质感。
3. **全站输入框专项治理**：
   - 在 `packages/shared-ui/src/theme/tokens.css` 与 `QueryFilterBar.vue` 中从底层统一锁死所有表单控件高度（`32px` 基准 / `28px` 紧凑筛选条）、内边距、圆角（`4px`）、Label 宽与不换行（`white-space: nowrap`）、`flex` 栅格对齐以及明暗双主题下的边框/聚焦/占位符对比度。

---

## 2. 非目标（Out-of-Scope）

- 不改动任何后端业务计算逻辑、数据库表结构（不新增 Flyway 表，复用现有 `tm_module.PERMITFLAG` 与 `sys_users.ADMINFLAG`）或 `phase3-suite` 对账基准。
- 不拆分成两个独立的前端部署容器。

---

## 3. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_4c_01_TASK1_BACKEND_WORKSPACE_ISOLATION.md` | 后端基于 `PERMITFLAG` 分域下发菜单、权限硬校验、严格业管分离配置开关与 3 角色沙箱种子 | Phase 4B 完成 |
| **TASK 2** | `phase_4c_02_TASK2_FRONTEND_DUAL_WORKSPACE.md` | 前端业务工作台与 `/admin/**` 管理控制台双布局/双路由/双 Tabs 彻底分离 | 依赖 TASK 1 |
| **TASK 3** | `phase_4c_03_TASK3_DE_AI_AND_INPUT_FIX.md` | 全站清零 Emoji、去除 AI 模板感视觉样式、专项统一修复所有页面输入框与筛选栏 | 依赖 TASK 2 |