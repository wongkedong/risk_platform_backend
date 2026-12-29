# Phase 3B — TASK 5：前端 5 个核心监控工作台页面、验收与双仓库 README 维护

> **所属阶段**：Phase 3B 收口验收（前端核心页面 + 切片独立启停验证 + 文档同步）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `apps/risk-portal/src/pages/` 按 3 个切片目录落地 **5 个核心页面**（全部复用 `shared-ui` 的 `<FinanceTable>`、`<FinanceChart>`、`<QueryFilterBar>`、`<ImportExportBar>`、`useTablePreference` 与 `useDict`）：
   - `monitoring/MonitoringOverviewPage.vue`（监管概览与风险分析看板：预警/违规统计卡、趋势折线图、穿透下钻明细表）
   - `monitoring/IndicatorConfigPage.vue`（监督指标列表、规则/参数维护、组合监控点绑定、特定资产维护 Tab）
   - `monitoring/RectifyAndLogPage.vue`（整改主单/明细跟踪 + `li_isup_log` 监控日志查询 Tab）
   - `fivelevel/FiveLevelWorkbenchPage.vue`（五级分类工作台：多维筛选、单条/批量确认、历史批次快照与风险日志抽屉）
   - `threelist/ThreeListPage.vue`（三单汇总与明细页：批次切换、风险日志、异步导出）
2. 在 `apps/risk-portal/src/router/` 中按 `capabilities` 模块开关（`monitoring` / `fivelevel` / `threelist`）与权限码动态挂载 5 条路由。
3. 编写 `monitoringPages.test.ts` 前端页面渲染与开关裁剪单测。
4. **维护双仓库 `README.md`**：
   - 更新 `risk-platform-backend/README.md`：记录 3 个新垂直切片开关（`monitoring`/`fivelevel`/`threelist`）、`ExternalRiskPushExt` 外挂推送指南、`/interf/risk` API 签名鉴权说明、`li_specific_asset_type` 双库同步口径及跳过的基线缺失表清单。
   - 更新 `risk-platform-ui/README.md`：补充 Phase 3B 新增的 5 个核心页面路由、权限码与能力裁剪说明。

### Out-of-Scope（本 Task 严禁触碰）
- 不开发 `visualconfig` SQL 调试界面的复杂前端编辑器。
- 不开发 Phase 3C（绩效归因）或 Phase 3D（压力测试）页面。

---

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`
- **新增** `apps/risk-portal/src/api/`（`monitoringApi.ts`、`fivelevelApi.ts`、`threelistApi.ts`）
- **新增** `apps/risk-portal/src/pages/monitoring/`（`MonitoringOverviewPage.vue`、`IndicatorConfigPage.vue`、`RectifyAndLogPage.vue`）
- **新增** `apps/risk-portal/src/pages/fivelevel/FiveLevelWorkbenchPage.vue`
- **新增** `apps/risk-portal/src/pages/threelist/ThreeListPage.vue`
- **修改** `apps/risk-portal/src/router/index.ts` & `guards.ts`
- **新增** `apps/risk-portal/tests/monitoringPages.test.ts`
- **修改** `README.md`

### 后端仓库 `risk-platform-backend/`
- **修改** `README.md`

---

## 3. 详细技术规格

### 3.1 路由、切片能力与权限码映射
- `/monitoring/overview` → `capability: monitoring` + `permission: monitoring:overview:view`
- `/monitoring/indicators` → `capability: monitoring` + `permission: monitoring:config:view`
- `/monitoring/rectifications` → `capability: monitoring` + `permission: monitoring:rectify:view`
- `/fivelevel/workbench` → `capability: fivelevel` + `permission: fivelevel:view`
- `/threelist/overview` → `capability: threelist` + `permission: threelist:view`

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3B-5-01 | 正常 | 渲染 5 个核心监控页面（含 Mock API 筛选、分页、趋势图与批量确认弹窗） | 无控制台报错，虚拟滚动与主题切换正常 |
| T3B-5-02 | 边界/开关 | 模拟 `capabilities` 仅含 `monitoring`（关闭 `fivelevel`/`threelist`） | 侧边栏自动隐藏五级分类与三单菜单，直访被守卫拦截跳转 `/403` |
| T3B-5-03 | 文档 | 复核双仓库 `README.md` | 新切片开关、API 签名、外挂扩展点与页面路由完整准确 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
# 1. 前端全量类型检查、规范检查、单测与生产构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build

# 2. 后端全量回归与架构门禁
cd F:\company\risk-platform-backend
mvn clean verify
```