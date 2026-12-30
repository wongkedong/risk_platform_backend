# Phase 3C — TASK 4：沙箱合成种子 SQL、`smoke-test.ps1` 增量与切片启停验收

> **所属阶段**：Phase 3C（Docker 沙箱闭环与后端回归验证）
> **前置依赖**：TASK 1 ~ TASK 3 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **补充 Docker 沙箱合成演示种子**（幂等编写，衔接 `phase3B_A` 的 `02_demo_seed_*.sql`）：
   - 新增 `deploy/docker/initdb/mysql/04_phase3c_demo_seed_mysql.sql`：补齐 4 个绩效核心页面的 `tm_module` / 超级管理员 `tm_role_module_permit` 菜单授权、3 条 `user_scale_config` 规模分档、3 条 `tm_campisi_mapping` 映射、2 个 `ptl_panel_info` 报告面板、2 条历史报告快照、模板与评论样本。
   - 新增 `deploy/docker/initdb/clickhouse/04_phase3c_demo_seed_clickhouse.sql`：写入合成多日时序数据（`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_fin_daily` 覆盖 15～30 个交易日，便于前端曲线图展示）、Brinson / Campisi / 资产贡献 / 同业竞争组与排名样本（`_sign=1`，日期对齐 `sys_date`）。
2. **增量更新 `deploy/docker/smoke-test.ps1`**：追加 Phase 3C 4 个核心子域的主接口只读探测（规模分档、同业组、胜率时序、收益分解、报告列表）。
3. **编写切片独立启停集成测试**：验证 `features.performance.enabled=false` 时，`performance` 路由、守卫与首页卡片均不注册且 `capabilities` 不含 `performance`。

### Out-of-Scope（本 Task 严禁触碰）
- 不引入真实客户/生产数据。
- 不修改 Phase 1～3B 的既有种子主键。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `deploy/docker/initdb/mysql/04_phase3c_demo_seed_mysql.sql`
- **新增** `deploy/docker/initdb/clickhouse/04_phase3c_demo_seed_clickhouse.sql`
- **修改** `deploy/docker/smoke-test.ps1`（追加 Phase 3C 探测项）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/performance/PerformanceToggleTest.java`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3C-4-01 | 幂等性 | 连续执行 2 次 `04_phase3c_demo_seed_mysql.sql` | 零主键冲突报错 |
| T3C-4-02 | 边界/开关 | 以 `--features.performance.enabled=false` 启动测试上下文 | `performance` 路由/守卫/首页卡片均不加载，`capabilities` 无 `performance` |
| T3C-4-03 | 正常 | 在 Docker 沙箱重置初始化后执行 `smoke-test.ps1` | Phase 1～3C 全部探测项输出 `[PASS]` |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="PerformanceToggleTest,ArchitectureGatesTest"
# （若本地 Docker 沙箱运行中，可执行）
# pwsh -File deploy/docker/smoke-test.ps1
```