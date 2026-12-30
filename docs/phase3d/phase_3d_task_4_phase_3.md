# Phase 3D — TASK 4：Phase 3 全域金融精度自动化对账套件、沙箱种子与开关验收

> **所属阶段**：Phase 3D（Phase 3 全域精度对账收口 + Docker 沙箱闭环）
> **前置依赖**：TASK 1 ~ TASK 3 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **建立 Phase 3 全域金融精度自动化对账套件**（基于 Phase 1 `tools/reconciliation-tool/`）：
   - 在 `tools/reconciliation-tool/fixtures/phase3-suite/` 新增覆盖 **3A（主数据估值/基准权重）、3B（监控指标值/五级分类余额/三单敞口）、3C（绩效收益率/夏普/Brinson/Campisi 归因）、3D（压测损益/净值回撤/流动性覆盖率）** 的 4 组标准基线夹具（`old.json` / `new.json` + Schema + `manifest.json`）；
   - 固化金融容差配置文件（金额 $\le 0.01$、比率/收益率 $\le 10^{-6}$、日期/枚举零容差），提供一键回归校验命令，输出 Markdown/JSON 对账报告。
2. **补齐 Docker 沙箱压测合成种子**（幂等编写，衔接 `phase3B_A` 与 `phase3C`）：
   - 新增 `deploy/docker/initdb/mysql/05_phase3d_demo_seed_mysql.sql`：补齐 3 个压测核心页面的 `tm_module` / 超级管理员 `tm_role_module_permit` 菜单授权、3 个压测情景（利率 +50bp / 信用利差 +80bp / 流动性高赎回）、2 个压测模板、4 条流动性折算系数与 1 条已完成历史任务实例。
   - 新增 `deploy/docker/initdb/clickhouse/05_phase3d_demo_seed_clickhouse.sql`：写入对应历史 `testId` 的 `tag_st_port_ind_value`、`tag_st_asset_ind_value`、`tag_st_port_ind_value_exp`（含 `CALC_PROC`）与 `tag_ptl_liquidity_risk` 样本（`_sign=1`）。
3. **增量更新 `deploy/docker/smoke-test.ps1`**：追加 Phase 3D 探测项（情景/模板列表、提交 1 次 `local-deterministic` 压测任务、轮询至 `SUCCEEDED`、校验结果与 `CALC_PROC`、`factor-calc/simulate` 试算）。
4. **编写切片独立启停集成测试**：验证 `features.stresstest.enabled=false` 时，`stresstest` 路由、守卫与首页卡片均不加载。

### Out-of-Scope（本 Task 严禁触碰）
- 不修改 `tools/reconciliation-tool` 核心 DiffEngine 算法（仅扩充 Phase 3 夹具与清单）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `tools/reconciliation-tool/fixtures/phase3-suite/`（`manifest.json` 及 3A/3B/3C/3D 4 组对账夹具与 Schema）
- **新增** `deploy/docker/initdb/mysql/05_phase3d_demo_seed_mysql.sql`
- **新增** `deploy/docker/initdb/clickhouse/05_phase3d_demo_seed_clickhouse.sql`
- **修改** `deploy/docker/smoke-test.ps1`
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/stresstest/StressTestToggleTest.java`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3D-4-01 | 正常/对账 | 运行 `reconciliation-tool` 执行 `phase3-suite/manifest.json` | 4 组域对账全部 `PASS`，金融容差内零偏差 |
| T3D-4-02 | 边界/开关 | 以 `--features.stresstest.enabled=false` 启动上下文 | `stresstest` 路由/守卫/首页卡片均不加载，`capabilities` 无 `stresstest` |
| T3D-4-03 | 正常/沙箱 | 执行 `smoke-test.ps1` 覆盖 Phase 1～3D 全部探测 | 全部输出 `[PASS]`，含本地引擎端到端跑通 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app,tools/reconciliation-tool -Dtest="StressTestToggleTest,DiffEngineTest,ArchitectureGatesTest"
# 运行 Phase 3 全域对账回归
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json
```