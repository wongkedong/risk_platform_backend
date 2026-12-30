# Phase 4B — TASK 4：双主题全页视觉巡检、双规格验收与整套系统重构收官

> **所属阶段**：Phase 4B 收口验收（整套新风险绩效系统重构正式收官）
> **前置依赖**：TASK 1 ~ TASK 3 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **双主题全页质量与无障碍巡检**：
   - 在 `light` 与 `dark` 两套主题下逐页核查对比度（WCAG AA 文本与语义色达标）、1440×900 与 1920×1080 常见 Windows 办公屏分辨率下无横向溢出与文字截断、空态/加载态/错误态（含 `traceId` 展示）兜底完整；
   - 修复巡检中发现的 CSS 细节及暗黑模式下 Element Plus 弹窗/下拉框对比度瑕疵。
2. **双规格（`lite` / `full`）端到端视觉与构建验收**：
   - 验证 `lite` 模式（仅 `masterdata` + `monitoring` + `integration`）与 `full` 模式（全 7 切片）下，侧边栏菜单、首页驾驶舱 KPI 与卡片网格均自然排版、无空洞与 404/403 残留；
   - 验证生产构建产物 `pnpm --filter @risk-platform/risk-portal build` 零告警、无全量 `echarts` 引入。
3. **最终维护双仓库 `README.md` 与验收记录**：
   - 更新 `risk-platform-ui/README.md`：记录 `light` / `dark` 双主题设计体系、`shared-ui` 完整组件清单（含 `KpiMetricStrip`/`DetailDrawer`）与 17 个业务页 + 驾驶舱演示指引。
   - 更新 `risk-platform-backend/README.md`：补充 `07_phase4b_rich_demo_seed` 演示数据说明与全系统重构完成状态总览。

### Out-of-Scope（本 Task 严禁触碰）
- 不再引入新的业务功能需求或后端 Schema 变更。

---

## 2. 涉及文件清单

- **修改** `risk-platform-ui/packages/shared-ui/src/theme/tokens.css`（按巡检结果做最终微调）
- **新增** `risk-platform-ui/docs/UI_VISUAL_QA_CHECKLIST.md`（双主题 × 双分辨率 × 双规格验收记录）
- **修改** `risk-platform-ui/README.md`
- **修改** `risk-platform-backend/README.md`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4B-4-01 | 视觉/无障碍 | 巡检 `LoginPage`、`HomePage`、`MonitoringOverviewPage`、`FiveLevelWorkbenchPage`、`StressResultPage` 的双主题表现 | 对比度达标、圆角/间距一致、无文字遮挡或溢出 |
| T4B-4-02 | 构建/全量回归 | 执行前端全量 `typecheck` + `lint` + `test` + `build` 与后端 `mvn clean verify` | 100% 通过，Docker 沙箱 `smoke-test.ps1` 全绿 |
| T4B-4-03 | 文档 | 复核双仓库 `README.md` 与 `UI_VISUAL_QA_CHECKLIST.md` | 与最终交付状态 100% 对齐 |

---

## 4. 完成定义（DoD）与可执行验收命令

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

# 3. Docker 沙箱全链路重建与冒烟验收（含 07_phase4b 饱满时序数据）
cd F:\company\risk-platform-backend\deploy\docker
docker compose down -v
docker compose up -d --build
pwsh -File smoke-test.ps1
```