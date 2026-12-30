# Phase 4C — TASK 3：全站去 AI 化视觉清洗（清零 Emoji）与输入框专项修复

> **所属阶段**：Phase 4C（视觉去 AI 化 + 全站输入框系统性修复）
> **前置依赖**：TASK 2 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **全站 Emoji 彻底清零（硬门禁）**：
   - 扫描 `packages/shared-ui/src/`、`packages/datamid-admin/src/`、`apps/risk-portal/src/` 中所有 `.vue`、`.ts` 文件，**删除/替换全部 Unicode Emoji 字符**（如图标前缀、状态点、空态提示、欢迎语、标题修饰、按钮文本等），一律改用克制的 Element Plus 线性图标（`@element-plus/icons-vue`）或纯文字。
2. **去除“AI 模板感”视觉样式**：
   - 收敛 `LoginPage.vue`、`HomePage.vue`、`PortalLayout.vue`、`AdminLayout.vue` 及各业务页：去掉大面积渐变背景、夸张发光阴影、多余彩色圆角药丸徽章、假大空副标题文案；
   - 回归**传统专业金融软件的克制感**：统一白底（深色为炭灰底）、1px 清晰边框（`#dfe4ec` / `#2a3445`）、紧凑一致的区块间距（`12px`）、克制的主色（仅用于主按钮、激活态与关键链接）。
3. **全站输入框与筛选栏系统性修复（核心重点）**：
   - 在 `packages/shared-ui/src/theme/tokens.css` 底部统一加固 Element Plus 表单控件样式规则（覆盖 `el-input`、`el-select`、`el-date-picker`、`el-input-number`、`el-textarea`）：
     - **统一高度**：表单默认 `32px`，顶部筛选条 `QueryFilterBar` 内统一 `30px`，严禁同一行出现高低不齐；
     - **修复 `.el-input__wrapper` / `.el-select__wrapper` 嵌套边框、双层阴影、内边距异常与聚焦态色差**；
     - **修复明暗双主题对比度**：显式绑定背景色、主文字色、Placeholder 色（`--fin-text-disabled`）与边框色（`--fin-border-strong`），避免浅色发飘或暗黑文字看不清；
     - **修复宽度与 Label 排版**：筛选表单项强制 `flex-wrap: wrap` + 合理最小宽度（如文本/下拉 `180px`、日期范围 `240px`），Label 强制 `white-space: nowrap` 且右对齐/固定间距，彻底杜绝文字折两行、按钮被挤飞、输入框窄成一条缝的问题；
     - 清理 `QueryFilterBar.vue` 与各业务页（尤其是 `LoginPage`、主数据、监控、五级、三单、绩效、压测、`datamid-admin`）内联写死的冲突高度/宽/padding 样式。

### Out-of-Scope（本 Task 严禁触碰）
- 不修改任何 API 请求逻辑、权限码或 `workspaces` 路由隔离逻辑。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-ui/`：
- **修改** `packages/shared-ui/src/theme/tokens.css`（全站输入框、筛选栏与去 AI 化核心样式）
- **修改** `packages/shared-ui/src/components/QueryFilterBar.vue`、`KpiMetricStrip.vue`、`DetailDrawer.vue`、`FinanceTable.vue`
- **修改** `apps/risk-portal/src/pages/`（全量清零 Emoji + 清理冲突内联表单样式，重点修复 `LoginPage.vue`、`HomePage.vue` 及各业务筛选表单）
- **修改** `packages/datamid-admin/src/pages/`（同步清零 Emoji 与修复输入框）

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4C-3-01 | 硬门禁/正则 | 扫描前端全部 `src/` 文件是否含常见 Unicode Emoji | 零命中 |
| T4C-3-02 | 视觉/输入框 | 在 1440×900 与 1920×1080 下检查 `light`/`dark` 主题各页面筛选栏与弹窗表单 | 所有输入框高度严格一致、无双边框、Label 不换行、暗黑模式清晰可读 |
| T4C-3-03 | 构建/回归 | 执行全量 `typecheck` + `lint` + `test` + `build` | 100% 通过，零报错 |

---

## 4. 完成定义（DoD）与可执行验收命令

```powershell
# 1. 前端全量校验与生产构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build

# 2. 粗检前端源码中是否仍残留 Emoji（应无输出）
Get-ChildItem apps\risk-portal\src, packages\shared-ui\src, packages\datamid-admin\src -Recurse -Include *.vue,*.ts |
  Select-String -Pattern "[\uD83C-\uDBFF\uDC00-\uDFFF]"
```