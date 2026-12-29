# Phase 3A — TASK 4：`features/integration` 可开关切片（导入与统一异步导出）

> **所属阶段**：Phase 3A（集成域核心出入口）
> **前置依赖**：TASK 1（`platform/export/`）、TASK 3（`masterdata` 组合写入命令与 `MasterDataReadContract`）
> **定点参考老源码（仅只读核对模板字段）**：
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/portbaseimport/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/pyExport/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/itbDownload/`

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app/src/main/java/com/jxrisk/app/features/integration/` 注册 `FeatureModuleDescriptor("integration", "集成与导入导出域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)` 控制。
2. 实现 **`portbaseimport`（产品基本信息导入）**：
   - 提供模板下载、Excel 上传解析与逐行校验；
   - **严禁直写 `dwd_ptl_info`**，解析校验通过后必须调用 `features/masterdata` 公开的组合保存命令写入，并在成功后发布 `MASTERDATA_IMPORT_COMPLETED` 事件。
3. 实现 **`pyExport` 与 `itbDownload` 统一异步导出**：
   - 接入 Phase 1 `acl`（`FinSyncQueryAdapter` / `fin-heavy` 队列）与 `platform/export/StreamExportWriter`；
   - 写入 `export_task`（严格锚定历史列名 **`REUSLT_FILE`**）与 `user_download_task`，支持用户从右上角“下载中心”实时跟踪进度并鉴权下载。
   - **修正老代码缺陷**：旧 `PyExportController` 中 `BeanUtil.copyProperties(empty, target)` 覆盖传入字段的 Bug 必须修正；旧 `ModelItbGroupDownloadService` 传空 `CurUserDto` 必须改为 `CurrentUserContext` 服务端解析。

### Out-of-Scope（本 Task 严禁触碰）
- 不迁入 `fivelevel` 的对外 `/interf/risk` 接口（留至 Phase 3B）。
- 不允许在 `integration` 内编写同步阻塞式万级行 Excel 导出。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/integration/`：
- **新增** `IntegrationModuleConfiguration.java`（注册 `FeatureModuleDescriptor`）
- **新增** `portimport/`（`PortfolioImportService.java`、`PortfolioImportController.java`）
- **新增** `export/`（`UnifiedExportService.java`、`UnifiedExportController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/integration/IntegrationSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/integration/...`）
- `GET /api/v1/integration/portfolios/import-template`（需认证，不再沿用老系统免鉴权白名单）
- `POST /api/v1/integration/portfolios/import`（Multipart Excel，逐行返回校验错误明细 `{ rowNo, field, reason }`；全部有效或按策略提交时调 `masterdata` 命令入库）
- `POST /api/v1/integration/exports/py`（提交 `pyExport` 异步导出任务，返回 `AsyncReceipt{ taskId, state: QUEUED }`）
- `POST /api/v1/integration/exports/itb`（提交同业组/排名/产品净值导出任务，返回 `AsyncReceipt{ taskId, state: QUEUED }`）

### 3.2 安全与开关约束
- 当 `features.integration.enabled=false` 时，上述 Bean 与路由不注册，`GET /api/v1/platform/capabilities` 不返回 `integration`。
- 上传文件限制扩展名（`.xlsx`/`.xls`）与单文件大小上限（默认 10MB）。

---

## 4. 依赖与防回归约束

- 必须通过 `ArchitectureGatesTest`（严禁 `integration` 直接依赖 `masterdata` 内部 `Repository` 或直写 `dwd_ptl_info`）。
- 导出文件 CSV 必须复用 `StreamExportWriter` 自动防公式注入。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3A-4-01 | 正常 | 上传合法组合导入 Excel | 解析通过，调用 `masterdata` 命令成功入库，返回成功行数与事件发布记录 |
| T3A-4-02 | 异常/校验 | 上传含非法日期或缺失必填列的 Excel | 返回错误码 `65001` 与精确到行号/列名的校验明细，不写入脏数据 |
| T3A-4-03 | 正常/异步 | 发起 `POST /api/v1/integration/exports/py` | 异步写入 `export_task`（`REUSLT_FILE` 映射正确）并返回 `taskId`，在下载中心可查 |
| T3A-4-04 | 边界/开关 | 以 `--features.integration.enabled=false` 启动上下文 | `integration` 路由与 Bean 未加载，`capabilities` 中无 `integration` |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- `features/integration` 全部接口、开关控制与单测通过，`ArchitectureGatesTest` 零违规。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="IntegrationSliceTest,ArchitectureGatesTest"
```