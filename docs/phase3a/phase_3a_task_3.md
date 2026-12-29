# Phase 3A — TASK 3：核心主数据实体（组合/标的/基准/曲线/衍生品/牵头人）与 `MasterDataReadContract` 实现

> **所属阶段**：Phase 3A（主数据域第二部分，ClickHouse 折叠写入与只读契约全量闭环）
> **前置依赖**：TASK 1（`ClickHouseDataSource`、`ClickHouseCollapseWriter`）、TASK 2（`features/masterdata` 模块初始化）
> **定点参考老源码（仅只读核对业务校验与字段映射）**：
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/portfolioinfomgr/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/assettarget/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/basedataconfig/`

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 实现 **组合主数据（`portfolio`）**：读写 ClickHouse `dwd_ptl_info`（及只读 `tag_ptl_info`、`dwd_ptl_open_plan`），提供组合分页、详情、下拉字典、新增/修改与启停（统一走 `ClickHouseCollapseWriter`）。
2. 实现 **标的信息与赎回计划（`asset`）**：读写 ClickHouse `dwd_ast_info` 与 `dwd_ast_open_plan`（收口两者写主权），提供标的分页、详情、新增/修改、赎回计划维护。
3. 实现 **基础配置（`config`）**：MySQL 侧读写 `benchmark_scheme`、`benchmark_effective_date`、`benchmark_config`、`invest_pool_list_log`、`tm_card`、`tm_card_grp`（主键 `GRD_ID`）；CK 侧读写 `dwd_mkt_benchmark`、`dwd_mkt_benchmark_det`、`dwd_mkt_benchmark_quote`、`dwd_mkt_index`、`dwd_mkt_index_member`、`dwd_mkt_index_quote`、`dwd_mkt_rate`、`dwd_ast_risk_free_rate`、`dwd_invest_pool_list`、`dwd_ptl_group`、`dwd_ptl_group_fund`。
4. 实现 **曲线、外汇衍生品与牵头人（`market` / `leadperson`）**：CK 侧查询/维护 `dwd_mkt_curve`、`dwd_mkt_curve_quote`、`tag_foreign_derivative`（`ID` 为 `Int32`）、`lead_person_deploy`。
5. 实现 **`MasterDataReadContractImpl`**（完整实现 `risk-ext-api` 的 `MasterDataReadContract`，供下游业务域与 `integration` 消费）。
6. 所有写操作经 `DomainEventPublisher` 在事务/写入成功后发布领域事件（`MASTERDATA_PORTFOLIO_CHANGED`、`MASTERDATA_ASSET_CHANGED`、`MASTERDATA_BENCHMARK_CHANGED`、`MARKET_CURVE_CHANGED`）触发 L1 缓存失效。

### Out-of-Scope（本 Task 严禁触碰）
- **跳过 `tag_international_business` 与 `ptl_portfolio_authority`**：本期不编写这两张缺失 DDL 表对应的子接口，仅标注 `[待核实表归属]`。
- 不实现 `portbaseimport`、`pyExport`、`itbDownload`（留给 TASK 4）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/masterdata/`：
- **新增** `portfolio/`（`PortfolioRepository.java`、`PortfolioService.java`、`PortfolioController.java`）
- **新增** `asset/`（`AssetRepository.java`、`AssetRedemptionRepository.java`、`AssetService.java`、`AssetController.java`）
- **新增** `config/`（`BenchmarkRepository.java`、`BenchmarkService.java`、`BenchmarkController.java`、`CardConfigRepository.java`）
- **新增** `market/`（`CurveRepository.java`、`ForeignDerivativeRepository.java`、`MarketController.java`）
- **新增** `leadperson/`（`LeadPersonRepository.java`、`LeadPersonController.java`）
- **新增** `MasterDataReadContractImpl.java`
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/masterdata/MasterDataCoreEntitiesTest.java`

---

## 3. 详细技术规格

### 3.1 ClickHouse 高危表写入强约束（严禁违反）
- 全部 CK 写入必须显式注入 `@Qualifier("clickHouseDataSource")` + `ClickHouseCollapseWriter`，禁止隐式依赖主 MySQL 数据源。
- **`dwd_ptl_info`**：`AGENCY`、`SALEAREA`、`ASSIST_MANAGERS` 必须以 `String[]` 数组绑定；同时保留 `CON_BENCHMARK_DOWN` 与 `CONBENCHMARK_DOWN`、历史拼写 `CALEDAR_TYPE` / `SPV_IN_RATEGY`；19 个非 `Nullable` 无默认列写入前必须校验或补安全默认值。
- **`dwd_ast_info`**：保留历史拼写 `OUPON_SPECIES`、`STOCT_INVEST_NATURE`、`CHENG_TOU_ELVEL`、`CHENG_TOU_FALG`；补齐非空列默认值（`COL_RATE=0`、`REPO_INITIAL_DATE`/`REPO_DUE_DATE=1970-01-01`）。
- **`dwd_ptl_group_fund`**：写入前必须校验/补全 16 个非空无默认列（含 `VALID_DATE`、`SYNC_DATE`、`FIRST_ACCESS_DATE`、`CATEGORY_LIST` 等）。
- **`dwd_ast_risk_free_rate`**：排序键为 **`SEC_NQ`**（非 `SEC_NO`）。
- **`dwd_mkt_benchmark_det`**：排序键为 `SEC_NO`。
- **`tag_foreign_derivative`**：`ID` 按 **`Int32`** 处理。
- **`dwd_mkt_curve_quote` / `dwd_mkt_benchmark_quote` / `dwd_mkt_index_quote`**：均带月分区 `toYYYYMM(VALID_DATE)`。

### 3.2 REST API 契约（`/api/v1/md/...`）
- 组合：`GET /portfolios`、`GET /portfolios/{portId}`、`POST /portfolios`、`PUT /portfolios/{portId}`、`GET /portfolios/options`（下拉）
- 标的与赎回：`GET /assets`、`GET /assets/{secId}`、`POST /assets`、`PUT /assets/{secId}`、`GET /assets/{secId}/redemptions`、`POST /assets/{secId}/redemptions`
- 基准与曲线：`GET /benchmarks/schemes`、`POST /benchmarks/schemes`、`PUT /benchmarks/schemes/{seqno}`、`GET /curves`、`GET /curves/{curveId}/quotes`
- 衍生品与牵头人：`GET /foreign-derivatives`、`GET /lead-persons`、`POST /lead-persons`

---

## 4. 依赖与防回归约束

- 删除组合或标的必须经过 `EntityDeleteGuardExt` 校验；所有 `masterdata` 对外暴露的只读能力统一收口在 `MasterDataReadContractImpl`。
- 禁止使用 `double`/`float` 处理金额、权重、利率、收益率，一律使用 `BigDecimal`。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3A-3-01 | 正常/CK | 写入含 `Array(String)`（`AGENCY`）与缺失非空列的 `dwd_ptl_info` 与 `dwd_ast_info` | `ClickHouseCollapseWriter` 正常折叠写入，不报类型错或非空错 |
| T3A-3-02 | 正常/MySQL | 新增 `benchmark_scheme` 与 `tm_card_grp`（`GRD_ID`） | 正常落库并触发 `MASTERDATA_BENCHMARK_CHANGED` 缓存 L1 失效 |
| T3A-3-03 | 正常/契约 | 通过 `MasterDataReadContract` 查询组合、标的、分类树、标签与基准 | 全部返回标准不可变 DTO，零实体/Mapper 泄漏 |
| T3A-3-04 | 边界 | 验证 `dwd_ast_risk_free_rate`（`SEC_NQ`）与 `tag_foreign_derivative`（`ID Int32`）读写 | 列名与类型完全匹配真实 CK 表结构 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 全部主数据子域 API、CK 折叠写入适配及 `MasterDataReadContractImpl` 单测/集成测试全绿。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="MasterDataCoreEntitiesTest,ArchitectureGatesTest"
```