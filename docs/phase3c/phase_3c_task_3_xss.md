# Phase 3C — TASK 3：组合报告引擎（`ptlreport`）、XSS 净化与首页卡片

> **所属阶段**：Phase 3C（报告、面板、模板、评论、异步导出与首页卡片）
> **前置依赖**：TASK 1（`features/performance` 切片与增量 DDL 就绪）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `features/performance/report/` 实现 `ptlreport` 核心管理能力（MySQL 主库）：
   - **报告面板与历史快照**：CRUD `ptl_panel_info`（16 列）与 `ptl_report_his_info`（10 列）；
   - **卡片、评论与表格列配置**：CRUD `ptl_card_info`（18 列）、`ptl_card_comment_info`（11 列）、`ptl_current_card_form_cols`（9 列）；
   - **模板与收藏**：CRUD `tm_custom_template`（10 列）、`tm_chart_panel_collect`（13 列）、`ptl_kind_conf_info`（9 列）；
   - **合规信息只读**：显式绑定 ClickHouse 只读查询 `ptl_report_his_compliance_info`。
2. **报告 HTML XSS 服务端白名单净化**：对写入 `ptl_panel_info.CONTENT` 与 `ptl_report_his_info.CONTENT` 的 `longtext` HTML 实施白名单过滤（剥离 `<script>`、`<iframe>`、`on*` 事件属性、`javascript:` 协议），严禁原样落库或原样透出未净化脚本。
3. **统一异步导出**：接入 `platform/export/StreamExportWriter` 与 `export_task`（保留 `REUSLT_FILE`），支持组合绩效/归因/报告明细异步导出并在全局下载中心查看。
4. **注册 `DashboardWidgetExt`**：贡献绩效概览首页卡片（`widgetId="performance-summary"`，`order=20`），随 `features.performance.enabled` 自动显隐。

### Out-of-Scope（本 Task 严禁触碰）
- 不实现老 `ptlreport` 的复杂拖拽排版画布后端协议。
- 不直接写 `dwd_ptl_info` 或 `cjc_class_report_map`（分类报表映射只读）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/performance/`：
- **新增** `report/`（`HtmlSanitizer.java`、`ReportPanelRepository.java`、`ReportHistoryRepository.java`、`ReportCardRepository.java`、`ReportTemplateRepository.java`、`ReportService.java`、`ReportController.java`）
- **新增** `guard/PerformanceDashboardWidget.java`（实现 `DashboardWidgetExt`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/performance/PortfolioReportSliceTest.java`

---

## 3. 详细技术规格

### 3.1 REST API 契约（`/api/v1/performance/reports/...`）
- 面板与历史报告：`GET/POST /panels`、`PUT/DELETE /panels/{panelId}`、`GET/POST /histories`、`GET /histories/{hisId}/compliance`
- 卡片与评论：`GET/POST /cards`、`GET/POST /cards/{cardId}/comments`
- 模板与收藏：`GET/POST /templates`、`GET/POST/DELETE /collections`
- 异步导出：`POST /exports`（返回 `AsyncReceipt`）

### 3.2 安全与审计约束
- 所有创建/更新/收藏/评论操作人强制取自 `CurrentUserContext`，禁止信任前端传入的用户字段。
- 变更面板/报告事务提交后发布 `EVENT_REPORT_CHANGED` 触发 L1 缓存失效。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3C-3-01 | 安全/XSS | 保存含 `<script>alert(1)</script><img src=x onerror=alert(2)><p>正常报告</p>` 的报告内容 | 危险标签与事件属性被彻底剥离，安全段落 `<p>正常报告</p>` 保留 |
| T3C-3-02 | 正常 | 创建面板、保存历史报告快照、添加评论与收藏 | 全部正常落库 MySQL，查询与删除守卫联动正常 |
| T3C-3-03 | 正常/异步 | 发起 `POST /api/v1/performance/reports/exports` | 写入 `export_task` 返回 `taskId`，在下载中心可查 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="PortfolioReportSliceTest,ArchitectureGatesTest"
```