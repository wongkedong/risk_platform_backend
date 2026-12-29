# Phase 2 — TASK 2：公共平台服务（机构/字典/平台日/偏好/下载中心）与中台管理端接口

> **所属阶段**：Phase 2（后端公共能力与中台管理 API 补齐）
> **前置依赖**：TASK 1（认证与 RBAC 已就绪）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **机构树服务**：读取 `sys_organ`（`EFFECTFLAG='E'`），提供 `GET /api/v1/platform/orgs/tree` 供前端机构选择器使用（接入统一缓存）。
2. **三轨统一字典门面**：提供 `GET /api/v1/platform/dicts/{source}/{code}` 与批量查询 `POST /api/v1/platform/dicts/batch`，按 `source = upms|sys|jxu` 分别兼容读取 `tm_sttc_datadict`、`sys_datadict_list`、`jxu_datadict_list`，统一输出 `{ code, label, orderNo, defaultValue }` 并接入八段式缓存（TTL 30min）。
3. **双表平台日服务**：提供 `GET /api/v1/platform/biz-date` 与 `POST /api/v1/platform/biz-date/advance`（需管理员权限），在单事务内同步更新 `sys_date` 与 `jxu_sys_date`，提交后发布 `PLATFORM/DATE_ADVANCED` 事件触发 `CacheInvalidationService` 自增全局 `cache_epoch`（L3）。
4. **用户偏好与下载中心**：
   - 表格列排序：`GET/PUT /api/v1/platform/preferences/table-sort/{tableId}`（读写 `sys_table_sort`，用户 ID 强制取自 `CurrentUserContext`）。
   - 查询条件保存：`GET/PUT /api/v1/platform/preferences/search-condition/{formId}`（读写 `li_user_search_condition`）。
   - 下载中心：`GET /api/v1/platform/downloads`（分页聚合当前用户的 `export_task` 与 `user_download_task` 记录，保留 `REUSLT_FILE` 映射）、`POST /api/v1/platform/downloads/{taskId}/cancel`。
5. **中台只读/运维管理端点（供 TASK 4 `datamid-admin` 直连）**：
   - 数据源：`GET /api/v1/admin/datasources`、`POST /api/v1/admin/datasources/{id}/test`（脱敏不返回 `db_pass_code`）。
   - 模型：`GET /api/v1/admin/models`（分页查询 `jxd_datamodel_single` 与 `jxd_datamodel_dubbo`）、`GET /api/v1/admin/models/{modelCode}`（含字段与参数定义，试跑复用 Phase 1 `POST /api/v1/platform/models/{modelCode}/query`）。
   - ETL 插件与任务：`GET /api/v1/admin/plugins`（列出已加载内置与 `./plugins` 插件元信息及冲突诊断）、`POST /api/v1/admin/etl/{pluginId}/trigger`、`GET /api/v1/admin/etl/logs`（查 `adpt_interfacelog` / `jx_acl_task`）。
   - 缓存审计：`GET /api/v1/admin/cache/invalidation-logs`（分页查 `jx_acl_cache_invalidation_log`）、`POST /api/v1/admin/cache/evict`（受控按命名空间手动清理）。

### Out-of-Scope（本 Task 严禁触碰）
- 不实现数据源/模型的完整新建与复杂拖拽编辑 CRUD（Phase 2 聚焦只读列表、连通测试、试跑与运维监控）。
- 不实现老 `dataportal` 的自助取数（`cjc_zzqs`）与血缘图谱（`jxd_bld_ts`）接口。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/org/`（`OrgRepository.java`、`OrgService.java`、`OrgController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/dict/`（`UnifiedDictRepository.java`、`UnifiedDictService.java`、`DictController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/bizdate/`（`BizDateRepository.java`、`BizDateService.java`、`BizDateController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/preference/`（`PreferenceRepository.java`、`PreferenceController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/download/`（`DownloadCenterRepository.java`、`DownloadCenterController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/datamid/api/DatamidAdminController.java`（数据源/模型/插件/ETL/缓存审计管理端点）
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/PlatformServicesTest.java`

---

## 3. 详细技术规格

### 3.1 统一字典与缓存约定
- 缓存 Key 严格走 Phase 1 `CacheKeyBuilder`：`v1:{tenantId}:platform:dict:{source}:latest:{code}:{digest}`。
- `upms` 查 `tm_sttc_datadict WHERE CLSNO = ? AND TM_FLAG = 'E' AND EFFECTFLAG = 'E' ORDER BY ORDERNO`；`sys` 查 `sys_datadict_list WHERE DICT_CODE = ? ORDER BY ORDER_NO`；`jxu` 查 `jxu_datadict_list WHERE DICT_CODE = ? ORDER BY ORDER_NO`。

### 3.2 平台日推进与缓存联动
- `advanceBizDate(LocalDate targetDate)` 必须在 `@Transactional` 内同步更新 `sys_date`（`SYSTEM_CODE='ALL'`）与 `jxu_sys_date`；在事务提交后（`TransactionSynchronization.afterCommit`）调用 `CacheInvalidationService.incrementGlobalEpoch("PLATFORM_DATE_ADVANCED")`，确保事务回滚时不误清缓存。

### 3.3 中台管理接口安全与脱敏
- 所有 `/api/v1/admin/**` 端点必须标注管理员权限校验（如 `@PreAuthorize("hasAuthority('datamid:admin:view')")` 或超级管理员放行）。
- 数据源列表接口严禁返回 `db_pass_code` 字段，仅返回 `hasPassword: boolean`。

---

## 4. 依赖与防回归约束

- 严禁修改 `cebrisk_2.sql` 既有表结构；读写 `export_task` 必须锚定真实列名 `REUSLT_FILE`。
- 必须保持 `ArchitectureGatesTest` 全部通过。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-2-01 | 正常 | 批量查询 `upms`/`sys`/`jxu` 三种来源的字典并二次请求 | 首次查库返回统一结构，二次请求命中缓存 |
| T2-2-02 | 正常/事务 | 管理员推进平台日 | `sys_date` 与 `jxu_sys_date` 同步更新，全局 `cache_epoch` 自增 1 并记录审计日志 |
| T2-2-03 | 安全/隔离 | 用户 A 保存 `sys_table_sort` 后，用户 B 查询同一 `tableId` | 用户 B 仅看到自身配置，无法越权读取或覆盖用户 A 的偏好 |
| T2-2-04 | 正常/脱敏 | 请求 `GET /api/v1/admin/datasources` 与 `GET /api/v1/admin/plugins` | 返回数据源列表（不含密码明文/密文）及 Phase 1 已注册插件元信息 |
| T2-2-05 | 正常 | 请求 `GET /api/v1/platform/downloads` | 正确聚合返回当前用户的异步导出与下载任务分页列表 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 全部公共平台服务与中台只读管理端点单测/集成测试全绿，所有响应符合 `ApiResponse<T>` 规范。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="PlatformServicesTest,*Admin*,ArchitectureGatesTest"
```