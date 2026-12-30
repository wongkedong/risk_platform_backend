# Phase 4A — TASK 5：自动化性能压测基线、全域回归验收与交付运维手册

> **所属阶段**：Phase 4A 收口验收（性能量化证明 + 运维交付文档 + 进入 Phase 4B 视觉精修前的稳态基线）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **构建轻量自动化性能压测工具**（`tools/perf-benchmark/`，基于 JDK 17 `HttpClient` + 虚拟/固定线程池，零外部重型依赖）：
   - 场景 A（**高频看板吞吐与 P95**）：并发 20 线程压测监控概览、绩效排名窄表、声明式语义视图查询，输出 QPS、P50/P95/P99 耗时与错误率（目标：P95 < 200ms，错误率 0%）；
   - 场景 B（**资源舱壁隔离验证**）：后台并发提交多个 `local-deterministic` 压测任务打满 `compute-heavy` 信号量的同时，前台并发发起 `query-fast` 查询，验证前台 P95 不劣化且错误率为 0%；
   - 输出标准 Markdown 压测报告 `perf-report.md`。
2. **增量更新 `deploy/docker/smoke-test.ps1`**：追加 Phase 4A 探测项（语义视图查询、数据质量探针巡检、标品配置包导出与 Dry-Run、窄表看板接口）。
3. **编写生产交付运维手册 `deploy/docker/OPS_RUNBOOK.md`**：
   - 覆盖 `lite` / `full` 双规格切换、Caffeine ↔ Redis 切换、标品配置包导入/回滚操作、`./ext` 客户外挂热部署、数据质量巡检排障与备份恢复 SOP。
4. **维护双仓库 `README.md`**：
   - 更新 `risk-platform-backend/README.md`：记录 Phase 4A 新增的窄表预聚合、资源舱壁隔离、声明式语义引擎、低实施成本三件套、双规格 Docker 编排与性能压测命令。
   - 更新 `risk-platform-ui/README.md`：补充 `datamid-admin` 新增的声明式语义视图入口说明，并注明下一阶段 Phase 4B 将进行全站金融风 UI 精修。

### Out-of-Scope（本 Task 严禁触碰）
- 不引入 JMeter/Gatling 等重型外部依赖（保持 `tools/perf-benchmark` 轻量自包含）。
- 不在本 Task 开展 Phase 4B 全站视觉精修。

---

## 2. 涉及文件清单

### 后端仓库 `risk-platform-backend/`
- **新增** `tools/perf-benchmark/`（`pom.xml`、`PerfBenchmarkMain.java`、`BenchmarkReportWriter.java`）
- **修改** `deploy/docker/smoke-test.ps1`
- **新增** `deploy/docker/OPS_RUNBOOK.md`
- **修改** `README.md`

### 前端仓库 `risk-platform-ui/`
- **修改** `README.md`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4A-5-01 | 性能 | 对运行中的 Docker 沙箱执行 `tools/perf-benchmark` 场景 A & B | 场景 A 零错误率且 P95 达标；场景 B 后台重计算不拖慢前台交互查询 |
| T4A-5-02 | 回归/对账 | 全量执行 `mvn clean verify` 与 `reconciliation-tool` `phase3-suite` | 全量单测、架构门禁、4 组金融精度对账 100% 通过 |
| T4A-5-03 | 文档 | 复核 `OPS_RUNBOOK.md` 与双仓库 `README.md` | 命令、端口、Profile 名称与配置键名 100% 准确 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
# 1. 后端全量回归与架构门禁
cd F:\company\risk-platform-backend
mvn clean verify

# 2. 全域金融精度对账回归
java -jar tools/reconciliation-tool/target/reconciliation-tool-1.0.0-SNAPSHOT.jar \
  --manifest tools/reconciliation-tool/fixtures/phase3-suite/manifest.json

# 3. 编译性能压测工具（Docker 沙箱运行时可执行压测）
mvn -f tools/perf-benchmark/pom.xml clean package
# java -jar tools/perf-benchmark/target/perf-benchmark-1.0.0-SNAPSHOT.jar --base-url http://localhost:8080

# 4. 前端全量校验与构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build
```