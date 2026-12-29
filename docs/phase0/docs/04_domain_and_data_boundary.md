# TASK-0.4：业务域划分、库表归属与缓存失效规范

> 执行阶段：Phase 0（只读静态分析，未修改任何老系统源码/配置/脚本，未生成实现代码）
> 前置输入：`docs/phase0/01_audit_and_decommission.md`、`docs/phase0/02_jxdatamid_spi_contract.md`、`docs/phase0/03_acl_fin_ycbatch_contract.md`
> 扫描范围：`service-limitmanage/fxjx_parent/limit_manage/**`（`api/` 全部 43 个子目录、611 个 Java 文件；`config/`、`feign/`、`constants/`、`web/`；`resources/hazelcast.yaml`、`ehcache*.xml`、`application*.yml`）、`service-limitmanage/fxjx_parent/fxjx_base/**`（1008 个 Java 文件，其中 `list/common/base/entity` 564 个实体、`list/common/base/dao` 357 个 Mapper、`dao/sqlmap` 360 个 XML，另 `batch/risktrialrds`、`framework/**`）、`service-limitmanage/fxjx_batch/**`（175 个 Java 文件、43 个 XML）、`service-limitmanage/fxjx_parent/fxjx_common/**`、`jxdatamid/**`、`adapter/**`、`fin_indicators/**`（258 个 notebook、configs、apis、tools）；前端 `ycweb/src/services/api.js` 与相关页面用作调用热度与写入口的佐证。
> 证据口径：本文所有数量、模块、表名、依赖关系均来自工作区真实文件静态扫描（方法见附录 D）；不写实现代码，仅输出边界、契约与验收标准；无法从工作区确认的点统一标注 `[待人工补充：...]`。
> 扫描统计口径：43 个 `api/` 子目录（审计文档正文“42 个子目录”为笔误，实测 43 个，本文零遗漏列出）；“文件数/控制器数/Mapper 数”来自目录实测；表级写入/读取来自解析全部 3999 条 MyBatis XML 语句（`insert/update/delete/replace` 只记目标表）+ Java 侧 `JxCkService` 直写字面量表名 + `volatile`/注解 SQL 不计；“活跃模块”= 有控制器/服务被非测试代码使用或仍被前端/后端调用的模块（`msgnotification`、`roundrobin` 判为非活跃）。

---

## 1. 平台通用底座与 5 大业务域最终定版

### 1.1 六大目标域边界定义

| 目标域 | 定位 | 拥有的核心能力/数据主权 | 允许依赖方向 | 禁止依赖 |
|---|---|---|---|---|
| `risk-platform-base`（通用底座） | 无业务语义的技术与公共能力层 | 通用工具/导出工具、登录与会话、验证码、系统机构、用户表格个性化、页签卡片视图管理、用户偏好/查询条件、通用缓存/认证/字典 SPI、任务与导出基础设施 | 只能依赖自身与基础设施（DB/CK/缓存/中间件） | 禁止 import 任一业务域的 Service/DAO/Entity/DTO；业务字段字典通过 SPI/ReadContract 注入 |
| `domain-masterdata`（主数据域） | 资产/组合/分类/基准/曲线等主数据与配置的单一事实来源（SSOT） | `dwd_ptl_info`、`dwd_ast_info`、`cjc_class_*`、`cjc_label_info`、`dwd_mkt_benchmark*`、`dwd_mkt_index*`、`dwd_mkt_rate`、基准/投资池/机构分组/卡片配置、标签体系、产品导入 | 可依赖 `risk-platform-base` 的公共能力与只读契约 | 禁止反向依赖监控/业绩/压测/集成域；禁止直连其他域 Mapper；禁止跨域联表写 |
| `domain-monitoring`（风险监控域） | 监管指标、组合监控点、规则、预警、三单、五级分类、风险监控日志、监控报表与参数 SQL 配置 | `li_isup_*`（查询/配置侧）、`li_portfolio_*`、`li_rule_*`、`li_individ_*`、`tag_risk_*`、`tag_three_*`、`tag_five_*`、`tag_val_pt_detail`、`stt_scene`/`li_specific_asset_type` 等配置与结果读模型；不拥有每日计算结果表（由 `fin`/`fxjx_batch` 写入） | 可依赖 `risk-platform-base`；对主数据仅通过 `MasterDataReadContract` 或 `jxdatamid` 单元模型读取；可消费 `fxjx_batch`/`fin` 事件 | 禁止直接 import 主数据/业绩/压测域的 Mapper/DAO/Entity；禁止直写 `li_isup_point_val`/`li_isup_log` 等批处理结果表（除已明确 owner 的配置表） |
| `domain-performance`（业绩与组合分析域） | 组合报告、指标模板、胜率/周期配置、收益分解方法、同业竞争组/用户规模配置 | `cfg_*`、`ptl_report_his_info`、`ptl_card_comment_info`、`sys_users_ext`、`competition_group` 规则、`ptl_win_rate_*`、`user_scale_config` 及组合报告读模型 | 可依赖 `risk-platform-base`；对主数据只读契约；对监控/压力测试只读契约或事件 | 禁止直连主数据 Mapper/表写入；禁止依赖压测域 Service/线程池；禁止与监控域共享写表 |
| `domain-stresstest`（压力测试域） | 压力测试配置、情景/模板/参数/流动性系数、输出指标、压测报告、风险因子试算/敏感度分析、压测异步执行状态 | `st_*` 全部配置表、`tag_st_*` 读模型、`riskfactorcalc` 的试算导出参数；旧 `stt_*`/`tag_zjxhjx*` 仅迁移期只读兼容 | 可依赖 `risk-platform-base`；通过主数据/监控/业绩只读契约取数；通过 `jxdatamid-acl` 调 `fin`/`fxjx_batch` | 禁止 import 其他域 Controller（如 `FiveLevelController`）或 Mapper；禁止直写主数据表；禁止绕开 ACL 直连 Python |
| `domain-integration`（集成域） | 对外接口防腐适配、数据导入导出、下载中心、异步任务进度、消息通知适配 | `user_download_task`、导出任务元数据、外部接口（`/interf/risk`、zgrisk 推送、`/PyExport`、`/modelItbDownload`、导入模板）适配层；不拥有业务表写主权，只做编排/转换 | 可依赖 `risk-platform-base`；通过各业务域 Command/ReadContract/事件协作；通过 `jxdatamid-acl` 调 `fin` | 禁止承载业务规则与直写业务域表；禁止跨域联表；禁止直接 import 业务域 Mapper/Entity |

> 说明：`domain-integration` 在五业务域中定位为“外围适配 + 统一出入口”，不是“新的大泥球”：所有转换逻辑经 ACL 契约，业务主数据写入必须回到源域命令接口（例如 `portbaseimport` 调用主数据导入命令，不直写 `dwd_ptl_info`）。

### 1.2 `limit_manage` 全量 43 模块归域总表（零遗漏）

| # | 模块 | 文件数 | Controller 数 | Mapper 类数 | 归域 | 迁移批次 | 职责/实测依据 |
|---|---|---|---|---|---|---|---|
| 1 | `basic` | 23 | 1 | 2 | `risk-platform-base` | B1 | 登录/验证码/改密/用户列表/登录日志、卡片与面板 CRUD/订阅、首页与权限校验；需去除对 classinfo/ptlreport 的 import |
| 2 | `common` | 3 | 0 | 0 | `risk-platform-base` | B1 | 工具类（ExcelCellValueFunction/ExportUtil/ZipFileUtil），无 Controller；被 7~22 个外部类引用 |
| 3 | `panoramicview` | 4 | 1 | 1 | `risk-platform-base` | B1 | 全景视图用户偏好 /panoramicview/preferencelists |
| 4 | `searchcondition` | 4 | 1 | 0 | `risk-platform-base` | B1 | 用户查询条件记录保存/查询 /searchCondition/* |
| 5 | `systablesort` | 4 | 1 | 1 | `risk-platform-base` | B1 | 表格列展示/排序个性化（保存/重置/分页） |
| 6 | `systemorgan` | 4 | 1 | 1 | `risk-platform-base` | B1 | 机构管理 /sysOrgan/SysOrgan 增删改查分页 |
| 7 | `viewsetting` | 14 | 1 | 1 | `risk-platform-base` | B1 | 页签-卡片-视图树配置 /pageTabCardTreeManage/* 查询/发布/删除 |
| 8 | `assettarget` | 12 | 1 | 1 | `domain-masterdata` | B2 | 标的基础信息查询/维护/批量导出（/assettarget/AssetTarget） |
| 9 | `assettargetredemption` | 5 | 1 | 1 | `domain-masterdata` | B2 | 标的赎回/兑付计划（exportTemplate/insertpaln） |
| 10 | `basedataconfig` | 72 | 7 | 9 | `domain-masterdata` | B2 | 基准分类/方案/生效日、自定义指数/利率、投资池、机构分组、卡片配置（7 Controller/72 文件） |
| 11 | `classinfo` | 35 | 2 | 1 | `domain-masterdata` | B2 | 分类信息、资产维度规则、数据模型/标签分类、表字段映射、组合树/数据权限（2 Controller） |
| 12 | `curvemkt` | 6 | 1 | 1 | `domain-masterdata` | B2 | 收益率曲线/市场数据配置与查询（/curvemkt） |
| 13 | `foreignderivative` | 10 | 2 | 2 | `domain-masterdata` | B2 | 外汇及衍生品、国际业务信息管理（查询/导入/导出） |
| 14 | `labelsystem` | 12 | 1 | 1 | `domain-masterdata` | B2 | 标签体系：标签组/标签增删改查、批量加标、属性/标签云查询（/labelSystem） |
| 15 | `leadperson` | 4 | 1 | 1 | `domain-masterdata` | B2 | 牵头人员信息维护与人员查询（/leadPersonInfo） |
| 16 | `portfolioinfomgr` | 10 | 1 | 1 | `domain-masterdata` | B2 | 组合（产品）主数据分页/增改/下拉字典、CK 读写（/portfolioInfo/DwdPortMgr） |
| 17 | `fivelevel` | 18 | 2 | 2 | `domain-monitoring` | B3 | 五级分类管理（评级/确认/批量/导出/模板/回传）与 /interf/risk 对外接口（对外接口下沉集成适配层） |
| 18 | `portfolioindicator` | 13 | 1 | 1 | `domain-monitoring` | B3 | 监管组合关联指标/监控点/产品包（/portfolioindicator/RskSupervisionPortfPoint） |
| 19 | `riskmonitorlog` | 3 | 1 | 1 | `domain-monitoring` | B3 | 风险监控日志管理：初始化下拉、查询详情/回溯、增改删（/riskmonitorlog/info） |
| 20 | `rskSpecificAssetType` | 5 | 1 | 1 | `domain-monitoring` | B3 | 特定资产类型维护（/rskSpecificAssetType/RskSpecificAssetType） |
| 21 | `rskportautorelatepoint` | 9 | 1 | 1 | `domain-monitoring` | B3 | 组合自动关联监控点与规则维护（/rskportautorelatepoint/*） |
| 22 | `rsksupervisionindicatorparam` | 14 | 1 | 1 | `domain-monitoring` | B3 | 监管指标参数配置、固定值重算/插入（/rsksupervisionindicatorparam/*） |
| 23 | `rsksupervisionoverview` | 7 | 1 | 1 | `domain-monitoring` | B3 | 监管概览（概览/明细/维度/风险偏好/反馈，读 CK；写 li_isup_point_val 需收口） |
| 24 | `rsksupervisionrectification` | 6 | 1 | 1 | `domain-monitoring` | B3 | 监管整改跟踪（整改主记录/明细维护、导入导出） |
| 25 | `rsksupervisionriskanalyze` | 6 | 1 | 1 | `domain-monitoring` | B3 | 监管风险分析（分页/按分类指标风险组查询/修正记录） |
| 26 | `superviseindicator` | 10 | 1 | 1 | `domain-monitoring` | B3 | 监管指标管理：增删改查、分页、产品包筛选、异步批处理（/superVisionIndicator/*） |
| 27 | `supervisionindividuation` | 9 | 1 | 1 | `domain-monitoring` | B3 | 监管个性化配置（特殊条件/个性化监控条件） |
| 28 | `threelist` | 14 | 3 | 4 | `domain-monitoring` | B3 | 三单管理：明细/汇总/计数（3 Controller，风险日志与导出） |
| 29 | `visualconfig` | 7 | 1 | 0 | `domain-monitoring` | B3 | 参数可视化配置（SQL 配置/调试/保存）；实测写 li_isup_indicator_para 故归监控域，归底座前须剥离写入 |
| 30 | `competitiongroup` | 9 | 1 | 1 | `domain-performance` | B3 | 同业竞争组规则创建/编辑/反显、产品查询、字典（/competitiongroup/competitionGroup） |
| 31 | `incomeDecompose` | 4 | 1 | 1 | `domain-performance` | B3 | 收益分解方法字典查询（/incomeDecompose/getMethods，轻量只读） |
| 32 | `ptlreport` | 8 | 1 | 1 | `domain-performance` | B3 | 组合报告与指标模板：模板查询/保存/删除/复制、监控指标、历史报告（/portfolioInfo/PtlReport） |
| 33 | `ptlwinrateanalysis` | 4 | 1 | 1 | `domain-performance` | B3 | 产品胜率/周期配置（/winRateAnalysis：读取/保存/更新） |
| 34 | `userscaleconfig` | 6 | 1 | 1 | `domain-performance` | B3 | 用户规模类型配置（/userscaleconfig/UserScaleConfig 查询/修改） |
| 35 | `riskfactorcalc` | 9 | 1 | 0 | `domain-stresstest` | B4 | 风险因子试算导出（/riskfactorcalc/riskFactorCalcExport，压力测试Tab 敏感度分析，调 getPyResult） |
| 36 | `stresstestconf` | 159 | 12 | 9 | `domain-stresstest` | B4 | 新压力测试配置域（159 文件/12 Controller）：自定义标签、输出指标、参数、资产分类、流动性系数、情景模板/配置、报告、执行、变量模板 |
| 37 | `stresstestmanage` | 28 | 3 | 3 | `domain-stresstest` | B4 | 旧版压测（CfaStressreport001/CfaStressSetting001/CrdRisksExecute001）：冻结写入、只读兼容、批次 4 下线归档 |
| 38 | `itbDownload` | 5 | 1 | 0 | `domain-integration` | B2 | 同业组/全市场/同业排名数据下载（modelItbDownload 3 端点，写 user_download_task） |
| 39 | `portbaseimport` | 5 | 1 | 1 | `domain-integration` | B2 | 产品基本信息模板下载/上传解析/导入（/portbaseimport/*，最终落库走主数据命令） |
| 40 | `pyExport` | 15 | 1 | 1 | `domain-integration` | B2 | Python 指标数据导出 Excel（PyExport 5 个导出端点，getPyResult/统一导出中心） |
| 41 | `websocket` | 4 | 1 | 1 | `domain-integration` | B2 | 名为 websocket 实为 REST 下载任务进度查询（userDownloadTask，合并至下载中心） |
| 42 | `msgnotification` | 6 | 1 | 1 | `不迁移（无入口下线候选）` | — | 消息通知 8 接口/3 表，ycweb/dataportal 零引用、仅权限种子登记；人工确认后下线删除 |
| 43 | `roundrobin` | 6 | 0 | 0 | `不迁移（死代码删除）` | — | 6 文件中 4 个 Ignite* 整文件注释、1 个 bak 全注释、主类无调用方；POM 无 Ignite 依赖；批次 1 直接删除 |

**归域统计**：`risk-platform-base` 7 个活跃模块；`domain-masterdata` 9 个；`domain-monitoring` 13 个；`domain-performance` 5 个；`domain-stresstest` 3 个；`domain-integration` 4 个；不迁移（非活跃/下线候选）2 个（`msgnotification`、`roundrobin`）；合计 43 个，零遗漏。

**归域边界说明（有争议点的判定依据）**：

- `visualconfig`：接口为“参数可视化 SQL 配置/SQL 调试”（`visualConfig/getConfigSql`、`testConfigApi`、`saveConfigApi`），但实测 `VisualConfigService` 直接注入 `LiIsupIndicatorParaMapper` 并写 `li_isup_indicator_para`（`api/visualconfig/service/VisualConfigService.java:49,249`），且依赖 `classinfo`、`portfolioinfomgr` 字典；为保证“表写主权唯一”，归入 `domain-monitoring`，作为监控参数配置工具；若未来定位为通用 SQL 配置底座，必须先剥离对 `li_isup_indicator_para*` 的写入并改调监控域命令契约，方可迁入 `risk-platform-base`。
- `riskfactorcalc`：唯一入口 `POST /limitmanage/riskfactorcalc/riskFactorCalcExport`，前端位于 `ycweb/src/pages/pressureTestTab/sensitivity/riskFactors.vue`（“风险因子试算”），经 `JxdatamidClient.getPyResult` 取 `model_sensitive_analysis`/`model_reverse_analysis` 等结果并生成 Excel；属压力测试/敏感度分析场景 → `domain-stresstest`。
- `pyExport`/`itbDownload`/`portbaseimport`/`websocket`：均为“数据导出/下载任务/导入”“进度查询”外围出入口，集中归 `domain-integration`；其中 `pyExport` 依赖 `getPyResult` 的读编排与统一异步导出归口在 TASK-0.3 的 ACL/导出中心；`portbaseimport` 的最终落库必须走主数据域导入命令，不在集成层直写 `dwd_ptl_info`。
- `fivelevel`：核心业务是五级分类（字典、批次确认、分类明细、风险日志），归 `domain-monitoring`；`PubRiskFiveController`（`/interf/risk/**` 免鉴权白名单、推送 zgrisk）作为对外适配入口，在迁移批次 3 抽离为 `domain-integration` 的 `interf-risk-adapter`，原模块不再直接暴露公网白名单路径。
- `ptlreport`/`ptlwinrateanalysis`/`incomeDecompose`/`competitiongroup`/`userscaleconfig`：组合报告/模板、胜率周期、收益分解方法、同业竞争组、用户规模类型配置，统一归 `domain-performance`（业绩与组合分析）。`competitiongroup` 当前依赖 `stresstestconf.streport.service.ThreadConfiguration`（线程池偶发依赖），迁移前须按 1.3 把线程池下沉平台底座。
- `basic`/`systemorgan`/`systablesort`/`viewsetting`/`searchcondition`/`panoramicview`/`common`：登录验证码、机构、表格列偏好、页签卡片视图、查询条件、全景偏好、工具类归 `risk-platform-base`；`basic` 现有对 `classinfo`、`ptlreport` 的直接 import 属底座反向依赖业务，迁移前按 1.3 改为 SPI。
- `stresstestmanage`：旧版中基协/信用风险压测（`CfaStressreport001`/`CfaStressSetting001`/`CrdRisksExecute001`），仍被 `ycweb` 旧页引用；按 TASK-0.3 结论保留只读兼容并冻结新增，归 `domain-stresstest` 的“legacy 适配子集”，在批次 4 随旧接口下线归档。
- `msgnotification`（8 接口、3 表，前端零引用、仅权限种子登记）与 `roundrobin`（6 文件，4 个整文件注释、1 个 bak 全注释、主类无调用方）：不迁入任何业务域，不迁移；`roundrobin` 可直接删除，`msgnotification` 人工确认后按审计清单删除表/权限种子。

### 1.3 源码实测的强双向循环依赖与调整建议

**判定方法**：解析 `limit_manage/api/<module>/**/*.java` 的跨模块 import 全部边，计算强连通分量（SCC）。共 29 个模块存在跨模块 import；发现 2 个代码级 SCC，另有 3 组“经共享工具/线程池/控制器形成的跨域强双向循环”。

| # | 循环/违规 | 涉及目标域 | 源码证据（类名 + 文件位置） | 风险 | 调整建议（解环后目标依赖） |
|---|---|---|---|---|---|
| C1 | SCC1：`assettarget` ↔ `portfolioinfomgr` ↔ `visualconfig`（三模块互相可达） | `assettarget`、`portfolioinfomgr` ∈ masterdata；`visualconfig` ∈ monitoring | `assettarget/service/AssetTargetService.java` import `portfolioinfomgr.dto.AllDictDto`、`visualconfig.dao.VisualConfigDao`；`portfolioinfomgr/service/PortfolioInfoMgrService.java` import `assettarget.dao.AssetTargetMapper`、`visualconfig.dao.VisualConfigDao`；`visualconfig/dao/VisualConfigDao.java` import `portfolioinfomgr.dto.AllDictDto`；`visualconfig/service/VisualConfigService.java:9` import `classinfo.service.DMClassInfoService`；`assettarget/controller/AssetTargetExportService.java:12` import `stresstestmanage...CreateExcelUtil` | 跨域 DAO 直引、改表即相互编译失败；`AllDictDto`/`VisualConfigDao` 成为隐性共享数据模型；违反“底座/主数据不得反向依赖监控域” | ① 将 `VisualConfigDao`/`SelectBean` 通用动态查询下沉为 `risk-platform-base` 的 `platform-query-spi`（泛型 `SelectBean` 自有类型），`assettarget`、`portfolioinfomgr` 改依赖该 SPI；② `visualconfig` 删除对 `portfolioinfomgr.AllDictDto`、`classinfo.DMClassInfoService` 的直接 import，字典读取改走底座 `DictionaryReadSpi` 或 `MasterDataReadContract`；③ `portfolioinfomgr` 读取 `AssetTargetMapper` 改为 `MasterDataReadContract`（`assettarget` 发布只读契约）；解环后 masterdata→base，monitoring→base/masterdata（只读契约） |
| C2 | SCC2：`superviseindicator` ↔ `portfolioindicator` ↔ `rsksupervisionindicatorparam` ↔ `rsksupervisionriskanalyze`（四模块互相可达） | 全部 ∈ monitoring（同域内循环，非跨域） | `superviseindicator/service/RskSupervisionIndicatorService.java:15-17` import `portfolioindicator.dao.RskSupervisionPortfPointMapper`、`portfolioindicator.dto.RskPtlPortfolioDto`、`rsksupervisionriskanalyze.dto.RskSupervisionRiskAnalyzeDto`；`superviseindicator/dao/RskSupervisionIndicatorMapper.java:16` import `rsksupervisionindicatorparam.dto.RskSupervisionIndicatorParamDto`；`portfolioindicator/controller/RskSupervisionPortfPointController.java:31-33`、`portfolioindicator/dao/RskSupervisionPortfPointMapper.java:16-18` import `superviseindicator.dto.*`；`rsksupervisionindicatorparam`、`rsksupervisionriskanalyze` 反向 import `superviseindicator.dto.*`（`RskSupervisionIndicatorController.java:18`、`RskSupervisionIndicatorMapper` 等） | 同域内 4 模块形成强依赖团，任一步骤（DTO/表字段）改动引发全团回归；跨模块直接引用 Mapper（`RskSupervisionPortfPointMapper`）；表 `li_isup_indicator`/`li_portfolio_indicator` 多模块写 | ① 在监控域内新建 `monitoring-contract`（仅 DTO + 只读接口 + 领域事件），下游模块禁止 import `dao/entity`；② `portfolioindicator` 的 RskSupervisionPortfPoint 查询由 `superviseindicator` 通过契约调用，不再直引 Mapper；③ 共享表收敛到唯一 owner 服务（见 2.4）；由于四者同属 monitoring，不产生跨域 cycle，但内部依赖须降为 DAG |
| C3 | 跨域循环（压测工具类被多域反向引用）：`assettarget`/`foreignderivative`/`fivelevel`/`threelist` → `stresstestmanage.CreateExcelUtil`；同时 `stresstestconf` → `fivelevel.controller.FiveLevelController`、`assettarget.dto.AssetTargetDto`、`ptlreport` | masterdata/monitoring/performance ↔ stresstest | `assettarget/controller/AssetTargetExportService.java:12`、`foreignderivative/service/TagForeignExportService.java:7` 与 `TagInternationalExportService.java:7`、`fivelevel/service/TagFiveLevelClassifyExportService.java:11` 等、`threelist/service/TagThreeExportService.java:7` 均 import `stresstestmanage.cfastressreport.service.CreateExcelUtil`；`stresstestconf/stliqcoef/service/impl/StLiqCoefServiceImpl.java` import `assettarget.dto.AssetTargetDto`；`stresstestconf` import `fivelevel.controller.FiveLevelController`（同域 import 另一个 beat 控制器，源码实测于跨模块 import 边 `stresstestconf -> fivelevel`） | 工具类位于 legacy 压测模块内部却被全平台复用；压测域依赖其他域 Controller，形成跨域双向源码耦合；旧模块一旦下线全平台导出编译失败 | ① 把 Excel 导出通用能力抽取为 `risk-platform-base` 的 `common-export`（或 `domain-integration` 的公共导出组件），所有域依赖底座组件；② `fivelevel.controller` 的调用改为监控域 `FiveLevelReadContract`，压测域不得 import 控制器；③ `stresstestconf` 对主数据/监控/业绩只保留只读契约或 `jxdatamid` 模型依赖；解环后依赖为 stress→base + 各域 ReadContract |
| C4 | 跨域循环（线程池类在压测域被业绩域 import，同时压测域依赖业绩域）：`competitiongroup` → `stresstestconf.ThreadConfiguration`；`stresstestconf` → `ptlreport` | performance ↔ stresstest | `competitiongroup/service/CompetitionGroupService.java:17` import `stresstestconf.streport.service.ThreadConfiguration`；`stresstestconf` import `ptlreport.dao.PtlReportMapper`、`ptlreport.dto.CfgMenuTemplateDto`、`ptlreport.service.PtlReportService`（`stresstestconf` 的跨模块 import 列表实测） | `ThreadConfiguration` 是 `stresstestconf` 内部线程池配置，业绩模块直接引用导致“调整压测线程数影响竞争组查询”，且破坏域边界；`stresstestconf` 反向依赖业绩服务形成双向可达 | 将 `ThreadConfiguration` 的线程池 Bean 抽取到 `risk-platform-base` 的 `ExecutorProvider`（按任务类型命名：export/report/stress），各域通过注入使用，独立配置与隔离；`stresstestconf` 对 `ptlreport` 的读取改走 `PerformanceReadContract`，不得直引 Mapper/DTO |
| C5 | 底座反向依赖业务（非互引但破坏同层复用）：`basic` → `classinfo`、`ptlreport`；`visualconfig` → `classinfo`/`portfolioinfomgr`（见 C1） | platform-base → masterdata/performance | `basic/service/ZhfxBasicService.java:26` import `classinfo.service.DMClassInfoService`；`basic` 另 import `ptlreport.dao.PtlReportMapper`、`ptlreport.dto.CfgMenuTemplateDto`（跨模块 import 实测） | `risk-platform-base` 不能独立部署/编译，业务域字段字典/菜单模板变化导致底座版本被动升级，且下层反向依赖破坏“平台底座可先行迁移”的前提 | 底座定义 `DictionaryReadSpi`、`MenuTemplateReadSpi` 接口，由主数据/业绩域在批次 2/3 提供实现；底座自身只保留 `SysUsers`/`SysPageCard` 等自有表 DAO，彻底移除对 `classinfo`、`ptlreport`、`assettarget`、`portfolioinfomgr`、`visualconfig` 的 import；或在底座拆分 `api/basic` 中卡片/菜单部分到 `viewsetting`/平台配置，登录鉴权保留 |

**解环后的目标模块依赖（必须无环）**：`risk-platform-base` ← `domain-masterdata` ← `domain-monitoring`/`domain-performance`；`domain-stresstest` 与 `domain-integration` 处于下游，只能通过 ReadContract/事件/ACL 依赖上游；所有跨域只读调用进入 `*-contract`（或 `jxdatamid` 元数据/模型 SPI），禁止任何跨域 `dao`、`mapper`、`entity`、`controller` import。循环检测作为批次退出的硬门槛（见最后一栏）。

### 1.4 按上下游依赖排序的 4 个迁移批次及退出条件

| 批次 | 迁移模块（目标域） | 前置动作（解环/抽取） | 退出条件（Exit Criteria，全部可验证） |
|---|---|---|---|
| 批次 1：底座与公共能力先行 | `risk-platform-base` 7 个活跃模块：`common`、`basic`、`systemorgan`、`systablesort`、`viewsetting`、`searchcondition`、`panoramicview`；非活跃 `roundrobin` 直接删除；同步抽取 `CreateExcelUtil`→base/common-export、`ThreadConfiguration`→base/ExecutorProvider、`platform-query-spi` 动态只读查询组件 | ① 底座定义 `DictionaryReadSpi`/`MenuTemplateReadSpi`/`ExecutorProvider`/`CommonExport` 接口；② `basic` 去除对 `classinfo`、`ptlreport` 的 import，改 SPI；③ `roundrobin` 全目录删除确认；④ 缓存基础设施（Hazelcast 连接、Key 规范、缓存指标）在底座落地 | ① `risk-platform-base` 产物中 0 条 `com.cebwm.limitmanage.api.<业务模块>` import（ArchUnit/CI 拦截）；② 单模块构建与全量回归通过；③ 登录/验证码/用户偏好/卡片视图/机构管理接口契约无变更（前端回归通过）；④ 公共导出、线程池、动态只读查询三个组件已发布并被下游批次引用；⑤ `roundrobin` 确认无反射/编译依赖后删除 |
| 批次 2：主数据域 + 集成域 | `domain-masterdata` 9 个：`classinfo`、`labelsystem`、`basedataconfig`、`assettarget`、`assettargetredemption`、`portfolioinfomgr`、`curvemkt`、`foreignderivative`、`leadperson`；`domain-integration` 4 个：`pyExport`、`itbDownload`、`portbaseimport`、`websocket` | ① 主数据域内部按 `classinfo → basedataconfig → assettarget/portfolioinfomgr → labelsystem/foreignderivative/leadperson` 顺序建干净实体/Mapper（严禁整包搬运）；② 发布 `MasterDataReadContract`（资产/分类/组合/基准/曲线/标签）；③ `assettarget`/`portfolioinfomgr` 去除对 `visualconfig` 与彼此 DAO 的 import（见 C1）；④ `portbaseimport` 改调主数据导入命令；⑤ 统一导出中心承接 `PyExport`/`modelItbDownload`，`user_download_task` 归集成域下载中心 | ① 主数据域内无跨模块 Mapper/XML 直引（同域跨模块改契约）；② 主数据核心表 `dwd_ptl_info/dwd_ast_info/cjc_class_*/cjc_label_info/benchmark_*` 写入点唯一化（`assettarget` 去掉 `fivelevel` 的 CK 直写：由监控域批次 3 关闭，退出前须有 owner 工单与 date）；③ `MasterDataReadContract` v1 覆盖全部跨域读场景且发布兼容性测试；④ 集成模块全部经 `jxdatamid-acl`/统一导出中心，禁止新硬编码 URL；⑤ 前端回归（主数据 7 类页面 + 导出下载）通过；⑥ 缓存 Key/失效事件在写入口接入（手工保存主数据后对应读缓存失效验证通过） |
| 批次 3：监控域 + 业绩域 | `domain-monitoring` 13 个：`superviseindicator`、`rsksupervisionindicatorparam`、`rsksupervisionoverview`、`rsksupervisionrectification`、`rsksupervisionriskanalyze`、`supervisionindividuation`、`portfolioindicator`、`rskportautorelatepoint`、`rskSpecificAssetType`、`riskmonitorlog`、`threelist`、`fivelevel`、`visualconfig`；`domain-performance` 5 个：`ptlreport`、`ptlwinrateanalysis`、`incomeDecompose`、`competitiongroup`、`userscaleconfig` | ① 建 `monitoring-contract` 与 `performance-contract`（DTO/只读接口/事件），拆 SCC2；② `stresstestconf`/`visualconfig` 等对主数据/业绩的直引改走 `MasterDataReadContract`/`PerformanceReadContract`；③ `fivelevel` 停止 `JxCkService.insertCkData(..., "dwd_ast_info")`（`TagFiveClassifyService.java:1102`），改通知/命令调用 `assettarget`；④ `/interf/risk` 白名单接口抽离到 `domain-integration` 适配层；⑤ 监控热查询接入缓存与跑批失效闭环；⑥ 共享表按 2.4 完成单写 owner 改造 | ① SCC2 解散：监控域内无跨模块 Mapper/DAO import；所有跨模块调用经 `monitoring-contract`；② 监控域/业绩域对主数据、平台底座仅保留契约或 SPI 调用（CI 检查 import 白名单）；③ `li_isup_indicator`、`li_portfolio_indicator`、`li_individ_*`、`li_isup_indicator_para*` 写入 owner 唯一，跨模块写 SQL 清零；④ `fivelevel` 不再写 `dwd_ast_info`；⑤ 监控/业绩热接口缓存命中率与失效闭环验收（附录 4.4）；⑥ 五级分类/监管概览/三单/报告模板/竞争组全量回归通过 |
| 批次 4：压测域与旧版退场、全局闭环 | `domain-stresstest` 3 个：`stresstestconf`、`stresstestmanage`（legacy 只读兼容）、`riskfactorcalc`；旧版 `stresstestmanage` 全量接口/页面/表归档退出；全局缓存失效闭环与事件总线最终验收 | ① `stresstestconf` 去除对 `fivelevel.controller`、`stresstestmanage` 旧 DTO、`ptlreport` Mapper/DTO 的直接 import，改 `FiveLevelReadContract`/`PerformanceReadContract`，`CreateExcelUtil`/`ThreadConfiguration` 改底座组件；② `riskfactorcalc` 迁入压测域并接入 ACL 异步导出；③ `stresstestmanage` 冻结写入（旧 `CfaStressreport001`/`CfaStressSetting001`/`CrdRisksExecute001` 置只读/下线开关）；④ 旧表 `stt_scene*`/`tag_zjxjzx*` 等按归档方案归档；⑤ 跑批回调与缓存失效端到端演练（fin 43 job、ycbatch 日终、压测完成、平台日推进、人工主数据修改） | ① 压测域仅依赖 `risk-platform-base` + 只读契约 + ACL，无任何反向跨域 import；② 旧版压测接口返回 410/只读或路由至新等价能力，旧页面/旧表访问归零（监控 SQL 审计 30 天）；③ 旧表完成归档脚本与回滚预案；④ 全部写入口→事件→缓存失效闭环演练通过（无手工清缓存操作）；⑤ 缓存 Key/TTL/防穿透/降级指标达到 4.4 验收阈值；⑥ 全链路性能与回归报告签字 |

---

## 2. 库表归属矩阵与 `fxjx_base` 瘦身清单

### 2.1 严禁整包搬运原则（硬约束）

1. **禁止搬运 `fxjx_base` 的 564 实体/357 Mapper/360 XML 整包**：每个目标域只按“最小使用表 + 最小字段 + 本域查询语句”新建本域实体/Mapper/XML，禁止把 MyBatis Generator 生成的 `XxxKey`、`XxxWithBLOBs`、未被本域使用的 CRUD 方法、`*Example` 类复制到新域。
2. **一表一写主权**：每张业务表在目标模型中必须唯一归属一个域（见 2.2）；非 owner 域只允许通过 ReadContract/`jxdatamid` 模型读取，不得直接建表映射写 SQL；共享写表必须按 2.4 先拆分或收口。
3. **只迁移被本域代码真实引用的表**：以附录 A 的活跃实体/活跃 Mapper 为上限；`fxjx_base` 中 291 个无引用 Mapper 对应表默认不建实体，待归档（附录 C）。
4. **禁止跨域联表与跨库方言耦合**：新 Mapper 只查询本域表 + 本域视图/模型；跨域聚合需要联表时改由 `jxdatamid` 单元模型/`SQL_UNIT_MODEL` 或 owner 域读契约返回 `TabularResult`；ClickHouse 写必须走统一写入 SPI（见 03 号文档），禁止在业务服务里散落 `insertCkData`。
5. **禁止把旧实体直接作为新域接口 DTO**：`com.cebwm.list.common.base.entity.*` 只能在新域内部按需重建，不得出现在跨域契约；契约只暴露本域 DTO（字段可按契约裁剪）。
6. **脏表先清洗后搬迁**：多域共同写的表（2.4）在域迁入前须先完成写入口收口，否则该表保持“过渡期只读 + 临时双写开关”，不得进入新域成为新的共享实体。
7. **归档门禁**：疑似废弃表需经过“代码引用为 0（静态）+ 应用运行 SQL 审计 0（动态）+ DBA 确认无外部消费/备份依赖”三道门禁后才允许归档，禁止仅凭静态扫描直接 DROP。

### 2.2 核心库表归属矩阵（目标态）

> 口径：`唯一写入归属域` 为**目标态**唯一允许写入的域/服务；`允许只读消费域` 列出当前源码实测存在的读取方（来自 mapper 引用与 XML/Java 表字面量扫描），这些读取在目标态一律走 owner 域 ReadContract 或 `jxdatamid` 模型，不直连表。`处置策略` 取：直接复用 / 拆分清洗 / 只读过渡 / 疑似废弃待归档。跨库（ClickHouse）表已合并标注。

| 表名 | 唯一写入归属域（目标） | 允许只读消费域（或必须改为接口调用） | 处置策略 | 源码依据/备注 |
|---|---|---|---|---|
| `dwd_ptl_info` / `tag_ptl_info` | `domain-masterdata`（`portfolioinfomgr`） | monitoring、performance、stresstest、integration、`fxjx_batch` 必须经 `MasterDataReadContract`/模型读取 | 直接复用（CK 写经统一写入 SPI） | XML+`insertCkData` 写仅 `portfolioinfomgr`；读取方实测覆盖 basic/classinfo/fivelevel/labelsystem/msgnotification/portfolioindicator/ptlwinrateanalysis/rskportautorelatepoint/rskoverview 等 |
| `dwd_ast_info` | `domain-masterdata`（`assettarget`） | 全业务域以只读契约读取；`fivelevel` 不得直写 | **拆分清洗** | 现状 XML 写 `assettarget`（`AssetTargetMapper.xml:599/1109`），但 `fivelevel` 另经 `insertCkData(..., "dwd_ast_info")`（`TagFiveClassifyService.java:1102`）直写；目标去除五级分类直写 |
| `dwd_ast_open_plan` | `domain-masterdata`（`assettargetredemption`） | `assettarget` 经只读契约/赎回计划命令读取 | 拆分清洗 | 现状 `assettarget` 与 `assettargetredemption` 均写；统一归赎回计划表 owner |
| `cjc_class_info` | `domain-masterdata`（`classinfo`） | 所有域只读；`stresstestconf`、`ptlreport`、`viewsetting`、`basedataconfig`、`labelsystem`、`competitiongroup` 改契约 | **拆分清洗** | 现状写方：`classinfo`、`competitiongroup`、`labelsystem`、`msgnotification`（`MsgNotificationMapper.xml:106` update）；删除 msgnotification 写，竞争组/标签改调 `classinfo` 命令 |
| `cjc_class_astrule` / `cjc_class_astrule_logic` / `cjc_class_astrule_sql` | `domain-masterdata`（`classinfo`） | `competitiongroup`、`labelsystem`、`fivelevel` 经 `ClassRuleReadContract` 读取 | **拆分清洗** | 三模块（classinfo/competitiongroup/labelsystem）均写；`cjc_class_astrule_sql` 还有 `fivelevel` 读 |
| `cjc_class_info_map` / `cjc_class_data_role` / `cjc_class_data_user` / `cjc_class_report_map` / `cjc_ast_typename_map` / `cjc_class_index_logic` / `cjc_class_index_map` / `cjc_label_cfg` / `cjc_label_attr_cfg` / `cjc_label_params_ctrl` / `cjc_label_sat_field` / `cjc_label_info_bs` | `domain-masterdata`（`classinfo`） | 仅主数据域或经 `MasterDataReadContract`；`labelsystem` 读 `cjc_class_info_map/cjc_class_data_user` | 前 6 张直接复用；后 6 张疑似废弃待归档（见 2.3） | 写仅 `classinfo`；`labelsystem` 读 `cjc_class_info_map` |
| `cjc_label_info` | `domain-masterdata`（`classinfo`） | `stresstestconf` 经主数据只读契约；标签展示只读 | 直接复用 | 写 `classinfo`；`stresstestconf` 当前直接读（需转契约） |
| `dwd_ind_label_cfg` | `domain-masterdata`（`classinfo`） | 仅主数据/指标标签读取方（`fxjx_batch` 如需经契约） | 直接复用 | 写 `classinfo` 的 base mapper |
| `sys_field_mapper` | `domain-masterdata`（`classinfo`） | 仅主数据内部 | 直接复用 | 写 `classinfo` |
| `benchmark_config` / `benchmark_effective_date` / `benchmark_scheme` | `domain-masterdata`（`basedataconfig`） | performance（报告/基准比较）、monitoring 经契约读取 | 直接复用 | XML 写仅 `basedataconfig` |
| `dwd_mkt_benchmark` / `dwd_mkt_benchmark_det` / `dwd_mkt_benchmark_kind` / `dwd_mkt_benchmark_quote` | `domain-masterdata`（`basedataconfig`） | `portfolioinfomgr`、`stresstestconf`/`stresstestmanage` 经主数据契约读取 | 直接复用（CK 写经统一写入 SPI） | XML+CK 写 `basedataconfig` |
| `dwd_mkt_index` / `dwd_mkt_index_member` / `dwd_mkt_index_quote` / `dwd_mkt_rate` / `dwd_ast_risk_free_rate` | `domain-masterdata`（`basedataconfig`） | `classinfo`、`ptlreport`、`stresstestconf`、`stresstestmanage` 经契约读取 | 直接复用 | `basedataconfig` 唯一写 |
| `dwd_invest_pool_list` / `dwd_ptl_group` / `dwd_ptl_group_fund` | `domain-masterdata`（`basedataconfig`） | `portfolioinfomgr`、`classinfo` 经契约 | 直接复用 | `basedataconfig` 写 |
| `dwd_mkt_curve` / `dwd_mkt_curve_quote` | `domain-masterdata`（数据平台 ETL/`curvemkt` 配置只读） | `curvemkt`、`stresstestconf`、`stresstestmanage` 经主数据/`jxdatamid` 模型读取 | 只读过渡（曲线行情由上游数据管道产出，limit_manage 不写） | 静态扫描中 limit_manage 无写语句，`curvemkt` 仅配置/查询；`stresstestconf`/`stresstestmanage` 当前直读需转契约 |
| `tm_card` / `tm_card_grp` | `domain-masterdata`（`basedataconfig` 卡片配置）或平台配置 | `viewsetting` 经只读契约 | 直接复用 | XML+CK 写 `basedataconfig`；`viewsetting` 读 `tm_card` |
| `dwd_ptl_group` / `dwd_ptl_group_fund` | 同上 | 同上 | 直接复用 | — |
| `lead_person_deploy` | `domain-masterdata`（`leadperson`） | 仅读本域，其他域需要时经契约 | 直接复用 | XML+CK 写 `leadperson` |
| `tag_ptl_perform_daily` / `tag_ptl_perform_daily_copy` / `tag_ptl_risk_daily` / `tag_ptl_fin_daily` / `tag_ptl_performance_*` / `tag_perform_*` / `tag_accounting_info*` / `tag_ast_*` / `tag_holding_daily` / `tag_trade_bond_campisi` | 数据平台/`fin_indicators` 每日跑批（`jxdatamid` dcm 调度） | `domain-performance`/`domain-monitoring` 经 `jxdatamid` 模型或只读视图读取；`limit_manage` 不得写 | 只读过渡（`fin` 跑批产出，旧 `fxjx_base` 中同名 Mapper 多为未引用死 Mapper，见 2.3） | `fin_indicators` notebook 实测产出（见 03 号文档附录 A）；`limit_manage` 无活跃写 |
| `cfg_label_monitor` / `cfg_menu_template` / `cfg_monitor_detail` | `domain-performance`（`ptlreport`） | `basic` 当前直读 `PtlReportMapper`/`CfgMenuTemplateDto`，迁移前改 `MenuTemplateReadSpi` | 拆分清洗（读写接口化） | XML 写 `ptlreport`；`basic` 反向 import 见 C5 |
| `ptl_report_his_info` / `ptl_card_comment_info` / `sys_users_ext` | `domain-performance`（`ptlreport`） | 仅报告域读；导出经 `domain-integration` 编排 | 直接复用 | 写仅 `ptlreport` |
| `user_scale_config` | `domain-performance`（`userscaleconfig`） | `competitiongroup` 等同域模块读（经契约） | 直接复用 | XML 写 `userscaleconfig` |
| `user_download_task` | `domain-integration`（下载中心，当前载体 `itbDownload`） | `websocket` 查询进度改为下载中心 SDK/只读契约（整合 `getCurrentUserDownloadProcess`） | 拆分清洗（与 websocket 模块合并） | XML 写 `itbDownload`；读取 `websocket` |
| `sys_organ` | `risk-platform-base`（`systemorgan`） | `basic`、`classinfo`、`fxjx_common` 经 `OrgReadContract` | 直接复用 | XML 写 `systemorgan`；多读 |
| `sys_captcha_code` | `risk-platform-base`（`basic`） | 无（仅登录校验读） | 直接复用（短生命周期，不可缓存） | XML 写 `basic` |
| `ptl_card_info` / `ptl_panel_info` / `ptl_panel_subscript_info` / `sys_page_card` | `risk-platform-base`（`basic`，卡片面板配置） | `fxjx_common`、`viewsetting` 经基础契约读取 | **拆分清洗** | `ptl_panel_subscript_info` 现状 `basic` 与 `fxjx_common` 均写；`PtlCardInfoMapper/PtlPanelInfoMapper/SysPageCardMapper` 被 `basic` 与 `fxjx_common` 共引（6 个多模块 Mapper 之一组） |
| `sys_table_sort` / `tm_user_view_tree` / `li_user_search_condition` / `sys_datadict` / `sys_datadict_list` / `sys_datadict_list_link` / `sys_para` | `risk-platform-base`（`systablesort`/`viewsetting`/`searchcondition`/底座字典） | 各域仅读；字典走底座缓存 | 直接复用（`sys_para` 可能由 `fxjx_batch` 使用，读取改 SPI） | `sys_table_sort` 写 `systablesort`；`tm_user_view_tree` 写 `viewsetting`；`li_user_search_condition` 写 `searchcondition` |
| `li_isup_indicator` | `domain-monitoring`（`superviseindicator` 指标主表） | `portfolioindicator`、`rskportautorelatepoint`、`rsksupervisionindicatorparam`、`rsksupervisionoverview`、`rsksupervisionriskanalyze` 经契约；`fxjx_batch` 只读 | **拆分清洗** | 现状写 `superviseindicator`（base mapper）+ `portfolioindicator`（XML）；收口到 superviseindicator 命令服务 |
| `li_portfolio_indicator` | `domain-monitoring`（`portfolioindicator` 组合指标关联） | `superviseindicator`、`rskportautorelatepoint`、`rsksupervisionriskanalyze` 经契约；`fxjx_batch` 只读/或独立结果表 | **拆分清洗** | 现状四写：`fxjx_batch`、`portfolioindicator`、`rskportautorelatepoint`、`superviseindicator`；高风险跨资产写，见 2.4 |
| `li_portfolio_package` / `li_portfolio_package_dtl` / `li_ptl_param_pool_config` | `domain-monitoring`（`portfolioindicator` 产品包/参数池） | `superviseindicator`、`rsksupervisionriskanalyze`、`supervisionindividuation` 经契约；`fxjx_batch` 如写结果应另立结果表 | **拆分清洗** | `li_portfolio_package_dtl` 现状由 `portfolioindicator` 与 `fxjx_batch` 共写；参数池配置 `portfolioindicator` 写、`fxjx_batch` 读 |
| `li_individ_special_stage` / `li_individ_condition_line` / `li_individ_condition_custom` | `domain-monitoring`（`supervisionindividuation` 个性化配置） | `superviseindicator`、`portfolioindicator` 经契约；`fxjx_batch` 只读 | **拆分清洗** | 现状写方：`supervisionindividuation` + `superviseindicator` + `portfolioindicator`（`li_individ_special_stage`），`li_individ_condition_line` 加 `superviseindicator`；收口个性化配置域 |
| `li_isup_indicator_para` / `li_isup_indicator_para_dtl` | `domain-monitoring`（`rsksupervisionindicatorparam` 指标参数配置） | `visualconfig` 经参数配置命令；`rsksupervisionriskanalyze`、`superviseindicator` 只读；`fxjx_batch` 只读 | **拆分清洗** | 现状两写：`rsksupervisionindicatorparam`（XML/base mapper）与 `visualconfig`（`LiIsupIndicatorParaMapper` import，`VisualConfigService.java:249`） |
| `li_isup_fix_recode` / `rsk_event_para_rel` | `domain-monitoring`（`rsksupervisionindicatorparam`） | 仅本域或只读契约 | 直接复用 | XML 写仅 `rsksupervisionindicatorparam` |
| `li_rule_indicator` / `li_rule_info` / `li_rule_pool_config` | `domain-monitoring`（`rskportautorelatepoint`） | `superviseindicator`、`fxjx_batch` 经规则只读契约 | 直接复用 | XML/配置写仅 `rskportautorelatepoint`；读方跨模块转契约 |
| `li_isup_point_val` / `li_isup_point_det_val` | `ycbatch`/`fxjx_batch` 日终批处理（结果表 owner 为批处理资产） | `domain-monitoring` 只读（`rsksupervisionoverview`、`rsksupervisionriskanalyze`、`panoramicview`）经 `jxdatamid` 模型/只读契约 | **只读过渡**（监控域严禁写） | 静态实测 `fxjx_batch` 写 + `rsksupervisionoverview` 通过 `LiIsupPointValMapper` 写（`task4` 写入清单）；按 03 号文档 `LI_ISUP_POINT_VAL` 属 `ycbatch` 日终产出，须去除监控域写入 |
| `li_isup_log` | `fxjx_batch`（任务日志表） | `domain-monitoring` 只读；`limit_manage` 生产代码不写（仅 `src/test/.../CkTestServiceImpl.java` 测试代码） | 只读过渡（清理测试直写） | XML/CK 写 `fxjx_batch`；扫描把 `limit_manage:other` 归因为测试代码，生产不纳入写方 |
| `li_isup_rectify` / `li_isup_rectify_det` | `domain-monitoring`（`rsksupervisionrectification`） | 仅本域/只读契约 | 直接复用 | XML 写仅整改模块 |
| `li_specific_asset_type` | `domain-monitoring`（`rskSpecificAssetType`） | 监控指标配置只读契约 | 直接复用 | XML+CK 写该模块 |
| `tag_risk_manager_feedback_his` | `domain-monitoring`（`riskmonitorlog` 日志） | `rsksupervisionoverview` 只读 | **拆分清洗** | 现状 `riskmonitorlog` 与 `rsksupervisionoverview` 共写（XML/CK 双写点）；收口 riskmonitorlog 写入，overview 经命令/事件 |
| `tag_risk_appetite_log` / `tag_risk_manager_feedback` | `domain-monitoring`（`rsksupervisionoverview`） | 本域；报告/统计只读契约 | 直接复用 | CK 写仅 `rsksupervisionoverview` |
| `tag_risk_monitor_feedback` / `tag_risk_monitor_log` | `domain-monitoring`（`riskmonitorlog`） | 监控只读 | 直接复用 | CK 写仅 `riskmonitorlog` |
| `tag_three_summary` / `tag_three_list_risk` / `tag_three_risk_log` | `domain-monitoring`（`threelist` 三单） | 监控/报告只读契约 | 直接复用 | `tag_three_summary` XML/CK 写，`tag_three_risk_log` CK 写；`tag_three_list_risk` 静态无写（读模型） |
| `tag_five_classify` / `tag_five_risk_log` / `five_classify_user` / `ptl_fiveclass_dictcod` / `tag_val_pt_detail` / `dwd_val_detail` | `domain-monitoring`（`fivelevel` 五级分类） | 报告/监控读契约；`dwd_val_detail` 属上游 DWD 读模型 | 前 5 张直接复用；`dwd_val_detail` 只读过渡；对外 `/interf/risk` 接口下沉集成适配层 | 写：`fivelevel` XML/CK；`dwd_val_detail` 仅 `fivelevel` CK 直写（应改为内部结果表或上报管道） |
| `msg_ind_threshold_set` / `msg_send_situation` / `tag_ptl_exceeded_ind_daily` | 无（非活跃模块 `msgnotification`；`tag_ptl_exceeded_ind_daily` 属监控告警结果） | 不迁移；确认后随模块下线/归档 | **疑似废弃待归档**（`msgnotification` 三表人工确认后删除或迁至监控域告警能力） | 写仅 `msgnotification`（非活跃）；`tag_ptl_exceeded_ind_daily` 也被 fin 引用，需人工确认保留归属 |
| `st_class_info` / `st_custom_tag` / `st_ind` / `st_ind_sub` / `st_ind_template_map` / `st_ind_trend` / `st_liq_coef` / `st_liq_coef_dtl` / `st_para_conf` / `st_para_conf_group` / `st_port_redeem_conf` / `st_scene_conf` / `st_scene_ind_limit` / `st_scene_para_cus_conf` / `st_scene_template` / `st_scene_template_dtl` / `st_stress_scene` / `st_stress_scene_limit` / `st_stress_his_scene_param` / `st_tmpl_ind_limit_rel` / `st_var_template` / `st_var_template_config` | `domain-stresstest`（`stresstestconf`） | 仅压测域读写；其他域如报告/导出需要经压测域只读契约 | 直接复用 | XML 写清单实测 17 张（其余为查询/内部使用）；明细见附录 A 映射任务输出 |
| `tag_st_asset_ind_value` / `tag_st_port_ind_value` / `tag_st_port_ind_value_exp` | `fin` 压力测试执行写入/`domain-stresstest` 结果读模型 | 压测报告/超限计算只读，带 `testId` 维度缓存与按事件失效 | 只读过渡（`stresstestconf` CK 写入占位须由 ACL/fin 接管） | CK 直写表名在 `stresstestconf`；按 03 号文档压测结果落表归 fin/ACL |
| `stt_scene` / `stt_scene_factor` / `stt_scene_lmh` / `stt_scene_suit` / `stt_scene_tips` / `stt_stress_indicator` / `stt_stress_scene` / `stt_stress_test` / `stt_test_obj` / `tag_zjxjzx_stress_test` / `tag_zjxhbx_stress_test` / `tag_zjxhbx_flow` / `tag_zjxhbx_portfolio` | `domain-stresstest`·legacy（迁移期只读兼容）或 `fin` 结果读模型（`stt_stress_test`/`tag_zjxjzx_stress_test` 等由 `fin` 压测 notebook 产出） | `stresstestconf`/`stresstestmanage` 只读；旧接口冻结写入；待批次 4 归档 | **只读过渡**（旧版 `stresstestmanage` 写入点冻结并随旧页下线） | 当前 `stresstestmanage` 写 `SttStressTest` 等；`fin_indicators/indicators/ptl_stress_test_zjx.ipynb` 同样写 `stt_stress_test`/`tag_zjxjzx_stress_test`（03 号文档）；存在双写资产，须统一以 fin 为结果 owner |
| `stt_script_log` / `sys_script_log` | `domain-stresstest`（`stresstestconf` 统一写入；legacy 只读追加过渡） | 压测报告/超时日志只读 | **拆分清洗**（旧 `stresstestmanage` 与 `stresstestconf` 共写；CK 直写仅测试代码 `CkTestServiceImpl`） | XML 读/写见 `stresstestconf`/`stresstestmanage`；暂归压测域 |
| `user_download_task`（见上） / `tmp_importing_customer` | `domain-integration` / `domain-masterdata` 临时导入表 | 仅导入任务内部 | `tmp_importing_customer` 疑似临时表，待人工确认后归档 | `basedataconfig` CK 直写 `tmp_importing_customer` |
| `sys_batch_exec_info` / `sys_batch_exec_log` / `sys_batch_grp` / `sys_batch_job*` / `sys_batch_task*` / `sttc_systemparameter` / `sys_server_pri` 等 30 张 `fxjx_batch` 表 | `fxjx_batch`（`ycbatch` 批处理资产） | `limit_manage` 不得写；如需任务状态/配置读取走 `sysBatchApi`/ACL 只读契约 | 直接复用（由 `fxjx_batch` 主体负责） | 写清单实测 30 张；接口契约见 03 号文档 2.2/2.3 |
| `adpt_*`（18 张）、`jxd_*`（23 张）、`jxu_*`（21 张）、`qrtz_*`（11 张） | 不属于 `limit_manage`：`adapter`/`jxdatamid`/Quartz 资产 | 不迁移到业务域；`limit_manage` 如经 `fxjx_base` 旧 Mapper 访问须改为调用对应资产接口 | 只读过渡 / 随原资产清退归档 | 扫描确认 `adapter`、`jxdatamid`、`jxdatac` 代码仍引用其表；详见附录 C |

> 说明：上表列出“核心与有治理动作”的表（覆盖全部 17 张多写表、全部活跃写表和主要读模型）；完整写入/读取表清单由附录 A+C 与 `评审批注` 中的扫描结果覆盖。

### 2.3 无引用历史死实体/死表清单（静态扫描结论）

**扫描方法**：对 `fxjx_base` 564 个实体、357 个 `list/common/base/dao` Mapper 做“剔除自身包后”的引用统计：扫描 `limit_manage`（含 api 与配置/测试）、`fxjx_batch`、`fxjx_common`、`jxdatamid`、`adapter` 全部 `.java`/`.xml`（去注释、去字符串、按类标识符词边界匹配），并解析 `fxjx_base` 360 个 SQL Map 提取表名，再与 `fin_indicators` 全部 notebook/config、`jxdatamid`/`adapter`/SQL 种子脚本做表名交叉核对。**静态扫描不能证明“数据库无数据/无外部消费/无动态 SQL 拼接访问”，归档前必须走 2.1 第 7 条门禁。**

| 结论类别 | 数量 | 说明与代表样本（完整清单见附录 B/C） |
|---|---|---|
| `fxjx_base` 实体总数 | 564 | `list/common/base/entity/*.java` |
| 被至少 1 个非 base 模块引用的活跃实体（去重唯一名） | 126 | 覆盖 23 个多模块共享实体（`DwdPtlInfo`、`LiIsupIndicator`、`LiPortfolioPackageDtl`、`CjcClassAstruleSql`、`DwdAstInstitution`、`LiIndividSpecialStage`、`LiIsupIndicatorPara*`、`LiIsupPointVal`、`LiPortfolioIndicator`、`SysPara`、`DwdAstInfo` 等）；模块引用次数合计 166（含复用） |
| **无任何 base 外引用的死实体（候选）** | **438** | 其中 152 个为 MyBatis Generator 生成的 `*Key`/`*WithBLOBs` 辅助类；286 个为业务/表实体 POJO（如 `Dwd*` 78、`Tag*` 69、`Stt*` 58、`Flow*` 31、`Jxd*` 25、`Inf*` 20、`Qrtz*` 20、`Adpt*` 18、`Cjc*` 14、`Sys*` 11 等，按类名前缀统计） |
| `fxjx_base` Mapper 总数 | 357 | `list/common/base/dao/*Mapper.java`（另有 4 个 `risktrialrds/dao/*Dao/Mapper` 与 360 个 XML 不计入本行） |
| 活跃 Mapper（非 base 模块引用） | 66 | 被 6 个多模块共享：`LiIsupIndicatorParaMapper`、`LiIsupIndicatorParaDtlMapper`（`rsksupervisionindicatorparam` + `visualconfig`）、`LiIsupLogMapper`（`fxjx_batch` + 测试代码）、`PtlCardInfoMapper`/`PtlPanelInfoMapper`/`SysPageCardMapper`（`basic` + `fxjx_common`） |
| **无任何 base 外引用的死 Mapper（候选）** | **291** | 占 81.5%，生成式 CRUD Mapper 全部无业务调用方（如 `Adpt*`、`DwdAst*`、`DwdMkt*`、`Flow*`、`Qrtz*`、`Jxu*`、`TagPerform*`、`SttFactor*` 等） |
| 死 Mapper 对应表中：仍被本模块 XML/直接 SQL 访问的表 | 45 | 说明“生成的 base Mapper 死，但表活跃于模块自有 Mapper/直写 SQL”，典型：`cjc_class_astrule*`、`cjc_class_data_*`、`cjc_view`、`dwd_ast_info`、`dwd_mkt_benchmark*`、`dwd_mkt_curve*`、`dwd_ptl_open_plan`、`li_individ_condition`、`li_isup_point_det_val`、`st_para_conf`、`st_scene_conf`、`tag_ptl_fin_daily`、`tag_zjxhx*` 等（完整 45 表见附录 C） |
| 死 Mapper 对应表中：仅 Java 字面量出现（需人工确认） | 3 | `pl_target_db`、`scene`、`sys_date`（可能为字段名/测试/动态 SQL 字面量碰撞，禁止直接归档） |
| 死 Mapper 对应表中：被其他资产引用（非死表） | 100 | `adpt_*`（adapter）、`jxd_*`/`jxu_*`/`jxp_job_log`/`jxq?`（`jxdatamid` 自身 Mapper/调度）、`qrtz_*`（Quartz 配置/旧调度）、`tag_ptl_perform_daily`/`tag_ptl_risk_daily`/`tag_ast_*` 等（`fin_indicators` 产出）、`stt_script_log` 等；**不是死表，随对应资产归属迁移** |
| **静态扫描全工作区零引用的疑似死表（待归档）** | **143** | 其中 `dwd_*` 27、`tag_*` 24、`inf_*` 14、`rsk_*` 12、`stt_*` 33、`ptl_*` 4、`li_*` 4、`batch_job_*/batch_step_*` 6、其余 `ads/asset/ast/cjc/fin/jxd/jxu/mst/sams/sequence/stl/sys/target/trd` 19；完整清单见附录 C.5。处置：只归档不删除（保留 DDL/备份 2 个版本），确认业务与外部系统（含报表/BIP/数仓下游）无消费后执行 |

**重点提示**：

1. “死 Mapper”≠“死表”：`fxjx_base` 的 291 个死 Mapper 中仅 143 张表在全工作区扫描（含 `fin_indicators`/`jxdatamid`/`adapter`/SQL 种子）零引用；大量 `tag_*`/`dwd_*`/`li_*` 表由 `fin` 跑批或 `fxjx_batch` 产出，绝不能按 Mapper 无引用就删表。
2. 与审计结论一致：`Qrtz*` 相关实体/Mapper（20+ 文件）全工作区无引用，随 Quartz 清退评估删除；但 `qrtz_*` 表在 XML/配置中仍被 Quartz 配置文件引用（归属 `jxdatamid` 或 `limit_manage` 运行时），**须 DBA 与运维确认无调度后归档**。
3. `adpt_*`（18 张）虽然不在 `limit_manage` 活跃模块引用（`fxjx_base` Mapper 死），但 `adapter` 工程代码仍引用（交叉核对命中），因此不是死表；`jxd_*`/`jxu_*` 同理归属 `jxdatamid`。
4. 死实体含大量 `Key`/`WithBLOBs` 类，属于生成器附产物；新域重建时只按本域需要的字段与主键建最小实体，禁止复用这些类。

### 2.4 多域共同写入的高危耦合表与解耦方案

> 来源：合并解析结果（MyBatis XML 目标表写入 + 通过 base Mapper 的变量级方法调用归类 + Java `JxCkService.insertCkData/delCkData` 字面量表名直写）。共 17 张 ≥2 模块写入表和若干资产级双写点（`stt_stress_test` 等）。

| # | 表名 | 现状写入方（实测） | 现状主要读取方 | 风险等级/类型 | 目标唯一 owner 与解耦方案 |
|---|---|---|---|---|---|
| 1 | `cjc_class_info` | `classinfo`、`competitiongroup`、`labelsystem`、`msgnotification`（`MsgNotificationMapper.xml:106`） | listed 9 模块（含 `basedataconfig`、`ptlreport`、`viewsetting`、`stresstestconf` 等） | 高：跨域+死模块写；主数据核心表被业务模块直接改 | owner=`classinfo`；`competitiongroup`/`labelsystem` 改为调用 `classinfo` 的标签/分类命令接口；删除 `msgnotification` 写入；读方全部走 `MasterDataReadContract`；**拆分清洗** |
| 2 | `cjc_class_astrule` | `classinfo`、`competitiongroup`、`labelsystem` | `classinfo`、`labelsystem` | 高：三模块写分类规则 | owner=`classinfo`；竞争组/标签改为通过 `ClassRuleCommand` 写入（或各自独立规则扩展表，禁止共写） |
| 3 | `cjc_class_astrule_logic` | 同上 | 同上 | 高 | 同上 |
| 4 | `cjc_class_astrule_sql` | 同上 + 另有 `fivelevel` 读 | 4 模块读 | 高：跨模块写 + 共用 SQL 片段 | owner=`classinfo`；规则 SQL 维护仅 `classinfo` 的 `ClassAstRuleService` 写，`fivelevel` 等只读契约；**拆分清洗** |
| 5 | `dwd_ast_info` | `assettarget`（XML 写 `AssetTargetMapper.xml:599/1109` + CK 写）、`fivelevel`（CK 直写 `TagFiveClassifyService.java:1102` `insertCkData(..., "dwd_ast_info")`） | 12 模块读（basedataconfig/classinfo/fivelevel/labelsystem/portfolioinfomgr/rskSpecificAssetType/rsksupervisionoverview/rsksupervisionriskanalyze/stresstestconf/threelist/viewsetting 等） | 高：监控域直写主数据 DWD 表，跨库双写 | owner=`assettarget`；`fivelevel` 删除 CK 直写，改调用资产信息更新命令（或走 ETL 管道）；读方经 `MasterDataReadContract`；**拆分清洗** |
| 6 | `dwd_ast_open_plan` | `assettarget`、`assettargetredemption` | `assettarget` | 中：同域内两模块写 | owner=`assettargetredemption`（赎回/兑付计划主表）；`assettarget` 改读契约或调命令；**拆分清洗** |
| 7 | `li_individ_condition_line` | `superviseindicator`、`supervisionindividuation` | `fxjx_batch`、`supervisionindividuation` | 高：监控域内两模块写配置表，批处理读 | owner=`supervisionindividuation`（个性化条件配置）；`superviseindicator` 改命令/只读契约；**拆分清洗** |
| 8 | `li_individ_special_stage` | `portfolioindicator`、`superviseindicator`、`supervisionindividuation` | `fxjx_batch`、`supervisionindividuation` | 高：三模块写 | owner=`supervisionindividuation`；`portfolioindicator`/`superviseindicator` 通过个性化配置命令写入；**拆分清洗** |
| 9 | `li_isup_indicator` | `superviseindicator`（base mapper 写）、`portfolioindicator`（XML 写） | `fxjx_batch` 及监控 7 子模块 | 高：指标主表被组合指标模块直接写 | owner=`superviseindicator`；`portfolioindicator` 改调用 `IndicatorCommand`；批处理只读；**拆分清洗** |
| 10 | `li_isup_indicator_para` | `rsksupervisionindicatorparam`、`visualconfig`（`LiIsupIndicatorParaMapper.insertSelective`） | `fxjx_batch`、`rsksupervisionindicatorparam`、`rsksupervisionriskanalyze`、`superviseindicator`、`visualconfig` | 高：SQL 可视化配置直写指标参数，破坏参数配置域主权 | owner=`rsksupervisionindicatorparam`；`visualconfig` 改调用参数保存命令（校验/版本/审计在 owner）；**拆分清洗** |
| 11 | `li_isup_indicator_para_dtl` | `rsksupervisionindicatorparam`、`visualconfig` | `fxjx_batch`、`rsksupervisionindicatorparam`、`superviseindicator`、`visualconfig` | 高：同上 | 同上 |
| 12 | `li_isup_log` | `fxjx_batch`（生产）+ `limit_manage` 测试代码 `CkTestServiceImpl`（src/test，非生产） | `fxjx_batch` | 低（生产单一写）；测试直写需清理 | owner=`fxjx_batch`；删除测试直写或改用测试容器；`limit_manage` 生产代码不得触碰；**只读过渡/清理测试** |
| 13 | `li_isup_point_val` | `fxjx_batch`（CK/XML）、`rsksupervisionoverview`（base mapper `LiIsupPointValMapper` 写入） | `fxjx_batch`、`panoramicview`、`rsksupervisionoverview`、`rsksupervisionriskanalyze` | 高：监控域直写批处理结果表，跑批与查询竞争 | owner=`ycbatch`/`fxjx_batch`（日终产出）；`rsksupervisionoverview` 删除写方法，改只读结果/触发重算事件；**只读过渡** |
| 14 | `li_portfolio_indicator` | `fxjx_batch`、`portfolioindicator`、`rskportautorelatepoint`、`superviseindicator` | `fxjx_batch` 及上述模块 + `rsksupervisionriskanalyze` | **极高**：4 模块写，跨批处理与三监控模块 | owner=`portfolioindicator`（组合指标关联主表）；`fxjx_batch` 如需写结果/状态另立结果表或调用 owner 命令；`superviseindicator`/`rskportautorelatepoint` 改调用 owner 命令；**拆分清洗**（拆分前过渡期用双写开关+校验对账） |
| 15 | `li_portfolio_package_dtl` | `fxjx_batch`、`portfolioindicator` | `fxjx_batch`、`portfolioindicator`、`rsksupervisionriskanalyze`、`supervisionindividuation` | 高：产品包明细被批处理与配置双写 | owner=`portfolioindicator`；`fxjx_batch` 的计算结果拆到独立结果表或通过命令写 owner；**拆分清洗** |
| 16 | `ptl_panel_subscript_info` | `basic`、`fxjx_common` | `basic` | 中：同属平台层的两个模块写订阅信息 | owner=`risk-platform-base`（`basic` 卡片/面板子域）；`fxjx_common` 改调基础服务或合并为单写组件；**拆分清洗** |
| 17 | `tag_risk_manager_feedback_his` | `riskmonitorlog`、`rsksupervisionoverview` | `rsksupervisionoverview` | 中：日志写入方与概览写方重叠 | owner=`riskmonitorlog`（反馈/日志表）；`rsksupervisionoverview` 改发反馈事件/调用日志命令；**拆分清洗** |

**资产级双写补充（非 limit_manage 模块间，但违反单写主权，必须在 ACL/回调层收口）**：

- `stt_stress_test` / `tag_zjxjzx_stress_test` / `tag_zjxhbx_stress_test` / `tag_zjxhbx_flow` / `tag_zjxhbx_portfolio`：`stresstestmanage`（旧 `CfaStressSetting001/CrdRisksExecute001` 写）与 `fin_indicators/indicators/ptl_stress_test_zjx.ipynb`（新压测跑批写 `stt_stress_test`/`tag_*`，见 03 号文档）并存；目标 owner=`fin`/`domain-stresstest` 结果表，旧模块冻结写入并下线。
- `stt_scene*`：旧 `stresstestmanage` 写（CK/关系库）而新 `stresstestconf` 使用 `st_*` 系列；旧表只读过渡，批次 4 归档。
- `tag_st_asset_ind_value` / `tag_st_port_ind_value` / `tag_st_port_ind_value_exp`：`stresstestconf` 当前有 CK 直写，但按 03 号文档应由 `fin` 压测任务产出；ACL 接管后 `limit_manage` 只读。
- `tag_ptl_exceeded_ind_daily`：`msgnotification` 旧模块写入、`fin` 也可能产出，随 `msgnotification` 下线评估归属。

---

## 3. 跨域协作与接口边界铁律

### 3.1 域间调用规范（所有新代码与重构代码强制）

1. **禁止跨模块/跨域直引 Mapper、DAO、XML namespace、Entity**：禁止 import 其他域的 `*.dao.*`、`*.mapper.*`、`*.entity.*` 与 `*.xml` SQL；禁止在当前域 XML 中 join 另一域 owned 表；禁止通过同库账号直接写其他域表（CI 静态检查 Mapper XML `insert/update/delete` 目标表必须在当前域表白名单内）。
2. **禁止跨业务域联表修改**：跨域数据聚合（多域表 join）只允许两种方式：① owner 域发布 `*ReadContract`（读接口返回本域 DTO/`TabularResult`）；② 通过 `jxdatamid` 单元模型/SQL 模型（`SQL_UNIT_MODEL`，由 `ModelExecutionSpi` 统一执行，见 02 号文档 4.2）以只读模型方式获取跨界结果；禁止在业务域写手写跨库/跨域 join SQL。
3. **禁止跨域直调 Service/Controller**：唯一允许 Java 直调的是 `*-contract` 包中发布的只读接口（独立 jar、无 Spring 实现类暴露、由 owner 域实现）；禁止直接 import 具体 `*ServiceImpl` 或 `*Controller`（现状 `stresstestconf -> fivelevel.controller.FiveLevelController`、`rsksupervisionoverview -> portfolioinfomgr.service.PortfolioInfoMgrService` 为反例，必须清除）。
4. **跨域写只能走 owner 命令接口或领域事件**：写操作由数据 owner 域发布 Command API（方法语义明确，含幂等键、租户、操作人、审计字段）；非 owner 域只能调用该 Command 或发送异步领域事件（版本化 schema）；禁止任何“共享表 CRUD”式数据交换。
5. **读写分离契约**：每域契约分两组：`<Domain>ReadContract`（只读、可分页、接口超时/降级声明、禁止暴露 Mapper/Example/Entity 类）与 `<Domain>CommandApi`（写、返回命令结果/任务 ID、触发事件）；契约版本 `v1/v2` 向后兼容，破坏性变更须双版本并行 ≥1 个迭代。
6. **数据主权与缓存边界**：缓存属于 owner 域或统一缓存层，不允许消费域绕过 owner 直读表后再自行缓存而不登记失效索引；所有缓存条目必须带 `CacheEnvelope`（含 `domain`、`bizDates`、`tags`、`paramsDigest`、`version`，与 03 号文档 6.3 对齐），供失效事件匹配。
7. **公共能力下沉**：导出 Excel、线程池、动态 Server 查询、字典读取、日期/数值工具等只能放 `risk-platform-base`（或 `domain-integration` 的通用导出组件），禁止放在业务/压测 legacy 模块中被其他域直接引用（清除 C3/C4/C5 反例）。
8. **禁止跨域共享数据库事务**：`@Transactional` 只围绕 owner 域单库写；跨域一致性用本地事务 + outbox/事件（最终一致）；`fxjx_batch`/`fin` 结果回调通过 ACL 事件通道（见 03 号文档第 6 章）。

### 3.2 目标依赖方向图（文字版）

```
risk-platform-base（通用底座：认证/字典 SPI/缓存/导出/线程池/平台查询组件）
        ▲                 ▲                  ▲                 ▲
        │                 │                  │                 │
domain-masterdata ──read──┤                  │                 │
        ▲                 │                  │                 │
        │ (ReadContract)  │                  │                 │
domain-monitoring ────────┼──(ReadContract)──┤                 │
        ▲                 │                  │                 │
        │ (ReadContract)  │                  │                 │
domain-performance ───────┘                  │                 │
        ▲                                    │                 │
        │ (ReadContract/事件)                 │                 │
domain-stresstest ───────────────────────────┴─────────────────┘
        │ (ACL 契约, async 队列; 见 03 号文档)
        ▼
fin / ycbatch(fxjx_batch) / adapter / jxdatamid 模型 SPI

domain-integration（集成适配层）：仅依赖 base + 各域 ReadContract/CommandApi/事件 + ACL；不承载业务写入主权。
```

**跨域读契约清单（目标态需要发布的契约，按域）**：

| 契约 | 发布域 | 主要消费域 | 覆盖数据/能力（来自现状调用点） |
|---|---|---|---|
| `MasterDataReadContract` | `domain-masterdata` | monitoring、performance、stresstest、integration、batch | 组合/产品信息（`dwd_ptl_info`/`tag_ptl_info`）、资产信息（`dwd_ast_info`）、分类/规则（`cjc_class_*`）、标签（`cjc_label_info`）、基准/指数/曲线/利率/投资池/机构分组/卡片（`basedataconfig`/`curvemkt`）、字典与下拉（`AllDictDto` 场景） |
| `MonitoringReadContract` | `domain-monitoring` | performance、stresstest、integration、report/export | 监管指标/指标组/参数/监控点/规则定义、概览口径、个性化条件、五级分类结果（`FiveLevelController` 场景）、三单汇总（报告取数） |
| `PerformanceReadContract` | `domain-performance` | monitoring、stresstest、integration | 报告模板/菜单模板（`CfgMenuTemplateDto` 场景）、组合报告历史、胜率/收益分解方法、同业组/用户规模配置 |
| `StresstestReadContract` | `domain-stresstest` | integration、report/export、performance（如需压测结果） | 压测配置/模板（`st_*`）、压测报告状态与结果读模型（`stt_stress_test`/`tag_st_*` 读视图，经 ACL 语义） |
| `PlatformSpi`（`DictionaryReadSpi`/`MenuTemplateReadSpi`/`OrgReadContract`/`ExecutorProvider`/`CommonExport`） | `risk-platform-base` | 所有域 | 数据字典、菜单模板、机构、统一导出、线程池、动态只读查询（C5/C3/C4 解环） |

### 3.3 现状违规调用清单与改造映射（迁移批次对照）

| 现状违规点（源码实测） | 涉及域 | 改造目标（批次） |
|---|---|---|
| `basic/service/ZhfxBasicService.java:26`→`classinfo.service.DMClassInfoService`；`basic`→`ptlreport.dao.PtlReportMapper`/`CfgMenuTemplateDto` | base→masterdata/performance | 批次 1：底座定义 `DictionaryReadSpi`/`MenuTemplateReadSpi`；实现由 classinfo/ptlreport 提供 |
| `assettarget/service/AssetTargetService.java`→`portfolioinfomgr.dto.AllDictDto`、`visualconfig.dao.VisualConfigDao`；`portfolioinfomgr/service/PortfolioInfoMgrService.java`→`assettarget.dao.AssetTargetMapper`、`visualconfig.dao.VisualConfigDao`；`visualconfig/dao/VisualConfigDao.java`→`portfolioinfomgr.dto.AllDictDto`、`VisualConfigService.java:9`→`classinfo.service.DMClassInfoService` | masterdata↔monitoring | 批次 2/3：`platform-query-spi` + `MasterDataReadContract`；删除 DAO/DTO 直引 |
| `superviseindicator/service/RskSupervisionIndicatorService.java:15-17`→`portfolioindicator.dao.RskSupervisionPortfPointMapper`、`portfolioindicator.dto.RskPtlPortfolioDto`、`rsksupervisionriskanalyze.dto.*`；`superviseindicator/dao/RskSupervisionIndicatorMapper.java:16`→`rsksupervisionindicatorparam.dto.*`；`portfolioindicator/controller|dao`→`superviseindicator.dto.*`；`rsksupervisionindicatorparam`/`rsksupervisionriskanalyze`→`superviseindicator.dto.*` | monitoring 内部 | 批次 3：`monitoring-contract` + 去掉跨模块 Mapper/Controller 引用 |
| `assettarget/controller/AssetTargetExportService.java:12`、`foreignderivative/service/TagForeignExportService.java:7`、`TagInternationalExportService.java:7`、`fivelevel/service/TagFiveLevelClassifyExportService.java:11`、`TagFiveLevelClassifyNoScoreService.java:13`、`threelist/service/TagThreeExportService.java:7`、`stresstestconf/streport/service/StReportService.java:24`→`stresstestmanage.cfastressreport.service.CreateExcelUtil` | masterdata/monitoring→stress | 批次 1 抽取 `common-export`；各模块（B2/B3/B4）切到 base 组件 |
| `competitiongroup/service/CompetitionGroupService.java:17`→`stresstestconf.streport.service.ThreadConfiguration` | performance→stress | 批次 1 抽取 `ExecutorProvider`；批次 3 业绩域切换 |
| `stresstestconf`→`fivelevel.controller.FiveLevelController`；`stresstestconf/...`→`ptlreport.dao.PtlReportMapper`/`PtlReportService`/`CfgMenuTemplateDto`/`ptlreport` DTO | monitoring/performance↔stress | 批次 4：`FiveLevelReadContract` + `PerformanceReadContract`（或对应 base SPI） |
| `rsksupervisionoverview/service/RskSupervisionOverViewService.java`→`portfolioinfomgr.service.PortfolioInfoMgrService`；`portfolioindicator/*`→`superviseindicator.dto.*`/`basic.dto.PortBean`/`services.ChDataTbService`；`ptlwinrateanalysis`→`basedataconfig.orggroupmanage.service.OrgGroupService` 等 | monitoring/performance→masterdata | 批次 3：均改读契约；`basic` 的 `ChDataTbService` 属底座公共查询能力（迁 base 后暴露接口） |
| `competitiongroup`→`userscaleconfig.dto/valid`；`stresstestconf`→`assettarget.dto`/`curvemkt.dto`；`fivelevel`/`threelist`/`foreignderivative` 等跨域 dto | 跨域 DTO 共享 | 契约 DTO 化：禁止跨域直接复用实现域 DTO，统一在 contract 包定义稳定契约 DTO（批次 2/3/4 随域切换） |

### 3.4 静态门禁与验收（ArchUnit/CI 等价规则，不写实现代码）

- **规则 R1（禁止跨域 import）**：任一域包下 class 不得 import 其他域 `dao`/`mapper`/`entity`/`controller`/`service.impl`；允许 import 其他域的 `contract` 包与 `risk-platform-base` 公共包。
- **规则 R2（Maven 单向依赖）**：新模块 POM 仅允许 `base ← masterdata ← monitoring/performance ← stresstest` 与 `integration → base + contracts`；依赖环检测失败即阻断构建。
- **规则 R3（单写表）**：解析新域 Mapper XML，`insert/update/delete` 的目标表集合必须等于域表清单；出现跨域 owned 表直接阻断合并。
- **规则 R4（契约稳定性）**：`*contract` 包公共 API 变更需版本号递增与契约测试；禁止在 contract 中出现 `com.cebwm.list.common.base.entity.*` 或 Mapper/Example 类型。
- **规则 R5（缓存登记）**：新增缓存必须走统一缓存组件并携带 `CacheEnvelope`；CI 检查未登记 namespace/未接入失效事件的缓存注解并阻断。
- **规则 R6（禁止新硬编码外部地址）**：新代码禁止出现 `http://`/主机名形式的 `fin`/`jxdatamid`/zgrisk 直连（当前 `CustomIndexService.java:97`、`SingleModelServiceImpl.java:16` 旧点纳入 ACL 改造清单），统一经 `jxdatamid-acl`。

---

## 4. 统一缓存策略与跑批失效闭环规范

### 4.0 现状基线（源码实测）

- `limit_manage` 当前缓存实现：Spring Cache + **Hazelcast** 嵌入式集群（`application.yml:78-82` `spring.cache.type: hazelcast`，`hazelcast.yaml` 自定义 7 个缓存：`RULE_ELEMENT`、`RULE_SCENE`、`PERMIT_PACKAGE`、`SYS_ROLE_DEPLOY`、`PUBLIC`、`RECENT`、`DATA_DICT_FILTER`，准入/权限/字典类为主，部分 TTL 168 小时/780000 秒/5 分钟或永久）；`ehcache.xml`/`ehcache-cluster.xml` 仍保留（`appCache` TTL 3000s 等），属并行遗留配置。
- 业务层显式缓存极少：`DMClassInfoServiceImpl.java:679,1279` 对用户/产品权限使用 `@Cacheable(value=AuthConstant.AuthCache.SYSUSER)`；`RskSupervisionIndicatorService`、`RskSupervisionOverViewService` 仅通过 `CacheUtil.getDictCode` 读取字典（`RiskPerfCacheLoadService` 启动加载 `sys_para`/数据字典到 `appCache`）；UPMS 模块（`com.joyintech.jupiter.upms.service.impl.ModuleServiceImpl/SystemServiceImpl`）有 `@Cacheable/@CacheEvict` 权限缓存。
- 监控/业绩/压测高频查询（监管概览、指标列表、报告、压力测试报告、导出类）**目前基本无应用层结果缓存**，读操作重 SQL 直打 ClickHouse/关系库；无统一 Key 规范、无 `CacheEnvelope` 元数据、无跑批主动失效闭环；`CacheUtil` 的 `appCache`/`dictCache` 也没有与 `fin` 跑批/主数据更新联动。
- 因此本章建立目标缓存契约：统一组件可基于现有 Hazelcast（或迁 Redis/Caffeine 二级缓存，由部署模式决定），但禁止业务代码散用 `@Cacheable` 绕过缓存治理。

### 4.1 高频监控与复盘接口缓存清单

**缓存判定规则**：R1 读多写少且与用户无关（或仅按用户/租户/角色分区）才可共享缓存；R2 数据有明确“业务日期（平台日/报告日）”维度、当日跑批结束前可变 → 只允许短 TTL（≤60s）或标记 `volatile` 不缓存；R3 写操作实时生效的配置/状态/任务进度不可缓存；R4 含敏感字段（用户密码/密钥/未脱敏联系方式）禁止进共享缓存；R5 大数据量导出文件缓存放临时文件对象而不是内存缓存。

| 域 | 模块/接口族（实测路径/方法） | 读多写少/实时 | 可缓存性判定 | 建议 TTL/失效策略 |
|---|---|---|---|---|
| monitoring | `rsksupervisionoverview/RskSupervisionOverView/*` 概览/明细/分组/统计（`getRskOverViewResult`、`getRskDetailResult`、`getDimensionResultList`、`getPagePreStatistics`、`getPageRiskAppetiteDetails`、`portRiskDetails`、`selectIndCk`、`selectIndPg`、`getPortfolioIndicatorPG`） | 读多写少（ portfolios/日期筛选） | **可缓存**（结果型，按业务日期+维度条件） | 与跑批对齐：成功批次事件驱动 L1 失效；无事件时 TTL 5 min（历史业务日期可 1-6h）；分页键含 page/size/sort |
| monitoring | `rsksupervisionoverview` 写入口（`saveFoulDetail`、`saveAppetite`、`saveAppetiteFeedBack` 等） | 实时修改 | **不可缓存** | 提交成功后主动失效对应概览/详情缓存（按日期/组合范围） |
| monitoring | `rskSupervisionRiskAnalyze/RskSupervisionRiskAnalyze/*`（`findPage`、`selectForPageMx/Fu/Nx`、`selectIndName`、`selectGroupName`、`export`） | 读多写少（分析查询/导出） | 分析结果可短缓存；下拉/指标名可独立长缓存 | 查询结果 TTL 60s-5min 或按日期事件失效；`selectIndName`/`selectGroupName` 字典类 TTL 30min + 配置写失效 |
| monitoring | `superVisionIndicator/RskSupervisionIndicator/*`（`selectForPage`、`getIndicatorList`、`getIndicatorParamList`、`getAllPortfolioBySort`、`allDict`、`getInitParamMap*`、`playOrstop`/`insert`/`update`/`delete` 写） | 读多写少 + 写少 | 读接口可缓存；写接口不可缓存 | 指标定义/列表 TTL 10-15min + `superviseindicator` 写后 L1 失效；`allDict`/`getInitParamMap*` TTL 30-60min（字典版本失效） |
| monitoring | `portfolioindicator/RskSupervisionPortfPoint/*`（`getTreeIndicatorByIndType`、`selectTableIndForPage`、`selectForPage`、`queryRelatedIndList`、`selectPortElementForPage`、`selectPortfolioBag` 等） | 读多写少 | **可缓存**（产品包/关联指标查询） | TTL 5-15min；配置写后失效；`getInitParamMap*` TTL 30min |
| monitoring | `rskportautorelatepoint/RskPortAutoRelatePoint/*`（`getRuleName`、`selectForPage`、`findPage`、`findAllInt`、`relateAutoRuleIndicator`）与 `rsksupervisionindicatorparam/*`（`searchForPage`、`getInitParamMap*`） | 读多写少 | **可缓存**（规则列表/参数列表/下拉） | 规则/参数 TTL 5-15min；`getInitParamMap*` 30-60min；规则保存/刷新（`getRefreshAllRules`、`insert/updateRule`、`saveSql`）后 L1 失效 |
| monitoring | `supervisionIndividuation/*`（`findListForSpecial`、`findCustomizedItem`、`getInitParamMap*`） | 读为主、配置写少 | 可缓存 | TTL 5-15min；条件插入（`insertCondition*`）后 L1 失效 |
| monitoring | `rsksupervisionrectification/*`（`getAllRectification`、`selectRectificationDetail` 等）与 `riskmonitorlog/info/*`（`selectRiskMonitorLogById`、`selectRiskMonitorLogBackById`） | 读少/按详情点击 | 可短缓存；详情类可不缓存或 TTL 60s | 写（save/update/delete/import）成功后 L1 失效 |
| monitoring | `threelist/info/*`、`threelist/summary/*`、`threeCount/*`（`queryInfoPage`、`querySummaryPage`、`selectPage`、`selectThreeCountPage`） | 读多写少 | 可缓存（明细/汇总分页） | TTL 60s-5min 或跑批事件失效；`updateThree*`/`insertRiskLog`/`importTemplate` 写后失效 |
| monitoring | `fivelevel/*`（`findPage`、`initSelectPage`、`findCheckPage`、`selectFiveLevelDict`、`getInitParamMap1`、`countReview`）及 `/interf/risk/getPubFiveRiskPage` | 读多写少但分类确认实时影响 | 列表/字典可短缓存；接口查询按日期 | `selectFiveLevelDict` 字典 30-60min；列表 TTL 1-5min；`batchConfirm`、`saveFiveLevelDivid`、`batchInsert`、`updateVal`、`updateBatchDate`、`saveDicts` 写后 L1 失效；对外 `/interf/risk/pubriskfive` 需幂等审计，不缓存敏感返回 |
| monitoring | `visualconfig/*`（`getConfigSql`、`getFieldByTable`、`checkNameExists`、`testConfigApi`） | 写少/开发配置类 | `getFieldByTable` 可长缓存（表字段元数据）；SQL 配置按 id 短缓存 | `getFieldByTable` TTL 1-6h（元数据事件失效）；`saveConfigApi`/`testConfigApi` 不缓存且写后失效监控参数缓存 |
| masterdata | `classinfo/dmclassinfo`（`dataModelAllList`、`dataModelAllListRoot`、`dataModelList`、`loadFieldDict`、`loadAstRuleByCode`、`getRuleMethod`、`getPortList`、`loadPortMapByCode` 等）、`classinfo/tableFieldMap`（`initRuleSettings`、`findFieldByAlias`） | 读极多写少（树、规则、字段映射） | **可缓存**（主数据读热点） | 分类树/规则/字段映射 TTL 10-30min；任何 `dataModeSaveOrUpdate`/`dataModeDelete`/`createAstRule`/`saveFieldRule`/`ruleCopy`/`dataRootMove` 写后按 `classId/ruleCode` L1 失效；字典 `loadFieldDict` 30-60min |
| masterdata | `labelSystem/*`（`getLabelList`、`getLabelClassInfoByTypeName`、`getLabelCloud`、`getLabelAttribute`、`getListAttribute`、`loadPortMapByCode`、`getUserInfo`、`labelSearch`、`globalSearch`） | 读多写少 | 标签列表/属性可缓存；`getUserInfo` 按用户短缓存 | 列表/属性 TTL 5-15min；`editLabel*`/`delete*`/`batchAddLabel`/`addItem` 写后失效；`labelCalculate` 属于计算接口，按参数与业务日期缓存结果并受 fin 跑批事件失效 |
| masterdata | `portfolioInfo/DwdPortMgr/*`（`findPage`、`getInitParamMap1/2`、`selectGroupName`、`selectPortName`、`getInvestManagerName`、`getDepartmentName`、`getInstitutionName`、`getInstitution`、`getOutAssetId`、`getInvestmentPoolName`、`getBenchMarkName`、`findPortById`） | 读极多写少 | **可缓存**（产品主数据 + 全部下拉） | 下拉/字典 TTL 30-60min；列表/详情 TTL 5-15min；`insert/update/delete/updateValidStatus/deletePortById` 写后 L1 失效；CK 写走统一写入 SPI 并发布事件 |
| masterdata | `basedataconfig/*` 各子域（`benchmarkconfig/query*`、`benchmarkmanage/getAll*`、`customindex/queryCustomIndex*`、`customRate`、`investpool`、`orggroup`、`cardmanage` 读） | 读多写少（配置/字典） | **可缓存**（列表/下拉/初始化参数） | 配置 TTL 10-30min；保存/删除/刷新（`refreshBenchmarkConfig` 等）后 L1 失效；`queryBenchmarkConfigInfo` 如实时联动 `fin` 则改为短 TTL+任务事件 |
| masterdata | `assettarget/AssetTarget/*`（`findPage`、`getInitParam`、`getInform`、`selectCityCounty`、`selectTypeTwo`、`getInstitution*`、`getAstAllDicts`、`getLimitPtype`）、`assettargetredemption` 读、`curvemkt`（`getCurveNameSelect`、`getCurveList`）、`foreignderivative/*/query*`、`leadPersonInfo/getPerson`、`portbaseimport/portBaseExportTemplate` | 读多写少 | 列表/字典可缓存；导出模板可缓存（短） | 列表/字典 TTL 10-30min；主数据写后失效；行情曲线如实时更新按市场数据 TTL 1-5min 且受行情批次事件失效 |
| performance | `portfolioInfo/PtlReport/*`（`findIndexForPage`、`getTemplate`、`getTmplTagMonitor`）、`winRateAnalysis/getCfg`、`incomeDecompose/getMethods`、`competitiongroup/competitionGroup/*`（`dataModelAllList`、`queryPorts`、`getPtlDicts`、`editRule` 读） | 读多写少；`queryPorts` 重查询 | 模板/方法/配置可缓存；重查询结果短缓存 | 方法字典/模板 TTL 30-60min（各自写后失效）；`queryPorts`/`dataModelAllList` TTL 5-15min（配置 `createRule/editRule` 失效）；`findHisReportInfo` 历史报告按周期/日期缓存（只追加，可长 TTL，新报告保存后失效对应键） |
| stresstest | `stresstestconf/stReport/*`（`selectForPage`、`selectTestListMap`、`fuzzySelectScene`、`selectOverLimitPage`、`selectOverIndIdList`、`selectOverTmplIdList`、`getBasicIndicatorInfo`? 导出）；`stsceneconf/selectForPage`、`scenetemplate/get*`、`stliqcoef/findPage`、`paraConf/findPage`、`stclassinfo` 查询、`vartemplate/*` 查询 | 读多写少；依赖跑的测试状态 | 配置类可缓存；报告列表/超限结果需按 `testId`/任务终态缓存 | 配置类 TTL 10-30min（保存/删除后失效）；报告列表 TTL 30-60s 或 `STRESS_TEST/BATCH_SUCCEEDED` 事件失效；`handlerIndOverLimit` 结果按 `testId` 缓存直至新压测/删除事件 |
| stresstest | `stresstestmanage/CfaStress*/*`（`selectForPage`、`netDetailQuery`、`queryStresstestLogList` 等只读兼容） | 读多写少（旧版） | 过渡期仅允许短缓存；不新增缓存投入 | TTL ≤60s；不接新事件；旧版下线后一并删除 |
| stresstest | `riskfactorcalc/riskFactorCalcExport`、`stresstestconf/stReport/exportReport*`、`pyExport/*`、`modelItbDownload/*` | 读重、导出 | 导出结果（文件/数据）可按“参数摘要+用户+权限+数据版本”短缓存文件；不缓存原始大表 | 文件产物 TTL 24h（或下载任务完成后清理）；相同参数 30min 内复用文件路径并登记 `CacheEnvelope`；数据版本变化/跑批事件失效；导出过程不缓存半成品 |
| integration | `userDownloadTask/getCurrentUserDownloadProcess` | 实时进度/用户维度 | **不可共享缓存**（可每请求短 TTL≤2s 或无缓存） | 任务状态变化频繁，直接读任务表/内存进度；用户隔离 |
| platform-base | `basic` 登录/验证码/改密/健康检查、`sysOrgan/*` 读、`sysTableSort/*` 读、`pageTabCardTreeManage/*` 读、`searchCondition/*`、`panoramicview/preferencelists`、各模块 `getInitParamMap*`/`allDict`/`loadFieldDict`/下拉字典 | 会话/用户偏好/字典 | 验证码/登录不缓存；机构/字典/视图模板/用户偏好按用户或租户缓存 | 用户偏好按 `tenantId+userId` 缓存 TTL 10-30min（写后失效）；字典/视图模板 30-60min；验证码仅 Redis/短存储 60s 不共享 |

**明确不可缓存清单（不得配置任何共享缓存）**：登录/验证码/改密/会话、`getCurrentUserDownloadProcess` 任务进度、异步任务状态轮询（`stReport/handlerIndOverLimit` 中间态）、`getFile/download` 临时文件句柄、所有 POST/PUT/DELETE 写接口及其返回（`save*/update*/delete*/insert*/import*/batch*/playOrstop/refresh*`）、用户越权敏感数据（未按租户/用户分区）、`stresstestmanage` 旧版删除报告结果（`deleteStressTestReport` 接口本身无缓存）、`fivelevel` 实时分类确认结果（写后下一次读以新状态为准，可缓存但必须写后立即失效）。

### 4.2 缓存 Key 组成、TTL 与防穿透/击穿规范

**Key 统一格式（由统一缓存组件生成，业务代码不得自行拼字符串）**：

`{namespaceVersion}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}`

| 段 | 规则 | 示例（模式说明，非代码） |
|---|---|---|
| `namespaceVersion` | 缓存契约版本号（如 `v1`），结构变更升版本，旧键自然过期/按版本清理 | `v1` |
| `tenantId` | 租户/机构隔离 ID（多租户必填；单租户用固定值；禁止为空） | `t1001` |
| `domain` | 6 大域英文名或 `platform-base`，用于按域统计与失效 | `monitoring` |
| `cacheName` | 语义缓存名（如 `rs-overview`、`indicator-list`、`benchmark-tree`、`pyexport-result`），必须在缓存登记表白名单中 | `rs-overview` |
| `scope` | 业务范围：`global`/`user:{userId}`/`role:{roleId}`/`portfolio:{portId}`/`testId:{testId}` 等；用户私有偏好必须含 userId | `portfolio:P001` |
| `bizDateOrLatest` | 业务日期 `yyyy-MM-dd`（平台日/报告日）；无日期维度用 `latest`；范围查询按起止日期组合（`2026-01-01_2026-01-31`） | `2026-12-28` |
| `primaryKey` | 主实体/接口主键（如指标 ID、模板 ID、报告 ID、场景 ID）；分页/筛选列表用 `list` 占位 | `IND0001` |
| `paramDigest` | 规范化参数摘要：参数对象按 key 字典序排序、剔除 `null` 与空串、去除首尾空白、统一日期 `yyyy-MM-dd`、数值去科学计数/统一小数位、布尔小写、集合按稳定排序、排除分页/排序或纳入白名单后，对 UTF-8 规范串做 SHA-256 取前 16/32 hex（由统一组件实现，不记录原始敏感参数）。 | `a1b2c3d4e5f6...` |

**Key 规范化细则**：① 禁止把原始 SQL、用户输入拼接串、未排序 Map 直接入 Key；② 分页查询必须把 `pageNo/pageSize/sortField/sortOrder` 纳入摘要；③ 多值筛选 `in` 列表排序去重后入摘要；④ 含敏感字段（证件号、手机号、密钥）参数不入 digest（只入其业务键/哈希）；⑤ 用户私有数据必须 `scope=user:{userId}` 且鉴权校验在缓存前完成（防止越权命中）；⑥ 缓存值以 `CacheEnvelope` 包装：`{cacheKey, namespace, domain, bizDates[], tags[], modelRefs[], paramsDigest, createdAt, ttlSec, sourceVersion, epoch}`，用于 L1 精准失效与审计（与 03 号文档 6.3 一致）。

**TTL 策略总表**：

| 数据类别 | 典型缓存 | TTL | 刷新/失效 |
|---|---|---|---|
| 静态字典/元数据（下拉、字段字典、菜单/模板列表、方法字典、机构） | `allDict`/`getInitParamMap*`/`loadFieldDict`/`getFieldByTable`/`getMethods` | 30 min–6 h（字典/字段可 12–24h） | 字典/模板/元数据写操作后 L1 精准失效；版本号变更失效 |
| 主数据列表/树/配置（组合、资产、分类、基准、标签、曲线） | `MasterDataReadContract` 对应缓存 | 5–30 min | 主数据写后按实体+ID/范围 L1 失效；市场行情 1–5 min 或行情批次事件 |
| 高频监控/业绩查询结果（按业务日期） | 概览/明细/分析/报告模板结果 | 1–5 min；历史固化日期 1–6 h | `fin` 每日跑批/`ycbatch` 日终事件 L1/L2 失效；无事件短 TTL 兜底 |
| 压测配置/报告（按 testId） | `st_*` 配置、`stReport` 列表/超限结果 | 配置 10–30 min；报告 30–60 s 或 `testId` 终态事件 | `STRESS_TEST/BATCH_SUCCEEDED`/删除报告事件 L1 失效；压测运行中短 TTL |
| 导出/报告文件产物 | `pyExport`/`modelItbDownload`/`stReport/export*` | 24 h（临时文件）/默认 30 min 结果复用 | 任务完成/文件清理/用户删除；数据版本变化失效；磁盘配额淘汰 |
| 用户偏好/会话配置 | 表格列、查询条件、全景偏好、页签视图 | 10–30 min | 用户写后即时失效；按用户隔离 |
| 实时状态/进度/验证码 | 下载进度、任务状态、验证码 | ≤5 s 或仅短期存储 | 不共享缓存，状态直读 |
| 空结果/不存在对象（负缓存） | 任意查询的空结果 | 30–60 s | 写操作后按 key 失效；禁止长期缓存空结果防数据到达后长期不可见 |

**防缓存穿透/击穿/雪崩**：

1. **穿透**：请求参数先校验（必填、格式、白名单）后查缓存；不存在的对象写**短 TTL 负缓存（30–60s）**并记录布隆/集合过滤（如全量指标 ID、模板 ID 集合可预加载）；高频非法 Key 直接拒绝并限流。
2. **击穿**：同一 Key 并发回源采用 `singleflight`/互斥锁（进程内 + Hazelcast/Redis 分布式锁）只放行 1 个回源，其余等待或返回旧值；热点 Key 设逻辑过期（TTL 内 `CacheEnvelope.expireAt`，过期后异步回源，容忍短时旧值 `stale-while-revalidate` ≤60s）；批量缓存预热（启动/跑批完成后按 top 热点）。
3. **雪崩**：TTL 加 5%–15% 随机抖动；过期时间分散；大范围失效走“事件去抖 + 分批（每批 500 key/100ms 或按范围分片）”与 L2 带速率限制（同 namespace 5 分钟内最多 N 次）；Hazelcast 多节点下合理分区与备份副本；缓存不可用（Hazelcast 集群故障/失联）时降级直读 DB/CK 并限流保护，记录 `cache_epoch` 强一致兜底（L3，与 03 号文档 6.3 对齐）。
4. **大 Key/大对象**：导出/报告大结果不整块放内存缓存，存文件元数据/分页切片缓存；单值默认上限 1 MB（可配），超过自动旁路并告警；列表分页缓存每页独立 Key，禁止缓存全量列表再过滤。
5. **一致性**：缓存旁路（Cache-Aside）写路径统一“先写 DB → 提交后失效/更新缓存（先删后下次回源）”；禁止在事务提交前删缓存后旧值回填；缓存删除失败重试 + 写 `cache_epoch` 版本；跨域读契约缓存由 owner 决定数据版本，消费方缓存不得长于 owner 版本。
6. **可观测性**：统一指标 `cache.hit/miss/load.duration/eviction/error`、按 `domain/cacheName/tenant` 维度、慢回源（>1s）告警、命中率目标：字典/元数据 ≥95%，主数据 ≥85%，监控结果类 ≥70%，核心概览 P95 响应 ≤500ms（命中时 ≤50ms）。

### 4.3 数据变更 → 缓存主动失效触发矩阵（全写入口闭环）

**统一通道**：所有写路径在**事务提交后**发布领域事件（本地 outbox 表 + MQ/事件总线，至少一次投递，消费端按 `eventId` 幂等），事件体统一含：`eventId`、`eventType`、`source`、`tenantId`、`domain`、`bizDates[]`、`affectedTables/Models/Indicators[]`、`primaryKeys/scope`、`occurredAt`、`partialSuccess`、`operator`（脱敏）、`schemaVersion`。缓存管理组件订阅事件，按 `CacheEnvelope` 索引执行 L1/L2/L3 失效（规则引用 03 号文档 6.3）。

| 写入口/变更源（实测） | 触发事件（建议 eventType/state） | 影响的业务域/数据范围 | 必须失效的缓存（L1 优先） | 说明/兜底 |
|---|---|---|---|---|
| **ETL 插件入库**（`jxdatamid` ETL 插件流水线/`adapter`/`dcm` 调度入库；`jxdatamid` 中 `EtlPipeline` 插件与 `jxd_*`/`dwd_*`/`tag_*` 落表） | `ETL/PLUGIN_LOAD/SUCCEEDED` / `PARTIAL` / `FAILED` | 按插件配置产出的 `affectedTables` + `bizDates` + 数据源/模型标签 | ① `midApiCache`、`treeNodeListCache`、`treeNodeTimeSeqCache`（jxdatamid 侧，若涉及）；② 对应域查询缓存（按表→模型/F→缓存名映射表）；③ `ext_tool/clear_cache` 指定 Python 缓存名；`PARTIAL` 仅 L1 已知范围或 L3 epoch | 插件需声明输出表与日期粒度；未声明按 L2 全量并告警；禁止以“表名全量 purge”代替范围 |
| **`fin` 每日 DWD→TAG 跑批**（`fin_indicators` `job_conf.json` 43 个 job，经 `jxdatamid` dcm/`API` 调度） | `FIN/DWD2TAG/BATCH_SUCCEEDED` / `FAILED` / `TIMED_OUT` / `CANCELLED` | `affectedBusinessDates=平台日/指定日期`；`affectedTables`（如 `tag_ptl_fin_daily`、`tag_ptl_perform_daily`、`tag_ptl_risk_daily`、`tag_ptl_performance_*`、`tag_ast_*`、`tag_st_*`、`tag_*` 结果表，完整映射见 03 号文档附录 A）→ 影响 domain-performance/monitoring/stresstest 相应查询缓存与模型 | ① monitoring：概览 (`getRskOverViewResult`/`getRskDetailResult`)、风险分析、三单、五级（若依赖 TAG 表）对应日期/范围；② performance：报告模板/历史报告/业绩结果（`TAG_PTL_*` 相关）；③ stresstest：`tag_st_*` 读模型；④ `midApiCache` 按模型-表血缘与 `CacheEnvelope.bizDates` 交集；⑤ `treeNodeListCache/treeNodeTimeSeqCache`；⑥ Python 内部缓存按 `cache_name_list` 清理（`fin` 明确返回） | 成功才失效，失败/超时不失效仅告警；`PARTIAL` 按已知范围 L1 + 标记数据不可信 + 告警；`batch_platform_date` 平台日推进另发 `PLATFORM/DATE_ADVANCED` → 全量 `cache_epoch` 自增并广播；无范围 L2 限流 |
| **`fin` 压测执行/重算跑批**（`st`/`st_test` notebook、`fin` `stress_test`/`stress_test_base` 等；`stt_stress_test`/`st_stress_scene`/`tag_st_*`/`tag_zjxh*` 落表） | `STRESS_TEST/BATCH_SUCCEEDED` / `FAILED` / `CANCELLED`（带 `testId`、`testType`、`client`） | domain-stresstest（压测报告/超限/压力测试详情）+ 依赖 `testId` 的导出结果 | ① `stresstestconf/stReport/*` 该 `testId` 的报告列表/超限查询/导出文件；② `stresstestmanage` 旧版只读缓存（若有）；③ 若同 `testId` 重跑覆盖：旧 `testId` 范围 L1 失效；④ `CacheEnvelope` tag=`testId:{id}` 精准清理 | `testId` 隔离；`stt_stress_test.EXE_STATUS='02'` 期间查询只给短 TTL（≤5s）或透传；失败不失效成功数据；部分写入按 `partialSuccess` L1 + 告警 |
| **`ycbatch`/`fxjx_batch` 日终风险试算/指标批处理**（`RiskTrialDayEndTask`、`SYS_BATCH_*`、批处理写 `li_isup_point_val`/`li_isup_point_det_val`/`li_isup_log`） | `YCBATCH/RISK_TRIAL_DAYEND/BATCH_SUCCEEDED` / `FAILED`（`instanceId`→`SYS_BATCH_EXEC_INFO.EXECUTE_DATE`，`jobType`） | monitoring（`li_isup_point_val`/`li_isup_point_det_val` 依赖的监管概览/分析/预警/报告）、可能影响 performance 报告 | ① `rskoverview` 概览/明细/统计；② `rsksupervisionriskanalyze` 分析结果；③ `riskmonitorlog` 相关统计（若依赖结果表）；④ `panoramicview` 若读 `li_isup_point_val`；⑤ `midApiCache` 由 `li_isup_*` 血缘映射的模型/API 条目；⑥ `li_isup_point_val` 结果缓存按 `PLATE_DATE`/组合/指标范围 L1 | Writer 吞异常的历史点须由回调生产者标记 `partialSuccess`；`LI_ISUP_LOG` 失败不影响成功事件但需告警；`fxjx_batch` 经 `/sysBatchApi` 触发的日终与内部风险试算同规则 |
| **`fxjx_batch` 批处理任务状态/元数据变更**（`sysBatchApi` 触发、任务配置保存、`SYS_BATCH_EXEC_INFO` 状态变更） | `YCBATCH/TASK_SUBMITTED|STARTED|ENDED|FAILED`、`YCBATCH/CONFIG_CHANGED` | 集成/压测/监控中依赖任务状态或配置的查询缓存 | 任务状态类缓存（进度/执行列表）按 `instanceId` 失效；配置类缓存 L1 或短 TTL | 任务进度 SSE/轮询缓存 TTL≤2s，不以事件逐条刷业务大缓存直至终态 |
| **主数据手工修改：`classinfo`**（`/dmclassinfo/dataModeSaveOrUpdate|dataModeDelete|dataRootMove|dataRootCopy|ruleCopy|createAstRule|delPortMap|createPortMap`；`/tableFieldMap/saveFieldRule`；底层写 `cjc_class_info*`/`cjc_class_astrule*`/`cjc_class_info_map`/`sys_field_mapper`/`dwd_ind_label_cfg`） | `MASTERDATA/CLASS_CHANGED`（`classId`、`ruleCode`、`affectedTables`、`parentPath`） | domain-masterdata 分类树/规则/字段映射/下拉；consumers：all domains 字典下拉、监控指标分类、压测资产类别 | ① 分类树/列表/规则缓存（`dmclassinfo`、`loadAstRuleByCode`、`getRuleMethod`、`getPortList`、`loadPortMapByCode`、类名下拉）；② `allDict`/`getInitParamMap*` 中依赖 `classInfo` 的缓存；③ `stresstestconf/stclassinfo`、`stliqcoef/getStClassInfo` 等分类下拉缓存；④ `CacheEnvelope` tags=`classCode/ruleCode` | 同事务提交后发事件；多实体批量保存合并为一个事件（去抖 500ms）；`competitiongroup`/`labelsystem` 写入收口到本入口后同样触发此事件 |
| **主数据手工修改：`labelsystem`**（`/labelSystem/editLabel*|deleteLabel*|batchAddLabel|addItem|editLabelGroup|deleteLabelGroup`） | `MASTERDATA/LABEL_CHANGED`（labelId/labelGroupId/scope） | 标签列表/标签云/属性缓存、依赖标签的监控/业绩查询 | `labelSystem` 标签列表/树/属性/标签云；`stresstestconf` 依赖标签的指标模板缓存；`CacheEnvelope` tags=`labelId` | `labelCalculate` 等计算类结果按参数摘要缓存，受 `fin` 批次和标签定义变更双重失效 |
| **主数据手工修改：`basedataconfig`**（`benchmarkconfig/saveBenchmarkScheme|updateBenchmarkScheme|deleteBenchmarkScheme|saveBenchmarkEffectiveDate|deleteBenchmarkEffectiveDate|saveBenchmarkConfig|refreshBenchmarkConfig`；`benchmarkmanage/insert|delete|update|moveBenchmark`；`customindex/insert|update|delete*`；`customRate` 写；`investpool` 写；`orggroup` 写；`cardmanage` 写） | `MASTERDATA/BENCHMARK_CHANGED`、`CUSTOM_INDEX_CHANGED`、`CUSTOM_RATE_CHANGED`、`INVEST_POOL_CHANGED`、`ORG_GROUP_CHANGED`、`CARD_CONFIG_CHANGED` | 主数据配置缓存 + performance 报告基准/自定义指数/竞争组缓存 + monitoring 下拉/自定义指标 + stress `stliqcoef`/情景配置依赖 | 对应配置列表/详情/下拉；`queryBenchmark*`/`getBenchmark*`/`getAllBenchmarkKind`/`getCustomIndexList`/`getCurve*` 等；`CacheEnvelope` tags=`schemeId/indexCode/groupId/cardId`；若 `refreshBenchmarkConfig` 触发重新计算/外部模型刷新，另发模型缓存清理 | 删除类操作同样发布事件（携带被删 ID）；`benchmarkconfig/refreshBenchmarkConfig` 若启动异步重算，则终态再由任务事件二次失效；`customindex` 若调用 Python `calc_port_risk_attr_analysis`，按 03 号文档纳入 ACL 并受结果事件失效 |
| **主数据手工修改：`assettarget`/`assettargetredemption`/`portfolioinfomgr`/`curvemkt`/`foreignderivative`/`leadperson`/`portbaseimport`**（各 Controller `insert/update/delete/save*/importData/updateValidStatus/...`；写 `dwd_ast_info`/`dwd_ast_open_plan`/`dwd_ptl_info`/`tag_ptl_info`/`dwd_mkt_curve*`/`tag_foreign_*`/`lead_person_deploy`） | `MASTERDATA/ASSET_CHANGED`、`MASTERDATA/PORTFOLIO_CHANGED`、`MARKET/CURVE_CHANGED`、`MASTERDATA/IMPORT_COMPLETED`（导入任务完成） | `dwd_ast_info`/`dwd_ptl_info` 读模型及所有依赖缓存（monitoring 概览/分析、performance 报告、stresstest 资产/组合下拉、integration 导出结果） | 按 `assetId`/`portId`/`curveId` tag 失效：① 组合/资产详情与列表；② `selectGroupName`/`selectPortName` 等所有下拉；③ `rsksupervisionoverview`/`portfolioindicator` 等组合维度查询缓存；④ 导出文件缓存（同参数结果）；⑤ `midApiCache` 相关模型 | `portbaseimport/importData` 走导入任务事件 `IMPORT_COMPLETED`（含受影响 portId 列表/批次）；`fivelevel` 的 CK 写入收口后由 owner 发布 `ASSET_CHANGED`，不再双写；CK 写经统一写入 SPI 在同一 outbox 事务内记录 |
| **主数据手工修改：`curvemkt`/`foreignderivative`/`leadperson`/`systemorgan`/`userscaleconfig`/`competitiongroup`**（各保存/删除/规则创建） | 按实体事件 `MASTERDATA/CURVE_CHANGED`、`MASTERDATA/ORG_CHANGED`、`PERFORMANCE/COMPETITION_GROUP_CHANGED`、`PERFORMANCE/USER_SCALE_CHANGED` | 对应域列表/下拉/规则计算缓存 | 相关列表/详情/下拉按 ID 失效；`competitiongroup` 规则变更影响 `queryPorts`/`dataModelAllList` 与报告同业对比缓存；`systemorgan` 影响机构下拉缓存 | 事件 payload 含变更前后 ID/范围；`systemorgan` 若涉及组织权限变更需联动 UPMS 认证缓存失效（`@CacheEvict` 等价） |
| **监控配置手工修改：`superviseindicator`/`portfolioindicator`/`rskportautorelatepoint`/`rsksupervisionindicatorparam`/`supervisionindividuation`/`visualconfig`/`rskSpecificAssetType`/`rsksupervisionrectification`**（`insert/update/delete/playOrstop/saveSql/updateFixRecode/insertCondition*/save...`） | `MONITORING/INDICATOR_CHANGED`、`MONITORING/PORTFOLIO_INDICATOR_CHANGED`、`MONITORING/RULE_CHANGED`、`MONITORING/INDICATOR_PARAM_CHANGED`、`MONITORING/INDIVIDUATION_CHANGED`、`MONITORING/SPECIFIC_ASSET_TYPE_CHANGED`、`MONITORING/RECTIFY_CHANGED` | 监控配置/指标/规则/参数缓存、预览/计算结果缓存、报告模板缓存（若引用指标） | ① 指标列表/详情/指标组/参数（缓存 tag `indicatorId`/`paramId`）；② 规则/规则指标/参数池（tag `ruleId`）；③ 组合指标关联/产品包（tag `portId`/`packageId`）；④ 个性化条件（tag `indId`）；⑤ `visualconfig` 保存后失效对应参数 SQL 配置缓存；⑥ `midApiCache` 中引用指标 ID 的模型/API（按血缘） | 规则/指标批量导入（`batch*`）合并事件；`getRefreshAllRules` 触发刷新后重新计算的结果缓存按 owner 返回值失效；`playOrstop` 影响指标计算范围，需发布带生效日期的事件 |
| **监控业务写入：`rsksupervisionoverview`/`riskmonitorlog`/`threelist`/`fivelevel`**（`saveFoulDetail`/`saveAppetite*`/`updateRiskMonitorLog*`/`deleteRiskMonitorLog`/`updateThree*`/`insertRiskLog`/`batchConfirm`/`saveFiveLevelDivid`/`batchInsert`/`updateVal`/`saveDicts` 等） | `MONITORING/OVERVIEW_DATA_CHANGED`、`MONITORING/RISK_LOG_CHANGED`、`MONITORING/THREE_LIST_CHANGED`、`MONITORING/FIVE_CLASSIFY_CHANGED` | 对应模块读写模型（overview 结果、日志、三单汇总/明细、五级分类页面/结果、对外查询） | ① overview 概览/详情/统计（按版本/日期）；② 风险监控日志详情/回溯缓存；③ 三单分页/汇总/计数缓存；④ 五级分类分页/字典/复查计数（字典写 `saveDicts` 需清字典缓存）；⑤ `/interf/risk` 对外查询若缓存需按企业/日期失效 | 写操作后立即 L1；若写入触发 `fxjx_batch`/`fin` 重算（如五级），重算终态再按结果事件二次失效；`riskmonitorlog` 与 `rsksupervisionoverview` 写 `tag_risk_manager_feedback_his` 收口后由 owner 单一事件；缓存负值避免长时间挡住新告警 |
| **业绩域配置写入：`ptlreport`/`ptlwinrateanalysis`/`incomeDecompose`（无写）/`competitiongroup`/`userscaleconfig`**（`savePtlReport`/`deletePtlReport`/`saveTemplate`/`deleteTemplate`/`saveTmplTagMonitor`/`savePtlCfg`/`updateCfg`/`createRule`/`editRule`/`update` 等） | `PERFORMANCE/REPORT_TEMPLATE_CHANGED`、`PERFORMANCE/WINRATE_CFG_CHANGED`、`PERFORMANCE/COMPETITION_GROUP_CHANGED`、`PERFORMANCE/USER_SCALE_CHANGED` | 模板/报告历史/配置/重查询缓存 | 对应模板/配置/列表缓存按 `templateId`/`cfgId`/`ruleId` tag 失效；`savePtlReport` 新增/修改后失效 `findHisReportInfo` 对应报告与列表缓存；模板变更失效依赖该模板的报告查询/导出缓存 | 模板指标变更若导致报告重算，由异步任务事件二次失效；模板列表/详情可短缓存 |
| **压测配置写入：`stresstestconf` 全部写接口**（`stsceneconf/save|copy|delete|importTemplate`；`scenetemplate/saveOrUpdate|delete|copySceneTemplate|handleTmplIndLimit`；`stliqcoef/save*/update*/delete*/batchSave*/coefficientImport`；`paraConf/save|update|delete`；`vartemplate/create|update|delete|setDefault`；`stind/save|update|delete`；`stcustomtag/saveOrUpdateTagInfo|deleteTagInfo`；`stclassinfo/deleteClassInfoRootNode`；`stReport/deleteStressTestReport|saveStHisSceneParam`；`stressTestExecute/execute`；`stindtemplate/saveTmplInd`） | `STRESS_TEST/CONFIG_CHANGED`、`STRESS_TEST/REPORT_DELETED`、`STRESS_TEST/EXECUTE_REQUESTED`；`execute` 终态走 `STRESS_TEST/BATCH_SUCCEEDED` | 压测配置（情景/模板/流动性系数/参数/变量/指标/自定义标签/分类）相关缓存 + 报告/超限查询缓存 + 导出结果缓存 | ① 各配置列表/详情按 `sceneId/tmplId/coefId/paramId/varId/indId/tagId` L1 失效；② `deleteStressTestReport` 发 `REPORT_DELETED`（`testId`+受影响表/日期），失效报告列表/详情/超限/导出缓存；③ `execute` 提交后仅使该任务/场景列表短缓存失效，终态 `BATCH_SUCCEEDED` 再 L1 失效；④ 旧版 `stresstestmanage` 只读缓存同步按 `testId` 失效 | `stresstestmanage` 旧接口如 `deleteStressTestReport` 过渡期写入/删除仍由 ACL 包装发同类事件；配置多表事务提交后合并事件（500ms 去抖） |
| **压测旧版写入/删除（冻结）**：`stresstestmanage`（`CfaStressSetting001/save|delete`、`CrdRisksExecute001/setex`） | `STRESS_TEST/LEGACY_CHANGED`（仅过渡期，带 `testId`/`sceneId`） | 旧压测配置/报告只读缓存 | 旧版页面缓存按 `sceneId`/`testId` 失效；新压测 `ST_*` 不依赖旧表（除 `stt_stress_test` 读模型，需同步失效 `stReport` 中 `testId` 缓存） | 批次 4 前只做事件兜底，冻结新增写入；`CrdRisksExecute001` 无 try/catch/回调，过渡期若保留需统一经 ACL 状态机与回调 |
| **集成域导入/导出/下载写入**（`pyExport` 导出生成文件/任务、`modelItbDownload/*` 写 `user_download_task`、`portbaseimport/importData`、`itbDownload` 删除/下载、`websocket` 只读、对外 `/interf/risk/returnmsg`） | `INTEGRATION/DOWNLOAD_TASK_CHANGED`、`INTEGRATION/EXPORT_COMPLETED`、`MASTERDATA/IMPORT_COMPLETED`（转主数据命令） | 下载任务进度/文件元数据缓存、导出结果复用缓存、主数据导入结果 | ① `user_download_task` 任务进度缓存按 `taskId`/`userId` 失效（不共享）；② 导出文件复用缓存按 `paramsDigest` 失效/用户清理；③ `portbaseimport` 经主数据命令触发 `PORTFOLIO_CHANGED`；④ `/interf/risk/returnmsg` 回传后触发五级分类相关缓存失效（对外状态变更） | 对外接口必须幂等键/签名/审计，回传结果入 outbox 触发监控域失效；导出文件不长期占内存缓存 |
| **平台底座/用户偏好写入**（`basic` 登录/改密/卡片面板保存/删除/订阅、`systemorgan/*`、`systablesort/save|resetColumns`、`viewsetting/tabRelease|deleteRelease` 等、`searchCondition/saveRecordInfo`、`panoramicview` 偏好保存、`visualconfig/checkNameExists` 等） | `PLATFORM/CARD_PANEL_CHANGED`、`PLATFORM/ORG_CHANGED`、`PLATFORM/USER_PREF_CHANGED`、`PLATFORM/USER_AUTH_CHANGED` | 平台卡片/视图/机构/用户偏好/认证缓存、消费方下拉缓存（机构/用户） | ① 卡片/面板/订阅缓存按 `cardId/panelId`；② `viewsetting` 发布/删除 → 页签视图模板缓存；③ `systablesort`/`searchCondition`/`panoramicview` 按 `tenantId+userId+page` 用户隔离键失效；④ `systemorgan` 变更 → 机构树/下拉 + UPMS 认证缓存联动；⑤ 认证/权限按 UPMS 现有 `@CacheEvict` + 事件同步 | 用户偏好写后立即失效（可精确 key）；认证缓存不进入业务共享缓存；密码/验证码不缓存 |
| **`msgnotification`（非活跃）** | 不接入新的失效闭环；下线确认后删除其缓存/定时任务/表 | — | 删除前如有残留缓存直接清理 | 审计已判定无前端引用，仅权限种子；人工确认后按批次 1 处置 |
| **平台日推进 / 系统参数变更** | `PLATFORM/DATE_ADVANCED`、`PLATFORM/SYS_PARA_CHANGED` | 全局业务日期依赖缓存、系统参数缓存 | ① 平台日推进：`cache_epoch` 全局自增 / 广播失效所有 `bizDateOrLatest` 为 `latest` 的缓存条目，触发按新日期回源；② 系统参数变更：`appCache` 中 `SYS_PARA_KEY`、`dictCache` 全量重建并通知各节点 | 与 `fin` `batch_platform_date` 事件联动；系统参数仅系统管理员配置页可写；升级事件带 bump 版本号，避免节点时钟不一致 |
| **`fin` 元数据刷新/模型-API保存**（`jxdatamid` `model_to_ind_funcs`、`apiManage` 保存/删除/`flushApiCache`、`ext_tool/clear_cache`） | `METADATA/MODEL_CHANGED`、`METADATA/API_CHANGED`、`PYTHON/CACHE_CLEAR` | `jxdatamid` 模型/API 元数据缓存 + Python 内部算子缓存 + 业务域基于模型的查询缓存 | ① `midApiCache` 按 `apiName/modelCode` 精准失效（替代旧全量 `flushApiCache`）；② `treeNodeListCache`/`treeNodeTimeSeqCache` 按模型影响范围；③ `ext_tool/clear_cache` 按 `cache_name_list`；④ 业务域缓存 `CacheEnvelope.modelRefs` 匹配则 L1 失效 | 与 03 号文档第 6 章事件口径一致；无范围/刷新失败走 L2 限流或 L3 epoch 并告警 |

**失效执行与闭环要求**：

- **顺序与事务**：所有写接口必须“DB 事务提交成功 → 写本地 outbox → 事件投递 → 缓存失效”；事务回滚不得发失效事件（防无效穿透）；禁止在事务内直接删缓存后由并发读回填旧值（使用延迟双删或 `CacheEnvelope.version` 校验）。
- **幂等与可追溯**：消费端按 `eventId` 去重；记录 `cache_invalidation_log(eventId, cacheKeys, level, result, latency)` 保留 ≥180 天；L2/L3 级失效必须告警并记录原因。
- **降级兜底**：事件总线/缓存组件不可用时，写 `cache_epoch`（按 namespace/domain 自增），读缓存前比对 epoch 不匹配即视为未命中；同时写告警并限流重试（与 03 号文档 6.3 L3 一致）。
- **缓存预热**：每日 `fin`/`ycbatch` 成功事件后可异步预热高频概览/报告首屏缓存（按 Top N 组合/指标），预热失败不影响主流程；平台日推进后重新按新日期预热。

### 4.4 验收清单（Task-0.4 冻结门禁）

| # | 验收项 | 通过标准（必须全部满足） |
|---|---|---|
| A1 | 43 模块归域零遗漏 | 1.2 表 43 行与 `limit_manage/api` 目录逐一对应（脚本比对输出 0 差异）；非活跃 2 模块处置有签字确认 |
| A2 | 依赖环清零 | 批次 1-4 各阶段 ArchUnit/Maven 依赖检测 0 环；`risk-platform-base` 对业务模块 import 数=0；`domain-stresstest` 对其他域 controller/mapper import 数=0 |
| A3 | 表主权唯一 | 17 张多写表 + 资产级双写点全部完成收口或有经批准的双写开关与截止日期；新域 Mapper XML 写目标表全部在域白名单内（CI 检查 0 违规） |
| A4 | `fxjx_base` 瘦身 | 291 个死 Mapper 不进入新域；143 张疑似死表完成“静态+动态 SQL 审计+DBA 确认”归档评审记录；45 张活跃表以本域最小字段重建而非复制 base Mapper |
| A5 | 跨域契约 | `MasterDataReadContract`、`MonitoringReadContract`、`PerformanceReadContract`、`StresstestReadContract`、`PlatformSpi` 全部发布 v1 且覆盖率 100%（现状跨模块 import 边均有对应契约引用点或已消除） |
| A6 | 缓存清单落地 | 4.1 表内每个热点查询接口均标注缓存策略；不可缓存清单接口无缓存注解/缓存写入；缓存 Key 100% 由统一组件生成、含租户与业务日期；无敏感信息进 Key/Value |
| A7 | 失效闭环演练 | 6 类演练全部通过且无手工清缓存：① `fin` 跑批成功/失败/部分；② `ycbatch` 日终；③ 压测完成/删除报告；④ 主数据（分类/标签/组合/基准/资产）手工修改；⑤ 监控/业绩配置修改；⑥ 平台日推进；事件→失效延迟 P95 ≤2s（大范围 L2 除外） |
| A8 | 防穿透/击穿/雪崩 | 压测（热点 Key 并发 1000 QPS）无缓存击穿（单 key 回源仅 1 次/过期窗口），空值负缓存生效；Hazelcast 单节点故障时降级可读且 `cache_epoch` 兜底生效；无缓存雪崩（过期分散抖动） |
| A9 | 可观测与运维 | 缓存命中率/回源耗时/失效率/eviction 指标接入监控大盘，按域统计；告警阈值生效；缓存维护手册（Key 规范/TTL 审批/紧急清理/降级开关）归档 |

---

## 附录 A：活跃实体/Mapper 引用矩阵（模块 → 引用清单，扫描实测）

> 口径：仅统计 `fxjx_base/entity`（564）与 `fxjx_base/dao`（357 Mapper）中被 `limit_manage`/`fxjx_batch`/`fxjx_common`/`jxdatamid`/`adapter` 非 base 文件引用的项；同一简单类名可能多处引用（引用次数合计 166 实体/72 Mapper 次，去重后 126 实体/66 Mapper）；`limit_manage:other` 含测试代码不视作活跃业务模块。

**A.1 活跃实体引用矩阵（126 个唯一实体，166 条模块引用）**

- `api:assettarget`（2）：`DwdAstInfo`、`DwdAstInfoKey`
- `api:basedataconfig`（16）：`BenchmarkConfig`、`BenchmarkEffectiveDate`、`BenchmarkScheme`、`DwdAstRiskFreeRate`、`DwdBenchmarkKind`、`DwdMktBenchmark`、`DwdMktBenchmarkDet`、`DwdMktIndex`、`DwdMktIndexMember`、`DwdMktIndexQuote`、`DwdMktRate`、`DwdPtlGroup`、`DwdPtlGroupFund`、`DwdPtlInfo`、`InvestPoolListLog`、`PtlPortfolioAuthority`
- `api:basic`（4）：`PtlCardInfo`、`PtlPanelInfo`、`PtlPanelSubscriptInfo`、`SysUsers`
- `api:classinfo`（5）：`CjcClassAstrule`、`CjcClassAstruleSql`、`DwdIndLabelCfg`、`DwdPtlInfo`、`SysFieldMapper`
- `api:competitiongroup`（1）：`CjcClassAstruleSql`
- `api:fivelevel`（3）：`CjcClassAstruleSql`、`DwdAstInstitution`、`DwdHldDetail`
- `api:foreignderivative`（2）：`TagForeignDerivative`、`TagInternationalBusiness`
- `api:itbDownload`（1）：`SysPara`
- `api:labelsystem`（1）：`DwdPtlInfo`
- `api:leadperson`（1）：`LeadPersonDeploy`
- `api:msgnotification`（2）：`MsgIndThresholdSetWithBLOBs`、`MsgSendSituationWithBLOBs`
- `api:portfolioindicator`（5）：`LiPortfolioIndicator`、`LiPortfolioPackage`、`LiPortfolioPackageDtl`、`LiPtlParamPoolConfig`、`PtlPortfolio`
- `api:portfolioinfomgr`（2）：`DwdPtlInfo`、`DwdPtlInfoKey`
- `api:ptlreport`（2）：`PtlCardCommentInfo`、`PtlReportHisInfo`
- `api:pyExport`（1）：`DwdAstInstitution`
- `api:riskmonitorlog`（3）：`TagRiskManagerFeedbackHis`、`TagRiskMonitorFeedback`、`TagRiskMonitorLog`
- `api:rskSpecificAssetType`（1）：`LiSpecificAssetType`
- `api:rskportautorelatepoint`（6）：`LiIsupIndicator`、`LiPortfolioIndicator`、`LiRuleIndicator`、`LiRuleIndicatorKey`、`LiRuleInfo`、`LiRulePoolConfig`
- `api:rsksupervisionindicatorparam`（3）：`LiIsupFixRecode`、`LiIsupIndicatorPara`、`LiIsupIndicatorParaDtl`
- `api:rsksupervisionoverview`（3）：`LiIsupIndicator`、`LiIsupPointVal`、`TagRiskManagerFeedbackHis`
- `api:rsksupervisionrectification`（1）：`LiIsupRectify`
- `api:rsksupervisionriskanalyze`（3）：`DwdAstInfo`、`LiIsupIndicatorPara`、`LiIsupPointVal`
- `api:stresstestconf`（27）：`CjcClassInfo`、`CjcClassInfoMap`、`CjcLabelInfo`、`DwdPtlInfo`、`StClassInfo`、`StCustomTag`、`StInd`、`StIndSub`、`StIndTemplate`、`StIndTemplateMap`、`StIndTrend`、`StLiqCoef`、`StLiqCoefDtl`、`StLiqCoefDtlKey`、`StParaConf`、`StPortRedeemConf`、`StSceneConf`、`StSceneIndLimit`、`StSceneParaCusConf`、`StSceneTemplate`、`StSceneTemplateDtl`、`StStaticFactor`、`StStressScene`、`StVarTemplate`、`StVarTemplateConfig`、`TagZjxhbxFlow`、`TagZjxhbxPortfolio`
- `api:stresstestmanage`（14）：`SttFactor`、`SttScene`、`SttSceneFactor`、`SttSceneLmh`、`SttSceneSuit`、`SttSceneTips`、`SttStressIndicator`、`SttStressScene`、`SttStressTest`、`SttTestObj`、`TagZjxhbxFlow`、`TagZjxhbxPortfolio`、`TagZjxhbxStressTest`、`TagZjxjzxStressTest`
- `api:superviseindicator`（3）：`LiIsupIndicator`、`LiPortfolioPackage`、`LiPortfolioPackageDtl`
- `api:supervisionindividuation`（3）：`LiIndividConditionCustom`、`LiIndividConditionLine`、`LiIndividSpecialStage`
- `api:systablesort`（2）：`SysTableSort`、`SysTableSortKey`
- `api:threelist`（4）：`DwdAstInstitution`、`TagThreeListRisk`、`TagThreeRiskLog`、`TagThreeSummary`
- `api:visualconfig`（2）：`LiIsupIndicatorPara`、`LiIsupIndicatorParaDtl`
- `fxjx_batch`（28）：`DwdPtlInfo`、`DwdPtlInfoKey`、`IColBaseCond`、`LiIndividAssetDel`、`LiIndividCondition`、`LiIndividSpecialStage`、`LiIndividUnite`、`LiIndividUniteKey`、`LiIsupIndicator`、`LiIsupIndicatorParaDtl`、`LiIsupIndicatorParaDtlKey`、`LiIsupLog`、`LiIsupLogKey`、`LiIsupPointVal`、`LiIsupPointValKey`、`LiIsupPointValWithBLOBs`、`LiPortfolioIndicator`、`LiPortfolioIndicatorKey`、`LiPortfolioPackageDtl`、`LiPortfolioPackageDtlKey`、`LiPtlParamPoolConfig`、`LiPtlParamPoolConfigKey`、`LiRulePoolConfig`、`LiRulePoolConfigKey`、`SysPageDictlist`、`SysPageDictlistKey`、`SysPara`、`SysParaKey`
- `fxjx_common`（9）：`DwdPtlInfo`、`PtlCardInfo`、`PtlPanelInfo`、`SysDataRoleModule`、`SysDatadictListLink`、`SysPageCard`、`SysPageDictlist`、`SysPara`、`SysScriptLog`
- `jxdatamid`（2）：`CjcLabelAttrCfg`、`SysDate`
- `limit_manage:other`（4）：`LiIndividAssetDel`、`LiIndividSpecialStage`、`LiPortfolioPackageDtl`、`SttScriptLog`

**A.2 活跃 Mapper 引用矩阵（66 个唯一 Mapper，72 条模块引用；`limit_manage:other` 为测试代码，不计活跃）**

- `api:basedataconfig`（9）：`DwdBenchmarkKindMapper`、`DwdMktBenchmarkDetMapper`、`DwdMktIndexMapper`、`DwdMktIndexMemberMapper`、`DwdMktIndexQuoteMapper`、`DwdMktRateMapper`、`DwdPtlGroupFundMapper`、`DwdPtlGroupMapper`、`InvestPoolListLogMapper`
- `api:basic`（5）：`PtlCardInfoMapper`、`PtlPanelInfoMapper`、`PtlPanelSubscriptInfoMapper`、`SysPageCardMapper`、`SysUsersMapper`
- `api:classinfo`（3）：`CjcClassAstruleSqlMapper`、`DwdIndLabelCfgMapper`、`SysFieldMapper`
- `api:msgnotification`（2）：`MsgIndThresholdSetMapper`、`MsgSendSituationMapper`
- `api:portfolioindicator`（4）：`LiPortfolioIndicatorMapper`、`LiPortfolioPackageDtlMapper`、`LiPortfolioPackageMapper`、`LiPtlParamPoolConfigMapper`
- `api:portfolioinfomgr`（1）：`DwdPtlInfoMapper`
- `api:ptlreport`（2）：`PtlCardCommentInfoMapper`、`PtlReportHisInfoMapper`
- `api:rskSpecificAssetType`（1）：`LiSpecificAssetTypeMapper`
- `api:rskportautorelatepoint`（3）：`LiRuleIndicatorMapper`、`LiRuleInfoMapper`、`LiRulePoolConfigMapper`
- `api:rsksupervisionindicatorparam`（3）：`LiIsupFixRecodeMapper`、`LiIsupIndicatorParaDtlMapper`、`LiIsupIndicatorParaMapper`
- `api:rsksupervisionoverview`（1）：`LiIsupPointValMapper`
- `api:rsksupervisionrectification`（2）：`LiIsupRectifyDetMapper`、`LiIsupRectifyMapper`
- `api:stresstestconf`（14）：`CjcClassInfoMapMapper`、`CjcClassInfoMapper`、`CjcLabelInfoMapper`、`StClassInfoMapper`、`StCustomTagMapper`、`StIndMapper`、`StIndSubMapper`、`StIndTemplateMapMapper`、`StIndTemplateMapper`、`StIndTrendMapper`、`StLiqCoefMapper`、`StSceneTemplateDtlMapper`、`StSceneTemplateMapper`、`StStressSceneMapper`
- `api:stresstestmanage`（9）：`SttSceneFactorMapper`、`SttSceneLmhMapper`、`SttSceneMapper`、`SttSceneSuitMapper`、`SttSceneTipsMapper`、`SttStressIndicatorMapper`、`SttStressSceneMapper`、`SttStressTestMapper`、`SttTestObjMapper`
- `api:superviseindicator`（1）：`LiIsupIndicatorMapper`
- `api:supervisionindividuation`（3）：`LiIndividConditionCustomMapper`、`LiIndividConditionLineMapper`、`LiIndividSpecialStageMapper`
- `api:systablesort`（1）：`SysTableSortMapper`
- `api:threelist`（1）：`DwdAstInstitutionMapper`
- `api:visualconfig`（2）：`LiIsupIndicatorParaDtlMapper`、`LiIsupIndicatorParaMapper`
- `fxjx_batch`（1）：`LiIsupLogMapper`
- `fxjx_common`（3）：`PtlCardInfoMapper`、`PtlPanelInfoMapper`、`SysPageCardMapper`
- `limit_manage:other`（1）：`LiIsupLogMapper`

## 附录 B：死实体完整清单（438 个，按类名前缀分组）

**B.1 无任何 base 外引用的实体类（438 个；含 152 个 `*Key`/`*WithBLOBs` 辅助类，按类名前缀分组）**

- **Dwd**（78）：`DwdAccCoa`,`DwdAccCoaKey`,`DwdAccValtable`,`DwdAccValtableSum`,`DwdAccValtableSumKey`,`DwdAccVoucher`,`DwdAstAmp`,`DwdAstBond`,`DwdAstBondParty`,`DwdAstBondPartyKey`,`DwdAstCalcRule`,`DwdAstCalcRuleKey`,`DwdAstCfPlan`,`DwdAstCfPlanKey`,`DwdAstCj`,`DwdAstDate`,`DwdAstDeposit`,`DwdAstExePlan`,`DwdAstExePlanKey`,`DwdAstFund`,`DwdAstFundManager`,`DwdAstFundManagerKey`,`DwdAstFutures`,`DwdAstInstitutionTmp`,`DwdAstLcHolderShareTest`,`DwdAstLcHolderShareTestKey`,`DwdAstOption`,`DwdAstProj`,`DwdAstRepo`,`DwdAstStock`,`DwdAstStockKey`,`DwdBrinsonData`,`DwdHldDetailKey`,`DwdHldSummary`,`DwdHldSummaryKey`,`DwdMktBenchmarkQuote`,`DwdMktBenchmarkQuoteKey`,`DwdMktBond`,`DwdMktBondAmount`,`DwdMktBondAmountKey`,`DwdMktBondKey`,`DwdMktBondMarket`,`DwdMktBondMarketKey`,`DwdMktCalendar`,`DwdMktCurve`,`DwdMktCurveQuote`,`DwdMktCurveQuoteKey`,`DwdMktExrate`,`DwdMktExrateKey`,`DwdMktFund`,`DwdMktFundDerive`,`DwdMktFundDeriveKey`,`DwdMktFundKey`,`DwdMktFundMarket`,`DwdMktFundMarketKey`,`DwdMktFundStructure`,`DwdMktFundStructureKey`,`DwdMktFundSuspension`,`DwdMktFundSuspensionKey`,`DwdMktIndexQuoteKey`,`DwdMktRateQuote`,`DwdMktRateQuoteKey`,`DwdMktRating`,`DwdMktRatingKey`,`DwdMktStock`,`DwdMktStockKey`,`DwdMktStockYield`,`DwdMktStockYieldKey`,`DwdPtlFee`,`DwdPtlFeeKey`,`DwdPtlGroupFundKey`,`DwdPtlOpenPlan`,`DwdPtlOpenPlanKey`,`DwdTaHolderShare`,`DwdTaHolderShareKey`,`DwdTmpNbpj`,`DwdTmpNbpjKey`,`DwdTrnTrade`
- **Tag**（69）：`TagAccountingInfo`,`TagAccountingInfoTmp`,`TagAstBond`,`TagAstBondFx`,`TagAstBondFxKey`,`TagAstBondKey`,`TagAstCj`,`TagAstCjKey`,`TagAstDeposit`,`TagAstDepositKey`,`TagAstEstate`,`TagAstEstateKey`,`TagAstFb`,`TagAstFbKey`,`TagAstFund`,`TagAstFundKey`,`TagAstFutures`,`TagAstFuturesKey`,`TagAstLc`,`TagAstLcKey`,`TagAstRepo`,`TagAstRepoKey`,`TagAstStock`,`TagAstStockKey`,`TagAstStockMkt`,`TagAstStockMktKey`,`TagHoldingDaily`,`TagMktIndexMember`,`TagMktIndexMemberKey`,`TagPerformBrinsonPtl`,`TagPerformBrinsonSector`,`TagPerformBrinsonSectorKey`,`TagPerformCampisiBond`,`TagPerformCampisiBondKey`,`TagPerformCampisiPtl`,`TagPerformCampisiPtlKey`,`TagPerformClPtl`,`TagPerformClPtlKey`,`TagPerformHmPtl`,`TagPerformHmPtlKey`,`TagPerformTmPtl`,`TagPerformTmPtlKey`,`TagPtlExceededIndDaily`,`TagPtlExceededIndDailyKey`,`TagPtlFinDaily`,`TagPtlFinDailyKey`,`TagPtlGroup`,`TagPtlGroupFund`,`TagPtlGroupFundKey`,`TagPtlGroupKey`,`TagPtlInfo`,`TagPtlInfoKey`,`TagPtlPerformDaily`,`TagPtlPerformDailyCopy`,`TagPtlPerformDailyCopyKey`,`TagPtlPerformDailyKey`,`TagPtlPerformanceBrinson`,`TagPtlPerformanceBrinsonKey`,`TagPtlPerformanceRank`,`TagPtlPerformanceRankKey`,`TagPtlRiskDaily`,`TagPtlRiskDailyKey`,`TagPtlSectorBrinson`,`TagPtlSectorBrinsonKey`,`TagTradeBondCampisi`,`TagZjxhbxFlowKey`,`TagZjxhbxPortfolioKey`,`TagZjxhbxStressTestKey`,`TagZjxjzxStressTestKey`
- **Stt**（58）：`SttCalcInput`,`SttCalcInputKey`,`SttCalcModel`,`SttDataReady`,`SttElement`,`SttElementAttr`,`SttElementAttrKey`,`SttExtConfig`,`SttFactorCalcStr`,`SttFactorExt`,`SttFactorExtKey`,`SttFactorMutex`,`SttFactorMutexKey`,`SttFactorStatic`,`SttFactorStaticKey`,`SttFactorSuit`,`SttFactorTips`,`SttFactorTipsKey`,`SttFileTmpl`,`SttGrpLayering`,`SttGrpLayeringKey`,`SttInddataLmh`,`SttIndicator`,`SttIndicatorSuit`,`SttMapping`,`SttMappingDet`,`SttModelInd`,`SttModelIndKey`,`SttModelInput`,`SttModelInputKey`,`SttObject`,`SttObjectAttr`,`SttObjectAttrKey`,`SttObjectConattr`,`SttObjectConattrKey`,`SttObjectGrp`,`SttObjectRela`,`SttObjectRelaKey`,`SttSceneCurve`,`SttSceneCurveKey`,`SttSceneData`,`SttSceneDataKey`,`SttSceneFtrtips`,`SttSceneMatrixAdd`,`SttSceneMatrixAddKey`,`SttSceneTipsKey`,`SttSceneView`,`SttStatElement`,`SttStressInddata`,`SttStressLayering`,`SttStressLayeringKey`,`SttStressSceneKey`,`SttStressSuit`,`SttStressTips`,`SttStressTipsKey`,`SttStressTmpl`,`SttStressView`,`SttTestObjKey`
- **Flow**（31）：`FlowAutoPlan`,`FlowDeploy`,`FlowEvent`,`FlowNode`,`FlowNodeEvent`,`FlowNodeKey`,`FlowNodePower`,`FlowNodePowerKey`,`FlowNodePowerPlan`,`FlowNodePowerPlanKey`,`FlowNodeRoam`,`FlowNodeRoamKey`,`FlowPlan`,`FlowProcess`,`FlowProcessDeal`,`FlowProcessDealKey`,`FlowProcessHis`,`FlowProcessHisKey`,`FlowProcessKey`,`FlowProcessNextDeal`,`FlowProcessNextDealKey`,`FlowProcessOaDeal`,`FlowProcessOaDealKey`,`FlowProcessTask`,`FlowProcessTaskHis`,`FlowProcessTaskHisKey`,`FlowProcessTaskKey`,`FlowSublicense`,`FlowSublicenseDetail`,`FlowTaskCountersign`,`FlowTaskCountersignKey`
- **Jxd**（25）：`JxdBatchClusterListener`,`JxdBatchJobs`,`JxdBatchJobsExec`,`JxdBatchJobsExecDay`,`JxdBatchJobsPlan`,`JxdBatchJobsPlanMap`,`JxdBatchJobsValid`,`JxdBldTs`,`JxdDataFileTpl`,`JxdDataSource`,`JxdDataWareInfo`,`JxdFieldDict`,`JxdFieldDictKey`,`JxdInterfacelog`,`JxdInterfacesource`,`JxdInterfacesourceTmp`,`JxdJobsCron`,`JxdJobsCronGrpMap`,`JxdJobsDisDetail`,`JxdJobsDisGrp`,`JxdJobsDisInf`,`JxdJobsDisParams`,`JxdJobsValidMap`,`JxdJobsValidResult`,`JxdJobsValidResultDetail`
- **Jxu**（21）：`JxuCronJobCfg`,`JxuDatadict`,`JxuDatadictList`,`JxuHolidayls`,`JxuHolidaysd`,`JxuHolidaysdAaa`,`JxuHolidaysdAaaTmp`,`JxuMsglog`,`JxuPreverify`,`JxuRoletype`,`JxuRoletyperolegroupmap`,`JxuSeqGen`,`JxuSysDate`,`JxuUserhispwd`,`JxuUserloginhis`,`JxuUseroprulemap`,`JxuUserrole`,`JxuUserrolegroup`,`JxuUserrolegroupmap`,`JxuUsers`,`JxuVerifyconfig`
- **Inf**（20）：`InfBokPositionPrdfee`,`InfBokValTableData`,`InfBokValbalTableStatus`,`InfBokValbalTableStatusKey`,`InfFinProduct`,`InfFinTradeProduct`,`InfFinTradeProductKey`,`InfNsbInfo`,`InfNsfInfo`,`InfPtlPortfolioValuation`,`InfPtlPortfolioValuationKey`,`InfPtlSecValution`,`InfPtlSecValutionKey`,`InfSecInfo`,`InfTrdFinProductBarter`,`InfTrdFinProductBarterKey`,`InfTrdProductDeal`,`InfTrdProductDealAdd`,`InfTrdTradeFeeDetail`,`InfTrdTradeFeeDetailKey`
- **Qrtz**（20）：`QrtzBlobTriggers`,`QrtzBlobTriggersKey`,`QrtzCalendars`,`QrtzCalendarsKey`,`QrtzCronTriggers`,`QrtzCronTriggersKey`,`QrtzFiredTriggers`,`QrtzFiredTriggersKey`,`QrtzJobDetails`,`QrtzJobDetailsKey`,`QrtzLocksKey`,`QrtzPausedTriggerGrpsKey`,`QrtzSchedulerState`,`QrtzSchedulerStateKey`,`QrtzSimpleTriggers`,`QrtzSimpleTriggersKey`,`QrtzSimpropTriggers`,`QrtzSimpropTriggersKey`,`QrtzTriggers`,`QrtzTriggersKey`
- **Rsk**（20）：`RskIsupLog`,`RskIsupLogKey`,`RskValtblAssetSub`,`RskValtblAssetSubKey`,`RskValtblAssetSubMap`,`RskValtblAssetSubMapDtl`,`RskValtblAssetSubMapDtlKey`,`RskValtblPrtBotassetMap`,`RskValtblPrtBotassetMapKey`,`RskValtblPrtImpMap`,`RskValtblStructMap`,`RskValtblStructMapDtl`,`RskValtblStructMapDtlKey`,`RskValtblSubject`,`RskValtblSubjectKey`,`RskValtblSumAssetSub`,`RskValtblSumAssetSubKey`,`RskValtblSumsubMap`,`RskValtblSumsubMapDtl`,`RskValtblSumsubMapDtlKey`
- **Adpt**（18）：`AdptAdapter`,`AdptAdaptercolconfig`,`AdptAdaptermsgcolmap`,`AdptAdapteruniquerun`,`AdptBasicdataset`,`AdptDatasetcoltemp`,`AdptDatasource`,`AdptDisDataReady`,`AdptExpfileSeq`,`AdptFilebackuprecord`,`AdptInterfacecolconfig`,`AdptInterfacelog`,`AdptInterfacemsgcolmap`,`AdptInterfaceparamslastmax`,`AdptInterfacesource`,`AdptJobsExecute`,`AdptMsglog`,`AdptUniondataset`
- **Cjc**（14）：`CjcAstTypenameMap`,`CjcAstTypenameMapKey`,`CjcClassAstruleLogic`,`CjcClassAstruleSqlKey`,`CjcClassDataRole`,`CjcClassDataUser`,`CjcClassIndexLogic`,`CjcClassIndexMap`,`CjcClassReportMap`,`CjcLabelCfg`,`CjcLabelInfoBs`,`CjcLabelParamsCtrl`,`CjcLabelSatField`,`CjcView`
- **Sys**（11）：`SysDataRoleModuleKey`,`SysDatadict`,`SysDatadictList`,`SysDatadictListKey`,`SysDatadictListLinkKey`,`SysDateKey`,`SysFieldMapperKey`,`SysPageCardWithBLOBs`,`SysPageElement`,`SysPageElementKey`,`SysUploadFileInfo`
- **Ptl**（9）：`PtlCurrentCardFormCols`,`PtlCurrentCardFormColsWithBLOBs`,`PtlPortfolioAuthorityKey`,`PtlReportHisInfoKey`,`PtlSecValution`,`PtlSecValutionKey`,`PtlUserPort`,`PtlUserPortKey`,`PtlUserTabRel`
- **Li**（8）：`LiIsupFixRecodeKey`,`LiIsupPointDetVal`,`LiIsupPointDetValKey`,`LiIsupPointDetValWithBLOBs`,`LiIsupRectifyDet`,`LiMstBankNetvalue`,`LiRulePortfolio`,`LiRulePortfolioKey`
- **Batch**（6）：`BatchJobExecution`,`BatchJobExecutionContext`,`BatchJobExecutionParams`,`BatchJobInstance`,`BatchStepExecution`,`BatchStepExecutionContext`
- **Mst**（4）：`MstBusinessIdRule`,`MstIndexComponent`,`MstIndexComponentKey`,`MstIndexInfo`
- **St**（4）：`StIndTemplateMapKey`,`StSceneIndLimitKey`,`StSceneParaCusConfKey`,`StSceneTemplateDtlKey`
- **Msg**（3）：`MsgIndThresholdSet`,`MsgSendSituation`,`MsgSendSituationKey`
- **Asset**（2）：`AssetTargetDb`,`AssetTargetDbKey`
- **Pl**（2）：`PlTargetDb`,`PlTargetDbKey`
- **Stl**（2）：`StlFinProductAcct`,`StlFinProductAcctKey`
- **Target**（2）：`TargetDetail`,`TargetDetailKey`
- **Trd**（2）：`TrdProductDeal`,`TrdProductDealAdd`
- **Ads**（1）：`AdsBondRateChange`
- **Ast**（1）：`AstRplInfo`
- **Doc**（1）：`DocChangeInfo`
- **Fin**（1）：`FinSpecificAssetsLiquidity`
- **Jxp**（1）：`JxpJobLog`
- **Pa**（1）：`PaPtlPortfolio`
- **Sams**（1）：`SamsDict`
- **Scene**（1）：`Scene`
- **Sequence**（1）：`SequenceGeneratorTable`

## 附录 C：死 Mapper 与死表清单（291 个基础 Mapper 及其对应表）

**C.1 死 Mapper 完整清单（291 个，按前缀分组）**

**死 Mapper 清单（291 个，按前缀分组；不在任何非 `fxjx_base` 文件/XML 中被引用）**

- **Dwd**（50）：`DwdAccCoaMapper`、`DwdAccValtableMapper`、`DwdAccValtableSumMapper`、`DwdAccVoucherMapper`、`DwdAstAmpMapper`、`DwdAstBondMapper`、`DwdAstBondPartyMapper`、`DwdAstCalcRuleMapper`、`DwdAstCfPlanMapper`、`DwdAstCjMapper`、`DwdAstDateMapper`、`DwdAstDepositMapper`、`DwdAstExePlanMapper`、`DwdAstFundManagerMapper`、`DwdAstFundMapper`、`DwdAstFuturesMapper`、`DwdAstInfoMapper`、`DwdAstInstitutionTmpMapper`、`DwdAstLcHolderShareTestMapper`、`DwdAstOptionMapper`、`DwdAstProjMapper`、`DwdAstRepoMapper`、`DwdAstRiskFreeRateMapper`、`DwdAstStockMapper`、`DwdBrinsonDataMapper`、`DwdHldDetailMapper`、`DwdHldSummaryMapper`、`DwdMktBenchmarkMapper`、`DwdMktBenchmarkQuoteMapper`、`DwdMktBondAmountMapper`、`DwdMktBondMapper`、`DwdMktBondMarketMapper`、`DwdMktCalendarMapper`、`DwdMktCurveMapper`、`DwdMktCurveQuoteMapper`、`DwdMktExrateMapper`、`DwdMktFundDeriveMapper`、`DwdMktFundMapper`、`DwdMktFundMarketMapper`、`DwdMktFundStructureMapper`、`DwdMktFundSuspensionMapper`、`DwdMktRateQuoteMapper`、`DwdMktRatingMapper`、`DwdMktStockMapper`、`DwdMktStockYieldMapper`、`DwdPtlFeeMapper`、`DwdPtlOpenPlanMapper`、`DwdTaHolderShareMapper`、`DwdTmpNbpjMapper`、`DwdTrnTradeMapper`
- **Stt**（40）：`SttCalcInputMapper`、`SttCalcModelMapper`、`SttDataReadyMapper`、`SttElementAttrMapper`、`SttElementMapper`、`SttExtConfigMapper`、`SttFactorCalcStrMapper`、`SttFactorExtMapper`、`SttFactorMapper`、`SttFactorMutexMapper`、`SttFactorStaticMapper`、`SttFactorSuitMapper`、`SttFactorTipsMapper`、`SttFileTmplMapper`、`SttGrpLayeringMapper`、`SttInddataLmhMapper`、`SttIndicatorMapper`、`SttIndicatorSuitMapper`、`SttMappingDetMapper`、`SttMappingMapper`、`SttModelIndMapper`、`SttModelInputMapper`、`SttObjectAttrMapper`、`SttObjectConattrMapper`、`SttObjectGrpMapper`、`SttObjectMapper`、`SttObjectRelaMapper`、`SttSceneCurveMapper`、`SttSceneDataMapper`、`SttSceneFtrtipsMapper`、`SttSceneMatrixAddMapper`、`SttSceneViewMapper`、`SttScriptLogMapper`、`SttStatElementMapper`、`SttStressInddataMapper`、`SttStressLayeringMapper`、`SttStressSuitMapper`、`SttStressTipsMapper`、`SttStressTmplMapper`、`SttStressViewMapper`
- **Tag**（39）：`TagAccountingInfoMapper`、`TagAccountingInfoTmpMapper`、`TagAstBondFxMapper`、`TagAstBondMapper`、`TagAstCjMapper`、`TagAstDepositMapper`、`TagAstEstateMapper`、`TagAstFbMapper`、`TagAstFundMapper`、`TagAstFuturesMapper`、`TagAstLcMapper`、`TagAstRepoMapper`、`TagAstStockMapper`、`TagAstStockMktMapper`、`TagHoldingDailyMapper`、`TagMktIndexMemberMapper`、`TagPerformBrinsonPtlMapper`、`TagPerformBrinsonSectorMapper`、`TagPerformCampisiBondMapper`、`TagPerformCampisiPtlMapper`、`TagPerformClPtlMapper`、`TagPerformHmPtlMapper`、`TagPerformTmPtlMapper`、`TagPtlExceededIndDailyMapper`、`TagPtlFinDailyMapper`、`TagPtlGroupFundMapper`、`TagPtlGroupMapper`、`TagPtlInfoMapper`、`TagPtlPerformDailyCopyMapper`、`TagPtlPerformDailyMapper`、`TagPtlPerformanceBrinsonMapper`、`TagPtlPerformanceRankMapper`、`TagPtlRiskDailyMapper`、`TagPtlSectorBrinsonMapper`、`TagTradeBondCampisiMapper`、`TagZjxhbxFlowMapper`、`TagZjxhbxPortfolioMapper`、`TagZjxhbxStressTestMapper`、`TagZjxjzxStressTestMapper`
- **Jxd**（24）：`JxdBatchClusterListenerMapper`、`JxdBatchJobsExecDayMapper`、`JxdBatchJobsExecMapper`、`JxdBatchJobsMapper`、`JxdBatchJobsPlanMapMapper`、`JxdBatchJobsPlanMapper`、`JxdBatchJobsValidMapper`、`JxdBldTsMapper`、`JxdDataFileTplMapper`、`JxdDataSourceMapper`、`JxdDataWareInfoMapper`、`JxdFieldDictMapper`、`JxdInterfacelogMapper`、`JxdInterfacesourceMapper`、`JxdInterfacesourceTmpMapper`、`JxdJobsCronGrpMapMapper`、`JxdJobsCronMapper`、`JxdJobsDisDetailMapper`、`JxdJobsDisGrpMapper`、`JxdJobsDisInfMapper`、`JxdJobsDisParamsMapper`、`JxdJobsValidMapMapper`、`JxdJobsValidResultDetailMapper`、`JxdJobsValidResultMapper`
- **Jxu**（21）：`JxuCronJobCfgMapper`、`JxuDatadictListMapper`、`JxuDatadictMapper`、`JxuHolidaylsMapper`、`JxuHolidaysdAaaMapper`、`JxuHolidaysdAaaTmpMapper`、`JxuHolidaysdMapper`、`JxuMsglogMapper`、`JxuPreverifyMapper`、`JxuRoletypeMapper`、`JxuRoletyperolegroupmapMapper`、`JxuSeqGenMapper`、`JxuSysDateMapper`、`JxuUserhispwdMapper`、`JxuUserloginhisMapper`、`JxuUseroprulemapMapper`、`JxuUserroleMapper`、`JxuUserrolegroupMapper`、`JxuUserrolegroupmapMapper`、`JxuUsersMapper`、`JxuVerifyconfigMapper`
- **Adpt**（18）：`AdptAdapterMapper`、`AdptAdaptercolconfigMapper`、`AdptAdaptermsgcolmapMapper`、`AdptAdapteruniquerunMapper`、`AdptBasicdatasetMapper`、`AdptDatasetcoltempMapper`、`AdptDatasourceMapper`、`AdptDisDataReadyMapper`、`AdptExpfileSeqMapper`、`AdptFilebackuprecordMapper`、`AdptInterfacecolconfigMapper`、`AdptInterfacelogMapper`、`AdptInterfacemsgcolmapMapper`、`AdptInterfaceparamslastmaxMapper`、`AdptInterfacesourceMapper`、`AdptJobsExecuteMapper`、`AdptMsglogMapper`、`AdptUniondatasetMapper`
- **Cjc**（14）：`CjcAstTypenameMapMapper`、`CjcClassAstruleLogicMapper`、`CjcClassAstruleMapper`、`CjcClassDataRoleMapper`、`CjcClassDataUserMapper`、`CjcClassIndexLogicMapper`、`CjcClassIndexMapMapper`、`CjcClassReportMapMapper`、`CjcLabelAttrCfgMapper`、`CjcLabelCfgMapper`、`CjcLabelInfoBsMapper`、`CjcLabelParamsCtrlMapper`、`CjcLabelSatFieldMapper`、`CjcViewMapper`
- **Inf**（14）：`InfBokPositionPrdfeeMapper`、`InfBokValTableDataMapper`、`InfBokValbalTableStatusMapper`、`InfFinProductMapper`、`InfFinTradeProductMapper`、`InfNsbInfoMapper`、`InfNsfInfoMapper`、`InfPtlPortfolioValuationMapper`、`InfPtlSecValutionMapper`、`InfSecInfoMapper`、`InfTrdFinProductBarterMapper`、`InfTrdProductDealAddMapper`、`InfTrdProductDealMapper`、`InfTrdTradeFeeDetailMapper`
- **Rsk**（12）：`RskIsupLogMapper`、`RskValtblAssetSubMapDtlMapper`、`RskValtblAssetSubMapMapper`、`RskValtblAssetSubMapper`、`RskValtblPrtBotassetMapMapper`、`RskValtblPrtImpMapMapper`、`RskValtblStructMapDtlMapper`、`RskValtblStructMapMapper`、`RskValtblSubjectMapper`、`RskValtblSumAssetSubMapper`、`RskValtblSumsubMapDtlMapper`、`RskValtblSumsubMapMapper`
- **Qrtz**（11）：`QrtzBlobTriggersMapper`、`QrtzCalendarsMapper`、`QrtzCronTriggersMapper`、`QrtzFiredTriggersMapper`、`QrtzJobDetailsMapper`、`QrtzLocksMapper`、`QrtzPausedTriggerGrpsMapper`、`QrtzSchedulerStateMapper`、`QrtzSimpleTriggersMapper`、`QrtzSimpropTriggersMapper`、`QrtzTriggersMapper`
- **St**（7）：`StLiqCoefDtlMapper`、`StParaConfMapper`、`StPortRedeemConfMapper`、`StSceneConfMapper`、`StSceneIndLimitMapper`、`StSceneParaCusConfMapper`、`StStaticFactorMapper`
- **Batch**（6）：`BatchJobExecutionContextMapper`、`BatchJobExecutionMapper`、`BatchJobExecutionParamsMapper`、`BatchJobInstanceMapper`、`BatchStepExecutionContextMapper`、`BatchStepExecutionMapper`
- **Li**（6）：`LiIndividAssetDelMapper`、`LiIndividConditionMapper`、`LiIndividUniteMapper`、`LiIsupPointDetValMapper`、`LiMstBankNetvalueMapper`、`LiRulePortfolioMapper`
- **Ptl**（6）：`PtlCurrentCardFormColsMapper`、`PtlPortfolioAuthorityMapper`、`PtlPortfolioMapper`、`PtlSecValutionMapper`、`PtlUserPortMapper`、`PtlUserTabRelMapper`
- **Sys**（6）：`SysDatadictListLinkMapper`、`SysDatadictListMapper`、`SysDatadictMapper`、`SysDateMapper`、`SysParaMapper`、`SysScriptLogMapper`
- **Mst**（3）：`MstBusinessIdRuleMapper`、`MstIndexComponentMapper`、`MstIndexInfoMapper`
- **Trd**（2）：`TrdProductDealAddMapper`、`TrdProductDealMapper`
- **Ads**（1）：`AdsBondRateChangeMapper`
- **Asset**（1）：`AssetTargetDbMapper`
- **Ast**（1）：`AstRplInfoMapper`
- **Fin**（1）：`FinSpecificAssetsLiquidityMapper`
- **Jxp**（1）：`JxpJobLogMapper`
- **Pa**（1）：`PaPtlPortfolioMapper`
- **Pl**（1）：`PlTargetDbMapper`
- **Sams**（1）：`SamsDictMapper`
- **Scene**（1）：`SceneMapper`
- **Sequence**（1）：`SequenceGeneratorTableMapper`
- **Stl**（1）：`StlFinProductAcctMapper`
- **Target**（1）：`TargetDetailMapper`

**C.2 死 Mapper 对应但表仍活跃（45 张，被本模块自有 XML/直写 SQL 访问；不进入归档，仅淘汰 base 生成 Mapper）**

| 表名 | 引用它的活跃模块/资产（实测 XML/CK） | 对应死 base Mapper |
|---|---|---|
| `CJC_AST_TYPENAME_MAP` | `classinfo` | `CjcAstTypenameMapMapper` |
| `CJC_CLASS_ASTRULE` | `classinfo、competitiongroup、labelsystem` | `CjcClassAstruleMapper` |
| `CJC_CLASS_ASTRULE_LOGIC` | `classinfo、competitiongroup、labelsystem` | `CjcClassAstruleLogicMapper` |
| `CJC_CLASS_DATA_ROLE` | `classinfo` | `CjcClassDataRoleMapper` |
| `CJC_CLASS_DATA_USER` | `classinfo、msgnotification、portfolioinfomgr、viewsetting` | `CjcClassDataUserMapper` |
| `CJC_CLASS_REPORT_MAP` | `classinfo` | `CjcClassReportMapMapper` |
| `CJC_VIEW` | `ptlreport` | `CjcViewMapper` |
| `DWD_AST_FUND_MANAGER` | `portfolioinfomgr、rsksupervisionriskanalyze` | `DwdAstFundManagerMapper` |
| `DWD_AST_INFO` | `assettarget、basedataconfig、classinfo、fivelevel、labelsystem、portfolioinfomgr、rskSpecificAssetType、rsksupervisionoverview、rsksupervisionriskanalyze、stresstestconf、threelist、viewsetting` | `DwdAstInfoMapper` |
| `DWD_AST_RISK_FREE_RATE` | `basedataconfig` | `DwdAstRiskFreeRateMapper` |
| `DWD_MKT_BENCHMARK` | `basedataconfig、portfolioinfomgr` | `DwdMktBenchmarkMapper` |
| `DWD_MKT_BENCHMARK_QUOTE` | `basedataconfig` | `DwdMktBenchmarkQuoteMapper` |
| `DWD_MKT_CURVE` | `basedataconfig、curvemkt、stresstestconf、stresstestmanage` | `DwdMktCurveMapper` |
| `DWD_MKT_CURVE_QUOTE` | `curvemkt、stresstestconf、stresstestmanage` | `DwdMktCurveQuoteMapper` |
| `DWD_PTL_OPEN_PLAN` | `portfolioinfomgr` | `DwdPtlOpenPlanMapper` |
| `DWD_VAL_DETAIL` | `assettarget、fivelevel、labelsystem、rsksupervisionoverview、rsksupervisionriskanalyze、threelist` | `DwdHldDetailMapper` |
| `JXD_FIELD_DICT` | `classinfo、labelsystem` | `JxdFieldDictMapper` |
| `LI_INDIVID_CONDITION` | `fxjx_batch` | `LiIndividConditionMapper` |
| `LI_ISUP_POINT_DET_VAL` | `fxjx_batch、rsksupervisionoverview、rsksupervisionriskanalyze` | `LiIsupPointDetValMapper` |
| `MST_INDEX_INFO` | `fxjx_common` | `MstIndexInfoMapper` |
| `PA_PTL_PORTFOLIO` | `stresstestmanage` | `PaPtlPortfolioMapper` |
| `PTL_PORTFOLIO` | `fxjx_common、stresstestmanage` | `PtlPortfolioMapper` |
| `STT_FACTOR` | `stresstestmanage` | `SttFactorMapper` |
| `STT_FACTOR_STATIC` | `stresstestmanage` | `SttFactorStaticMapper` |
| `STT_FACTOR_TIPS` | `stresstestmanage` | `SttFactorTipsMapper` |
| `STT_INDICATOR` | `stresstestmanage` | `SttIndicatorMapper` |
| `STT_STRESS_TIPS` | `stresstestmanage` | `SttStressTipsMapper` |
| `STT_STRESS_TMPL` | `stresstestmanage` | `SttStressTmplMapper` |
| `ST_LIQ_COEF_DTL` | `stresstestconf` | `StLiqCoefDtlMapper` |
| `ST_PARA_CONF` | `stresstestconf` | `StParaConfMapper` |
| `ST_PORT_REDEEM_CONF` | `stresstestconf` | `StPortRedeemConfMapper` |
| `ST_SCENE_CONF` | `stresstestconf` | `StSceneConfMapper` |
| `ST_SCENE_IND_LIMIT` | `stresstestconf` | `StSceneIndLimitMapper` |
| `ST_SCENE_PARA_CUS_CONF` | `stresstestconf` | `StSceneParaCusConfMapper` |
| `ST_STATIC_FACTOR` | `stresstestconf` | `StStaticFactorMapper` |
| `SYS_DATADICT_LIST_LINK` | `assettarget、fxjx_common` | `SysDatadictListLinkMapper` |
| `SYS_PARA` | `fxjx_batch` | `SysParaMapper` |
| `SYS_SCRIPT_LOG` | `stresstestconf、stresstestmanage` | `SysScriptLogMapper` |
| `TAG_PTL_EXCEEDED_IND_DAILY` | `msgnotification` | `TagPtlExceededIndDailyMapper` |
| `TAG_PTL_FIN_DAILY` | `stresstestconf、stresstestmanage` | `TagPtlFinDailyMapper` |
| `TAG_PTL_INFO` | `labelsystem、portfolioinfomgr、stresstestconf` | `TagPtlInfoMapper` |
| `TAG_ZJXHBX_FLOW` | `stresstestconf、stresstestmanage` | `TagZjxhbxFlowMapper` |
| `TAG_ZJXHBX_PORTFOLIO` | `stresstestconf、stresstestmanage` | `TagZjxhbxPortfolioMapper` |
| `TAG_ZJXHBX_STRESS_TEST` | `stresstestconf、stresstestmanage` | `TagZjxhbxStressTestMapper` |
| `TAG_ZJXJZX_STRESS_TEST` | `stresstestconf、stresstestmanage` | `TagZjxjzxStressTestMapper` |

**C.3 死 Mapper 对应且仅 Java 字面量出现（3 张，需人工确认，不直接归档）**

`PL_TARGET_DB`、`SCENE`、`SYS_DATE`

**C.4 死 Mapper 对应但被其他资产引用（100 张，不是死表，随对应资产归属）**

**C.4 清单（100 张，按前缀分组）**

- **JXD**（21）：`JXD_BATCH_CLUSTER_LISTENER`,`JXD_BATCH_JOBS`,`JXD_BATCH_JOBS_PLAN`,`JXD_BATCH_JOBS_PLAN_MAP`,`JXD_BATCH_JOBS_VALID`,`JXD_BLD_TS`,`JXD_DATA_FILE_TPL`,`JXD_DATA_SOURCE`,`JXD_DATA_WARE_INFO`,`JXD_INTERFACELOG`,`JXD_INTERFACESOURCE`,`JXD_INTERFACESOURCE_TMP`,`JXD_JOBS_CRON`,`JXD_JOBS_CRON_GRP_MAP`,`JXD_JOBS_DIS_DETAIL`,`JXD_JOBS_DIS_GRP`,`JXD_JOBS_DIS_INF`,`JXD_JOBS_DIS_PARAMS`,`JXD_JOBS_VALID_MAP`,`JXD_JOBS_VALID_RESULT`,`JXD_JOBS_VALID_RESULT_DETAIL`
- **JXU**（19）：`JXU_CRON_JOB_CFG`,`JXU_DATADICT`,`JXU_DATADICT_LIST`,`JXU_HOLIDAYLS`,`JXU_HOLIDAYSD`,`JXU_MSGLOG`,`JXU_PREVERIFY`,`JXU_ROLETYPE`,`JXU_ROLETYPEROLEGROUPMAP`,`JXU_SEQ_GEN`,`JXU_SYS_DATE`,`JXU_USERHISPWD`,`JXU_USERLOGINHIS`,`JXU_USEROPRULEMAP`,`JXU_USERROLE`,`JXU_USERROLEGROUP`,`JXU_USERROLEGROUPMAP`,`JXU_USERS`,`JXU_VERIFYCONFIG`
- **ADPT**（18）：`ADPT_ADAPTER`,`ADPT_ADAPTERCOLCONFIG`,`ADPT_ADAPTERMSGCOLMAP`,`ADPT_ADAPTERUNIQUERUN`,`ADPT_BASICDATASET`,`ADPT_DATASETCOLTEMP`,`ADPT_DATASOURCE`,`ADPT_DIS_DATA_READY`,`ADPT_EXPFILE_SEQ`,`ADPT_FILEBACKUPRECORD`,`ADPT_INTERFACECOLCONFIG`,`ADPT_INTERFACELOG`,`ADPT_INTERFACEMSGCOLMAP`,`ADPT_INTERFACEPARAMSLASTMAX`,`ADPT_INTERFACESOURCE`,`ADPT_JOBS_EXECUTE`,`ADPT_MSGLOG`,`ADPT_UNIONDATASET`
- **DWD**（14）：`DWD_AST_BOND`,`DWD_AST_CF_PLAN`,`DWD_AST_DEPOSIT`,`DWD_AST_FUTURES`,`DWD_HLD_SUMMARY`,`DWD_MKT_BOND`,`DWD_MKT_BOND_MARKET`,`DWD_MKT_CALENDAR`,`DWD_MKT_FUND`,`DWD_MKT_FUND_MARKET`,`DWD_MKT_RATE_QUOTE`,`DWD_MKT_STOCK`,`DWD_PTL_FEE`,`DWD_TRN_TRADE`
- **QRTZ**（11）：`QRTZ_BLOB_TRIGGERS`,`QRTZ_CALENDARS`,`QRTZ_CRON_TRIGGERS`,`QRTZ_FIRED_TRIGGERS`,`QRTZ_JOB_DETAILS`,`QRTZ_LOCKS`,`QRTZ_PAUSED_TRIGGER_GRPS`,`QRTZ_SCHEDULER_STATE`,`QRTZ_SIMPLE_TRIGGERS`,`QRTZ_SIMPROP_TRIGGERS`,`QRTZ_TRIGGERS`
- **TAG**（8）：`TAG_AST_BOND_FX`,`TAG_MKT_INDEX_MEMBER`,`TAG_PERFORM_CAMPISI_BOND`,`TAG_PTL_GROUP`,`TAG_PTL_GROUP_FUND`,`TAG_PTL_PERFORM_DAILY`,`TAG_PTL_RISK_DAILY`,`TAG_TRADE_BOND_CAMPISI`
- **CJC**（6）：`CJC_CLASS_INDEX_LOGIC`,`CJC_CLASS_INDEX_MAP`,`CJC_LABEL_ATTR_CFG`,`CJC_LABEL_CFG`,`CJC_LABEL_PARAMS_CTRL`,`CJC_LABEL_SAT_FIELD`
- **JXP**（1）：`JXP_JOB_LOG`
- **PTL**（1）：`PTL_PORTFOLIO_AUTHORITY`
- **STT**（1）：`STT_SCRIPT_LOG`

**C.5 全工作区零引用疑似死表（143 张，待归档）**

**C.5 清单（143 张，按前缀分组）**

- **STT**（33）：`STT_CALC_INPUT`,`STT_CALC_MODEL`,`STT_DATA_READY`,`STT_ELEMENT`,`STT_ELEMENT_ATTR`,`STT_EXT_CONFIG`,`STT_FACTOR_CALC_STR`,`STT_FACTOR_EXT`,`STT_FACTOR_MUTEX`,`STT_FACTOR_SUIT`,`STT_FILE_TMPL`,`STT_GRP_LAYERING`,`STT_INDDATA_LMH`,`STT_INDICATOR_SUIT`,`STT_MAPPING`,`STT_MAPPING_DET`,`STT_MODEL_IND`,`STT_MODEL_INPUT`,`STT_OBJECT`,`STT_OBJECT_ATTR`,`STT_OBJECT_CONATTR`,`STT_OBJECT_GRP`,`STT_OBJECT_RELA`,`STT_SCENE_CURVE`,`STT_SCENE_DATA`,`STT_SCENE_FTRTIPS`,`STT_SCENE_MATRIX_ADD`,`STT_SCENE_VIEW`,`STT_STAT_ELEMENT`,`STT_STRESS_INDDATA`,`STT_STRESS_LAYERING`,`STT_STRESS_SUIT`,`STT_STRESS_VIEW`
- **DWD**（27）：`DWD_ACC_COA`,`DWD_ACC_VALTABLE`,`DWD_ACC_VALTABLE_SUM`,`DWD_ACC_VOUCHER`,`DWD_AST_AMP`,`DWD_AST_BOND_PARTY`,`DWD_AST_CALC_RULE`,`DWD_AST_CJ`,`DWD_AST_DATE`,`DWD_AST_EXE_PLAN`,`DWD_AST_FUND`,`DWD_AST_INSTITUTION_TMP`,`DWD_AST_LC_HOLDER_SHARE_TEST`,`DWD_AST_OPTION`,`DWD_AST_PROJ`,`DWD_AST_REPO`,`DWD_AST_STOCK`,`DWD_BRINSON_DATA`,`DWD_MKT_BOND_AMOUNT`,`DWD_MKT_EXRATE`,`DWD_MKT_FUND_DERIVE`,`DWD_MKT_FUND_STRUCTURE`,`DWD_MKT_FUND_SUSPENSION`,`DWD_MKT_RATING`,`DWD_MKT_STOCK_YIELD`,`DWD_TA_HOLDER_SHARE`,`DWD_TMP_NBPJ`
- **TAG**（24）：`TAG_ACCOUNTING_INFO`,`TAG_ACCOUNTING_INFO_TMP`,`TAG_AST_BOND`,`TAG_AST_CJ`,`TAG_AST_DEPOSIT`,`TAG_AST_ESTATE`,`TAG_AST_FB`,`TAG_AST_FUND`,`TAG_AST_FUTURES`,`TAG_AST_LC`,`TAG_AST_REPO`,`TAG_AST_STOCK`,`TAG_AST_STOCK_MKT`,`TAG_HOLDING_DAILY`,`TAG_PERFORM_BRINSON_PTL`,`TAG_PERFORM_BRINSON_SECTOR`,`TAG_PERFORM_CAMPISI_PTL`,`TAG_PERFORM_CL_PTL`,`TAG_PERFORM_HM_PTL`,`TAG_PERFORM_TM_PTL`,`TAG_PTL_PERFORMANCE_BRINSON`,`TAG_PTL_PERFORMANCE_RANK`,`TAG_PTL_PERFORM_DAILY_COPY`,`TAG_PTL_SECTOR_BRINSON`
- **INF**（14）：`INF_BOK_POSITION_PRDFEE`,`INF_BOK_VALBAL_TABLE_STATUS`,`INF_BOK_VAL_TABLE_DATA`,`INF_FIN_PRODUCT`,`INF_FIN_TRADE_PRODUCT`,`INF_NSB_INFO`,`INF_NSF_INFO`,`INF_PTL_PORTFOLIO_VALUATION`,`INF_PTL_SEC_VALUTION`,`INF_SEC_INFO`,`INF_TRD_FIN_PRODUCT_BARTER`,`INF_TRD_PRODUCT_DEAL`,`INF_TRD_PRODUCT_DEAL_ADD`,`INF_TRD_TRADE_FEE_DETAIL`
- **RSK**（12）：`RSK_ISUP_LOG`,`RSK_VALTBL_ASSET_SUB`,`RSK_VALTBL_ASSET_SUB_MAP`,`RSK_VALTBL_ASSET_SUB_MAP_DTL`,`RSK_VALTBL_PRT_BOTASSET_MAP`,`RSK_VALTBL_PRT_IMP_MAP`,`RSK_VALTBL_STRUCT_MAP`,`RSK_VALTBL_STRUCT_MAP_DTL`,`RSK_VALTBL_SUBJECT`,`RSK_VALTBL_SUMSUB_MAP`,`RSK_VALTBL_SUMSUB_MAP_DTL`,`RSK_VALTBL_SUM_ASSET_SUB`
- **BATCH**（6）：`BATCH_JOB_EXECUTION`,`BATCH_JOB_EXECUTION_CONTEXT`,`BATCH_JOB_EXECUTION_PARAMS`,`BATCH_JOB_INSTANCE`,`BATCH_STEP_EXECUTION`,`BATCH_STEP_EXECUTION_CONTEXT`
- **LI**（4）：`LI_INDIVID_ASSET_DEL`,`LI_INDIVID_UNITE`,`LI_MST_BANK_NETVALUE`,`LI_RULE_PORTFOLIO`
- **PTL**（4）：`PTL_CURRENT_CARD_FORM_COLS`,`PTL_SEC_VALUTION`,`PTL_USER_PORT`,`PTL_USER_TAB_REL`
- **JXD**（2）：`JXD_BATCH_JOBS_EXEC`,`JXD_BATCH_JOBS_EXEC_DAY`
- **JXU**（2）：`JXU_HOLIDAYSD_AAA`,`JXU_HOLIDAYSD_AAA_TMP`
- **MST**（2）：`MST_BUSINESS_ID_RULE`,`MST_INDEX_COMPONENT`
- **SYS**（2）：`SYS_DATADICT`,`SYS_DATADICT_LIST`
- **TRD**（2）：`TRD_PRODUCT_DEAL`,`TRD_PRODUCT_DEAL_ADD`
- **ADS**（1）：`ADS_BOND_RATE_CHANGE`
- **ASSET**（1）：`ASSET_TARGET_DB`
- **AST**（1）：`AST_RPL_INFO`
- **CJC**（1）：`CJC_LABEL_INFO_BS`
- **FIN**（1）：`FIN_SPECIFIC_ASSETS_LIQUIDITY`
- **SAMS**（1）：`SAMS_DICT`
- **SEQUENCE**（1）：`SEQUENCE_GENERATOR_TABLE`
- **STL**（1）：`STL_FIN_PRODUCT_ACCT`
- **TARGET**（1）：`TARGET_DETAIL`

> 备注：`fxjx_batch` 同步存在与 `fxjx_base` 同名包/同名类的重复源码（审计第 2.1 节已标注 18 组 class 不同），本附录仅统计 `fxjx_base` 生成层；新域建设不得以“复制 `fxjx_batch` 同名类”替代契约化。

## 附录 D：静态扫描复现与局限说明

1. **实体/Mapper 引用统计**：扫描对象为 `.java`/`.xml`，正则按 Java 标识符边界匹配类名；先去除 `/* */`、`//` 注释与字符串字面量；排除实体/Mapper 自身声明目录；统计对象不含 `src/test` 以外动态反射、Spring XML bean 名称字符串、MyBatis 插件动态拼接（这些场景需运行期 SQL 审计补充）。
2. **表写入/读取统计**：解析 501 个 Mapper/DAO 相关 XML 中 3999 条语句；`insert/replace` 取 `into` 目标表，`update` 取 `update` 目标表，`delete` 取 `delete from` 目标表，`select` 取 `from`/`join` 表；`<selectKey>`、存储过程调用、动态表名 `${}`、字符串拼接原生 SQL 导出不完整处均已人工抽样校验；CK 直写来自 Java 字面量 `insertCkData/delCkData/updateCkData/saveCkData` 参数（实际运行期若通过变量传表名会漏计，标注待人工补充运行时 SQL 审计）。
3. **模块读取方（readers）**：由“Mapper 引用模块 + base Mapper XML select 涉及表”推算，未区分同名局部 Mapper 的重名场景（已剔除 0 处冲突）；表读消费方仅作缓存失效与契约梳理依据，不代替运行时真实调用热度（调用热度以 `ycweb/src/services/api.js`/页面引用做辅助，压测 QPS 指标需生产 APM 补充）。
4. **`fin`/`jxdatamid` 表血缘**：`fin` 产出表由 03 号文档附录 A（43 个 job 扫描）+ 本任务交叉核对 `fin_indicators` notebook/config 得到；若生产环境有工作区外调度任务写同一表，需在归档门禁阶段由 DBA 的 SQL 审计补全。
5. **未扫描到源码/制品**：`batch-base:3.0.0.R`、`framework-core:3.1.0.R` 等私有框架源码、Oracle `PKG_CREDIT_STRESS_TEST`、生产 `hazelcast.xml`/外部配置中心、动态报表/SQL 拼接、BI/数仓下游消费均在本文标注 `[待人工补充]`，不得以静态结论替代生产变更审批。
