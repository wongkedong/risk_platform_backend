# Phase 1 — TASK 4：`acl` 防腐层（`fin` 双组路由、压测状态机/SSE、`fxjx_batch` 与 `fin` 反向兼容）

> **所属阶段**：Phase 1（兼容区核心资产防腐隔离与缓存失效闭环）
> **前置依赖**：TASK 1（SPI/错误码）、TASK 2（元数据读取）、TASK 3（缓存与 DB 任务队列）
> **定点参考老源码（仅只读核对细节）**：
> - `../legacy/jxdatamid/InvestVane/src/main/java/com/jixu/datamid/api/mamage/service/impl/ApiManageServiceImpl.java`（`getPyResult` 参数编排与 `PyResultData` 结构）
> - `../legacy/jxdatamid/InvestVane/src/main/java/com/jixu/datamid/export/service/impl/ExportTaskServiceImpl.java`（`export_task` 与回调字段）
> - `../legacy/service-limitmanage/fxjx_batch/src/main/java/com/joyintech/batch/controller/SysBatchStartController.java`（`/sysBatchApi/*` 四端点）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 实现 **`fin` 双组路由与配置化节点池**：按配置 `acl.fin.online.nodes`（在线轻量组，默认超时 30s）与 `acl.fin.heavy.nodes`（离线/压测/导出重算组，强制异步排队）严格隔离，彻底替代 Eureka/Nacos/硬编码 IP。
2. 实现 **`fin` 同步查询与异步压测/导出适配**：
   - 同步：封装 `getPyResult`（兼容读取 `cjc_view.VIEW_NAME`/`VIEW_PARAMS` 与 `tm_sys_parameter` 中 `TICM-ZT` 缓存参数），归一 `status`/`code="0"` 成功判定，脱敏日志写入 `jxd_interfacelog`（强制填充非空 `endtime`）。
   - 异步：封装压测提交（`stress_test_base` / `stress_test`）与 `export_task` 异步导出（保留历史列 `REUSLT_FILE`），接入 `jx_acl_task` 8 态状态机、防重提交幂等键、进度 SSE 推送（`GET /api/v1/acl/tasks/{taskId}/events/stream`）与优雅中止（`POST /api/v1/acl/tasks/{taskId}/cancel`）。
3. 实现 **`fxjx_batch` 适配**：封装 `/sysBatchApi/exeJixuAdapterAsync/{jobId}`、`fetchJobStatus/{instanceid}`、`getJobList`、`health`，修正旧版 `fetchJobStatus` 无记录时误返回 `RUN` 的死循环隐患（超阈值转 `TIMEOUT`）。
4. 实现 **`fin` 反向兼容被调端（Inbound Legacy Facade）**：暴露 `/dataModel/getModelConfigList`、`/dataModel/getAllDbConnList`、`/port/getUserPortList`、`/export/exportStatusUpdate` 及别名 `/export/pythonExportFinished`，保障 155 个 notebook 切换新中台零 404。
5. 实现 **批处理回调与缓存失效闭环**：暴露 `POST /internal/acl/batch-callback`（HMAC 签名校验 + `eventId` 幂等），按任务成功事件联动 `CacheInvalidationService` 执行 L1/L2/L3 失效；失败/取消事件严禁触发成功数据缓存失效。

### Out-of-Scope（本 Task 严禁触碰）
- 严禁修改 `../legacy/fin_indicators/` 与 `../legacy/service-limitmanage/fxjx_batch/` 内部算法。
- 严禁主动写入或篡改 `cjc_dask_config`、`jxp_batch_run_coord`、`jxp_group_job`、`jxp_job_log`。
- 不实现前端压测页面与旧版 `stresstestmanage` 存储过程。

---

## 2. 涉及文件清单

- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/config/AclProperties.java`（节点池、超时、并发上限、HMAC 密钥配置）
- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/fin/`（`FinNodeRouter.java`、`FinHttpClient.java`、`FinSyncQueryAdapter.java`、`FinAsyncStressAdapter.java`、`FinProtocolNormalizer.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/batch/FxjxBatchAdapter.java`
- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/log/SensitiveLogSanitizer.java`（凭据 `***`、`curUser` 哈希、`port_ids` 仅记数量与摘要）
- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/api/`（`AclTaskController.java`：receipt/events/SSE/cancel；`AclBatchCallbackController.java`：`/internal/acl/batch-callback`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/acl/inbound/FinInboundLegacyController.java`（承接 `fin` 反向查询与导出完成双路径回调）
- **新增** `risk-app/src/test/java/com/jxrisk/app/acl/`（WireMock 模拟 `fin` 与 `fxjx_batch` 的全协议、路由隔离、SSE、取消与回调失效集成测试）

---

## 3. 详细技术规格

### 3.1 `fin-online` vs `fin-heavy` 强制路由规则
- **走 `fin-online`**：只读 `query_ind_libs` / `query_ind_class`（且无 `isExport`/`is_async_export`/`exportFlag=1`）、元数据接口（`/robot_tool/get_*`、`/olap/get_olap_*`）；硬超时默认 `30s`，返回行数超限（默认 `50000`）拒绝并提示走异步导出。
- **强制走 `fin-heavy` + 异步队列**：所有 `stress_test`/`stress_test_base`、`/job/run_batch`、带导出标记的查询、未登记白名单端点；下载/清理导出文件按 `workerNode` 粘性直连执行节点。
- **错误码归一**：`status==true`（存在时）或 `code=="0"` 判成功；两者矛盾报 `40005`（协议不匹配）；连接失败报 `40001`；超时报 `40004`；上游计算失败报 `40002` 并透传脱敏后的 `msg_list` 摘要。

### 3.2 异步任务 SSE 推送与优雅中止
- `GET /api/v1/acl/tasks/{taskId}/events/stream`（`text/event-stream`）：建连首帧推送 `snapshot`，后续推送 `progress`（含单调递增 `seq` 与 `phase`），每 15s 推送 `heartbeat`，终态推送 `terminal`；支持 `Last-Event-ID` 断线续推。
- `POST /api/v1/acl/tasks/{taskId}/cancel`：CAS 将 `RUNNING` 置为 `CANCELLING`，调用下游停止接口（若下游无停止接口则拉黑 `taskId` 丢弃迟到结果），终态落 `CANCELLED` 且**不触发成功缓存失效**。

### 3.3 `fin` 反向兼容与 `export_task` 对齐
- `FinInboundLegacyController` 同时映射 `POST /export/exportStatusUpdate` 与 `POST /export/pythonExportFinished` 至同一幂等处理服务，更新 `export_task`（严格映射列 `REUSLT_FILE`、`LOCK_VERSION`）。
- 写 `jxd_interfacelog` 时必须确保 `endtime` 非空（按年 RANGE 分区主键约束），且 `req_msg` 必须经 `SensitiveLogSanitizer` 脱敏。

### 3.4 回调事件与缓存失效联动
- `POST /internal/acl/batch-callback` 校验 HMAC-SHA256 签名与 ±5 分钟防重放时间戳，按 `eventId` 幂等去重。
- 仅当 `state == SUCCEEDED` 时调用 `CacheInvalidationService` 按 `affectedBusinessDates` + `affectedTables`/`affectedModels` 执行 L1 失效；`batch_platform_date` 事件触发全局 `cache_epoch` 自增（L3）；`FAILED`/`TIMED_OUT`/`CANCELLED` 仅记录审计日志，严禁失效已缓存的可用数据。

---

## 4. 依赖与防回归约束

- 严禁在 `acl` 中直接依赖业务域切片（`features.*`）或老包名。
- 严禁在日志中输出明文密码、Token、完整 `port_ids` 或 `PyResultData.root/data` 原始行数据。
- 所有 `fin` 与 `fxjx_batch` 外部调用在测试中必须使用 WireMock 隔离，不依赖真实内网节点即可 100% 跑通 CI。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4-01 | 正常/路由 | 分别发起在线 `getPyResult`（样本 C）与带 `is_async_export=true` 请求 | 前者路由至 `fin-online` 同步返回 `ApiResponse`；后者强制入 `fin-heavy` 队列返回 `AsyncReceipt` |
| T4-02 | 正常/SSE | 提交样本 D 压测任务，订阅 SSE 并模拟状态从 `QUEUED → RUNNING → SUCCEEDED` | 收到 `snapshot → progress → terminal`，重复同参提交命中幂等返回同一 `taskId` |
| T4-03 | 异常/取消 | 压测运行中调用 `POST /api/v1/acl/tasks/{taskId}/cancel` | 状态转 `CANCELLING → CANCELLED`，不触发成功态缓存失效 |
| T4-04 | 正常/反向兼容 | 模拟 `fin` 分别回调 `/export/pythonExportFinished` 与请求 `/dataModel/getModelConfigList` | 均返回 200，正确更新 `export_task.REUSLT_FILE` 并返回模型配置 |
| T4-05 | 异常/脱敏 | 模拟 `fin` 504 超时及传入含 `password`/长 `port_ids` 的请求 | 返回错误码 `40004`，断言日志输出中无明文凭据且 `port_ids` 仅保留数量与摘要 |
| T4-06 | 正常/回调 | 分别发送 `SUCCEEDED` 与 `FAILED` 跑批回调事件至 `/internal/acl/batch-callback` | `SUCCEEDED` 精准失效对应日期缓存并记审计表；`FAILED` 不失效缓存；重复 `eventId` 幂等跳过 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- `acl` 出站、反向兼容、SSE 推送、脱敏日志与缓存失效闭环全部经 WireMock 集成测试验证通过，架构门禁全绿。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="*Acl*,*Fin*,*Batch*,ArchitectureGatesTest"
```