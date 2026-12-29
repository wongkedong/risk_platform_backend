# Phase 3B — TASK 3：`features/fivelevel` 切片、`/interf/risk` 签名鉴权入站与 `zgrisk` 外挂扩展点

> **所属阶段**：Phase 3B（五级分类独立切片 + 外部风险接口安全收口）
> **前置依赖**：TASK 1（`MasterDataAssetCommand`、`ExternalRiskPushExt`、`DomainEvent`）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app/src/main/java/com/jxrisk/app/features/fivelevel/` 初始化独立切片，注册 `FeatureModuleDescriptor("fivelevel", "五级分类域", "1.0.0", List.of("platform", "masterdata"), true)`，受 `features.fivelevel.enabled` 控制。
2. 实现五级分类核心能力：
   - 读写 ClickHouse `tag_five_classify`（166 列，保留历史拼写 **`FUND_SORCE`**）、批次确认快照写入 `tag_five_classify_his`（170 列，含非空 `BATCH_DATE String`）与临时表 `tag_five_classify_his_temp`（169 列）。
   - 写入/查询五级分类风险日志 `tag_five_risk_log`（排序键 `(SEC_ID, assumeNotNull(COMMENT_TIME))`，`COMMENT_TIME` 非空 `DateTime`）。
   - **字典统一切换**：使用 Phase 2 `UnifiedDictService`，不再依赖 `ptl_fiveclass_dictcod` / `ptl_fiveclass_dictlis`。
   - **严禁直写 `dwd_ast_info`**：五级分类确认后需回写资产表时，必须通过 `MasterDataAssetCommand` 调用 `masterdata` 完成。
   - **出站推送解耦**：分类确认/批量变更事务提交后发布 `EVENT_FIVELEVEL_CHANGED` 事件，由平台按需分发给已注册的 `List<ExternalRiskPushExt>`（供客户 `./ext/` 实现 `zgrisk` 推送）。
3. 在 `features/integration/riskinbound/` 实现 **`/interf/risk/**` 入站适配**：**彻底移除老系统免鉴权白名单**，强制要求请求头 `X-Api-Key` + `X-Timestamp` + `X-Signature`（HMAC-SHA256 防重放 ±5 分钟）校验。
4. 注册五级分类 `EntityDeleteGuardExt`（拦截被分类记录引用的标的删除）与 `DashboardWidgetExt`（`widgetId="fivelevel-summary"`）。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写 `zgrisk` 真实客户专属 HTTP 推送实现（仅保留 `ExternalRiskPushExt` 扩展点契约）。
- 不将 `ptl_fiveclass_dict*` 纳入 Flyway。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/`：
- **新增** `features/fivelevel/`（`FiveLevelModuleConfiguration.java`、`FiveLevelRepository.java`、`FiveLevelService.java`、`FiveLevelController.java`、`FiveLevelDeleteGuard.java`、`FiveLevelDashboardWidget.java`）
- **新增** `features/integration/riskinbound/`（`ApiSignatureVerifier.java`、`RiskInboundController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/fivelevel/FiveLevelSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约
- 五级分类（`/api/v1/fivelevel/...`）：`GET /classifications`（分页筛选）、`POST /classifications/{secId}/confirm`、`POST /classifications/batch-confirm`（确认并写 `tag_five_classify_his` + 调 `MasterDataAssetCommand`）、`GET /classifications/history`、`GET /logs`、`POST /exports`（异步导出）
- 外部入站（`/interf/risk/**`）：强制经 `ApiSignatureVerifier` 验签通过后方可进入业务处理，验签失败统一返回 HTTP 401 + `ApiResponse(code="70001")`。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3B-3-01 | 正常 | 单条/批量确认五级分类（含 `FUND_SORCE`、`BATCH_DATE`） | 正确写入 `tag_five_classify` 与 `_his`，调用 `MasterDataAssetCommand`（零直写 `dwd_ast_info`），触发 `ExternalRiskPushExt` |
| T3B-3-02 | 安全 | 无签名或签名过期的请求访问 `/interf/risk/**` | 立即被拦截返回 HTTP 401 |
| T3B-3-03 | 边界/开关 | 以 `--features.fivelevel.enabled=false` 启动 | `fivelevel` 路由、守卫与首页卡片均不加载 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="FiveLevelSliceTest,ArchitectureGatesTest"
```