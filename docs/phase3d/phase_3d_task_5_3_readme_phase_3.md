# Phase 3D — TASK 5：前端 3 个核心压测页面、双仓库 README 维护与 Phase 3 收口

> **所属阶段**：Phase 3D 收口验收（Phase 3 全域业务迁移正式收官）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `apps/risk-portal/src/pages/stresstest/` 落地 **3 个核心页面**（沿用现有 `shared-ui` 组件规范：`<FinanceTable>`、`<FinanceChart>`、`<QueryFilterBar>`、`<ImportExportBar>`、`useTablePreference`、`useTaskProgress`）：
   - `StressConfigPage.vue`（压测情景、模板与流动性折算系数配置 Tab 页，支持冲击参数表单编辑）
   - `StressTaskPage.vue`（压测任务发起抽屉【可选组合/模板/引擎】、任务历史列表、接入 `useTaskProgress` 展示 SSE 实时进度条与取消按钮）
   - `StressResultPage.vue`（压测结果分析：组合级汇总表与柱状对比图、资产级穿透下钻、点击指标值弹出 **`CALC_PROC` 计算过程可解释性抽屉**、内置 `riskfactorcalc` 敏感度即时试算 Tab、异步导出按钮）
2. 在 `apps/risk-portal/src/router/` 按 `capability: stresstest` 与权限码（`stresstest:*:view`）动态挂载 3 条路由。
3. 编写 `stresstestPages.test.ts` 前端页面渲染、SSE 进度响应、`CALC_PROC` 抽屉与能力裁剪单测。
4. **维护双仓库 `README.md` 与输出节点 3 复核摘要**：
   - 更新 `risk-platform-backend/README.md`：记录 `features.stresstest.enabled`、`local-deterministic` vs `fin-remote` 引擎切换配置、`V3_4_0` 新标准压测表、旧版压测下线清单及 Phase 3 全域对账命令。
   - 更新 `risk-platform-ui/README.md`：补充 Phase 3D 新增的 3 个压测页面路由与权限码（全站核心页面累计 22 页）。

### Out-of-Scope（本 Task 严禁触碰）
- 不在本 Task 做全站视觉精修（留待 Phase 4 统一视觉升级与性能压测）。

---

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`
- **新增** `apps/risk-portal/src/api/stresstestApi.ts`
- **新增** `apps/risk-portal/src/pages/stresstest/`（`StressConfigPage.vue`、`StressTaskPage.vue`、`StressResultPage.vue`）
- **修改** `apps/risk-portal/src/router/index.ts` & `guards.ts`
- **新增** `apps/risk-portal/tests/stresstestPages.test.ts`
- **修改** `README.md`

### 后端仓库 `risk-platform-backend/`
- **修改** `README.md`

---

## 3. 详细技术规格

### 3.1 路由、切片能力与权限码映射
- `/stresstest/config` → `capability: stresstest` + `permission: stresstest:config:view`
- `/stresstest/tasks` → `capability: stresstest` + `permission: stresstest:task:view`
- `/stresstest/results` → `capability: stresstest` + `permission: stresstest:result:view`

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3D-5-01 | 正常 | 渲染 3 个压测核心页，模拟发起任务并接收 `useTaskProgress` SSE 进度事件 | 进度条实时推进，完成后可跳转结果页并打开 `CALC_PROC` 钻取抽屉 |
| T3D-5-02 | 正常 | 在敏感度试算 Tab 输入冲击参数并点击试算 | 实时展示 `BigDecimal` 格式化净值变动与计算公式 |
| T3D-5-03 | 边界/开关 | 模拟 `capabilities` 不含 `stresstest` | 侧边栏自动隐藏压测菜单，直访被守卫拦截跳转 `/403` |
| T3D-5-04 | 文档 | 复核双仓库 `README.md` | 全站 7 个垂直切片开关、22 个核心页面路由与对账命令准确无误 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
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

> **Phase 3 → Phase 4 节点 3 复核提示**：本 Task 验收通过后，Phase 3 全部业务域垂直切片正式收口。进入 Phase 4 前，按计划导出一次 `features/` 全量目录、`datamid-plugins/`、`./ext` 与 `deploy/` 结构，即可启动 Phase 4（新底座语义升级、全站 UI 精修、双规格装配验证与性能压测）。