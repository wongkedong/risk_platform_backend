# Phase 3D — TASK 2：双引擎压测执行器（`fin-remote` / `local-deterministic`）、SSE 进度与 `riskfactorcalc`

> **所属阶段**：Phase 3D（可插拔计算引擎与异步任务编排）
> **前置依赖**：TASK 1（`st_task_run` 表与配置核心就绪）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **抽象 `StressExecutionEngine` 接口**（对接 Phase 1 `ModelExecutorSpi` 规范），实现两种可配置切换的执行引擎：
   - **`LocalDeterministicStressEngine`（`local-deterministic`，沙箱默认）**：基于 `BigDecimal` 确定性金融公式实现核心压测计算（利率平移久期冲击 $\Delta P \approx -D_{mod} \cdot \Delta y$、信用利差扩大冲击、权益净值回撤冲击、流动性赎回率与覆盖率测算），生成组合级/资产级结果与**人类可读的 `CALC_PROC` 计算过程说明**，通过 `ClickHouseCollapseWriter` 写入 `tag_st_port_ind_value`、`tag_st_asset_ind_value` 与 `tag_st_port_ind_value_exp`。
   - **`FinRemoteStressEngine`（`fin-remote`）**：桥接 Phase 1 `FinAsyncStressAdapter` 向外部 `fin` 节点提交异步压测任务并同步回调状态。
2. **异步任务编排与 SSE 实时进度**：
   - 提交压测任务写入 `st_task_run` 并入队 Phase 1 `DbLocalTaskQueue`（`fin-heavy` 隔离线程池，避免阻塞日常查询）；
   - 实时更新阶段进度（`QUEUED` → `LOADING_DATA` 20% → `CALCULATING` 60% → `WRITING_RESULT` 90% → `SUCCEEDED` 100%），通过 Phase 1 `AclTaskEventStore` 推送 SSE 事件；
   - 支持任务取消（`TaskCancellationRegistry`）与超时熔断（默认 10 分钟），完成后发布 `EVENT_STRESSTEST_COMPLETED`。
3. **实现 `riskfactorcalc`（风险因子敏感度试算）**：提供同步轻量试算接口，输入组合 + 因子冲击（bp / %），基于 `BigDecimal` 即时返回预计损益、净值变动率与计算过程公式，不落盘脏数据。

### Out-of-Scope（本 Task 严禁触碰）
- 严禁使用 `double`/`float` 进行任何损益、久期、净值或覆盖率计算。
- 不实现压测结果报表查询与导出（留给 TASK 3）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/stresstest/`：
- **新增** `engine/`（`StressExecutionEngine.java`、`LocalDeterministicStressEngine.java`、`FinRemoteStressEngine.java`、`StressEngineRouter.java`、`RiskFactorCalcService.java`）
- **新增** `task/`（`StressTaskRepository.java`、`StressTaskService.java`、`StressTaskController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/stresstest/StressExecutionEngineTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/stresstest/...`）
- 任务编排：
  - `POST /tasks`（提交压测任务，返回 `AsyncReceipt{ taskId, state: QUEUED }`）
  - `GET /tasks`（分页查询历史任务实例）
  - `GET /tasks/{taskId}`（查任务详情与当前进度）
  - `POST /tasks/{taskId}/cancel`（取消运行中任务）
- 敏感度试算：
  - `POST /factor-calc/simulate`（实时返回 `{ portId, baseNav, shockedNav, pnl, drawdownPct, calcProc }`）
- SSE 进度复用 Phase 1 `GET /api/v1/acl/tasks/{taskId}/events`。

### 3.2 CK 写入防坑
- `LocalDeterministicStressEngine` 写 `tag_st_port_ind_value` 时必须填充非空 `NEXT_OPEN_START_DATE` 及保留拼写 `AVG_REMAIN_DURAION_CTH`/`P_INVESTER_PERCENT`/`I_INVESTER_PERCENT`；写 `tag_st_asset_ind_value` 时填充非空 `MDATE` 及保留拼写 `OUPON_SPECIES`。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3D-2-01 | 正常/本地引擎 | 使用 `local-deterministic` 提交利率 +50bp 压测任务 | 状态机完整推进至 `SUCCEEDED`，结果与 `CALC_PROC` 正确落盘，SSE 收到连续进度事件 |
| T3D-2-02 | 正常/精度 | 调用 `POST /factor-calc/simulate` 验证久期与净值冲击公式 | `BigDecimal` 精确到 6 位小数，与手工基准值误差为 `0` |
| T3D-2-03 | 异常/取消 | 任务运行中调用 `POST /tasks/{taskId}/cancel` | 任务安全终止并进入 `CANCELLED` 状态，无线程泄漏 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="StressExecutionEngineTest,ArchitectureGatesTest"
```