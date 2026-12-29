# TASK-0.3：兼容区（`fin` / `ycbatch` / `fxjx_batch`）防腐层与隔离规范

- **前置依赖**：已生成 `docs/phase0/01_audit_and_decommission.md`（可与 TASK-0.2 并行）
- **目标产物**：`docs/phase0/03_acl_fin_ycbatch_contract.md`

---

请先阅读 `docs/phase0/01_audit_and_decommission.md`，然后执行【TASK-0.3：兼容区防腐层与隔离规范】，输出文档至 `docs/phase0/03_acl_fin_ycbatch_contract.md`（不写实现代码，仅输出完整契约与隔离设计规范）。

请深度扫描以下源码，还原所有跨服务调用的真实协议与参数细节：
1. `jxdatamid` 中调用 `fin` 与 `ycbatch` 的全部代码（重点检索 `getPyResult`、`datamid/api`、`InvestVaneCommon/data/algo`、`feign`、HTTP 客户端、命令行调用、调度参数组装）。
2. `service-limitmanage` 中与压力测试（`stresstestconf`、`stresstestmanage`）、风险因子（`riskfactorcalc`）、`pyExport` 及 `fxjx_batch` 相关的调用链与回调逻辑。
3. 若工作区内存在 `fin` 与 `ycbatch` 源码，直接扫描其启动入口、路由/接口定义、并发模型（进程/线程/内存开销点）与落库方式；若不在工作区，基于调用方源码反推并显式标注需人工核对的字段。

输出文档必须包含以下章节：

## 1. 兼容区边界与“不动核心算法”原则
- 明确 `fin`、`ycbatch`、`fxjx_batch` 的保留范围、允许做的最小外围适配边界，以及严禁修改的内部算法区域。

## 2. 全量现有调用协议摸底清单
- 逐一列出对 `fin`（区分实时 `getPyResult`、每日 DWD→TAG 跑批、压力测试）、`ycbatch`、`fxjx_batch` 的每一类调用：
  调用方位置 | 协议与端点 | 真实入参结构与必填项 | 返回格式或落表位置 | 异常与超时处理现状 | 历史性能瓶颈点。

## 3. 防腐层（`jxdatamid-acl`）标准转换契约
- 定义统一执行上下文与老协议之间的字段映射规则、空值/日期格式/数值精度转换规则、错误码归一规范及敏感参数脱敏日志规范。

## 4. 异步任务状态机与并发控制规范
- 针对压力测试与重型跑批，定义完整状态流转（待提交、排队中、执行中、成功、失败、超时、手动取消）、防重复提交幂等键规则、进度采集与推送规范（对接后续 SSE/WebSocket）、以及优雅中止机制。

## 5. `fin` 动静分离与资源硬隔离规范
- 设计将 `fin` 拆分为“在线轻量计算组”与“离线及压测重算组”的路由分发规则（哪些接口走在线组，哪些强制进重算排队组）。
- 明确两套环境的硬隔离指标与运维约束：
  - Docker 容器化环境的 CPU/内存配额、并发上限与 OOM 保护策略；
  - 裸机 Linux 环境的进程隔离、CPU/内存硬上限控制与熔断降级阈值。

## 6. 批处理回调与缓存失效联动规范
- 规范 `ycbatch`、`fxjx_batch` 与 `fin` 每日跑批结束后的回调契约（成功/失败状态、影响业务日期、影响指标范围），确保自动触发 `jxdatamid` 当日缓存精准失效。