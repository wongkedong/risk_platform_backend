# Phase 1 — TASK 5：`./ext` 客户外挂冒烟、金融精度自动化对账工具与垂直回归

> **所属阶段**：Phase 1 收口验收（验证客户定制外挂机制 + 建立金融精度对账基线）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成并通过测试

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 实现 **`tools/ext-smoke-sample`**（客户专属外挂包样板，打为独立 `cust-smoke.jar`）：仅 `provided` 依赖 `risk-ext-api`，通过 `AutoConfiguration.imports` 注册自定义 `FeatureModuleDescriptor`、覆写 `DashboardWidgetExt` 并挂载 1 个客户专属接口 `GET /api/v1/ext/smoke/ping`；验证主程序 `risk-app.jar` 在 `-Dloader.path=./ext` 下零改主干即可加载该外挂包。
2. 实现 **`tools/reconciliation-tool`**（自动化金融精度对账 CLI 工具）：
   - 输入：`manifest.json` + 旧/新结果数据（JSON/CSV）+ 字段 Schema 定义。
   - 规范化：区分 `null`/`""`/缺失键、`BigDecimal` 十进制解析、`-0.0` 归零、`NaN`/`Infinity` 阻断检测、日期 ISO（`Asia/Shanghai`）归一、按 `keyColumns` 集合对齐。
   - 容差比对：按 `AMOUNT`（`0.01`）、`NAV`（`0.0001`）、`RATE`/`RATIO`（`1e-8`）、`RISK_METRIC`（`1e-4`~`1e-6`）、`COUNT`（`0`）执行 `abs <= absTol || rel <= relTol` 判定。
   - 差异分级：`BLOCKER`（退出码 `2`）、`KNOWN_LEGACY_BUG_FIX`（需在批准清单内）、`ACCEPTABLE_PRECISION_TAIL`（尾差占比 ≤ `0.1%` 且不触碰红线字段），输出 `report.json` 与 `report.md`。
3. 编写 **Phase 1 端到端垂直冒烟回归套件**（串联样本 A/B/C/D 的 Mock/容器化夹具 + 对账工具验收），完成 Phase 1 准出验证。

### Out-of-Scope（本 Task 严禁触碰）
- 不连接真实生产库或生产 `fin` 节点跑对账（全部使用隔离测试夹具与 WireMock/Testcontainers）。
- 不开发对账工具的 Web UI 页面（仅 CLI + JSON/Markdown 报告）。

---

## 2. 涉及文件清单

- **新增** `tools/ext-smoke-sample/pom.xml`（独立工程，不打入 `risk-app.jar`）
- **新增** `tools/ext-smoke-sample/src/main/java/com/cust/smoke/`（`SmokeExtAutoConfiguration.java`、`SmokePingController.java`）
- **新增** `tools/ext-smoke-sample/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
- **新增** `tools/reconciliation-tool/pom.xml`（纯 Java 17 CLI，使用 `BigDecimal` 与 Jackson）
- **新增** `tools/reconciliation-tool/src/main/java/com/jxrisk/recon/`（`ReconCliMain.java`、`ManifestModel.java`、`ToleranceProfile.java`、`DataNormalizer.java`、`DiffEngine.java`、`ReportWriter.java`）
- **新增** `tools/reconciliation-tool/src/test/java/com/jxrisk/recon/DiffEngineTest.java`
- **新增** `tools/reconciliation-tool/fixtures/`（样本 A/B/C/D 的黄金夹具 `manifest.json`、旧/新样本 JSON 与 Schema）
- **新增** `risk-app/src/test/java/com/jxrisk/app/Phase1VerticalSmokeTest.java`

---

## 3. 详细技术规格

### 3.1 `./ext` 外挂包加载验证规范
- `ext-smoke-sample` 编译产物 `cust-smoke.jar` 放入临时目录 `./ext/`。
- 启动命令：`java -Dloader.path=./ext -jar risk-app/target/risk-app-*.jar --app.role=all --jxdatamid.infra.mode=light`。
- 启动后必须同时满足：① `GET /api/v1/platform/capabilities` 返回列表中自动多出 `moduleId = "cust-smoke"`；② `GET /api/v1/ext/smoke/ping` 返回 `ApiResponse` `code="0"`；③ 移除 `./ext/cust-smoke.jar` 重启后，主程序零报错正常启动。

### 3.2 对账工具核心算法与退出码规范
- **严禁使用 `double`/`float` 比较金融数值**：全部文本直接解析为 `BigDecimal`；检测到 `NaN`/`Infinity` 立即标记 `BLOCKER`。
- **结构优先**：先校验列集合、类型兼容性（禁止高精度降级为低精度）、主键唯一性与行数，任一失败直接 `BLOCKER`。
- **两层对账支持**：支持对样本 C（`PRM_ST_0004_FXYZ_API`）的“原始返回层（元/小数比率）”与“展示换算层（亿元/百分比）”分别配置独立 case。
- **退出码契约**：`0`（全通过）、`1`（存在允许范围内的 WARN 尾差）、`2`（存在 `BLOCKER` 或未批准的 Known Fix / 超阈值尾差）、`3`（配置或输入文件错误）。

---

## 4. 依赖与防回归约束

- `ext-smoke-sample` 与 `reconciliation-tool` 不得反向污染 `risk-app.jar` 的打包体积与依赖树。
- 本 Task 完成后，全仓库 `mvn clean verify` 必须 100% 通过，作为 Phase 1 冻结基线标签 `phase1-core-baseline` 的验收依据。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T5-01 | 正常/外挂 | 带 `-Dloader.path=./ext` 启动 `risk-app.jar` 并请求 `/capabilities` 与 `/ext/smoke/ping` | 外挂模块自动注册且专属接口返回 `code="0"`；移除外挂包重启无报错 |
| T5-02 | 正常/对账 | 使用 `reconciliation-tool` 对样本 A/B/C/D 正常夹具执行比对 | 输出 `report.json` 与 `report.md`，`BLOCKER=0`，退出码 `0` |
| T5-03 | 异常/精度 | 注入 `AMOUNT` 偏差 `0.02`、`NAV` 偏差 `0.0005`、`null` vs `0`、`NaN` 四个异常用例 | 全部精准判定为 `BLOCKER`，退出码 `2` |
| T5-04 | 边界/分级 | 注入 1 条已登记 `KNOWN_LEGACY_BUG_FIX` 差异与 1 条容差内尾差（≤0.1%） | `BLOCKER=0`，报告分别归类为 `KNOWN_LEGACY_BUG_FIX` 与 `ACCEPTABLE_PRECISION_TAIL` |
| T5-05 | 正常/回归 | 执行 `Phase1VerticalSmokeTest`（串联 ETL → SQL 模型 → `fin` 查询/压测 → 缓存失效） | 全链路端到端断言通过 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- `./ext` 外挂加载验证通过、对账工具 CLI 单测与退出码契约全绿、Phase 1 端到端垂直冒烟与全仓库架构门禁 100% 通过。

### 可执行验收命令
```bash
# 1. 全仓库构建、单测、垂直冒烟与架构门禁验收
mvn clean verify

# 2. 构建客户外挂样板并验证 ./ext 外挂加载
mvn -f tools/ext-smoke-sample/pom.xml clean package
mkdir -p ./ext && cp tools/ext-smoke-sample/target/cust-smoke-*.jar ./ext/
java -Dloader.path=./ext -jar risk-app/target/risk-app-*.jar --app.role=all --server.port=18080 &
curl -s http://localhost:18080/api/v1/ext/smoke/ping

# 3. 构建并运行自动化对账工具验证黄金夹具
mvn -f tools/reconciliation-tool/pom.xml clean package
java -jar tools/reconciliation-tool/target/reconciliation-tool-*.jar \
  --manifest tools/reconciliation-tool/fixtures/manifest.json \
  --output-dir target/recon-report
```