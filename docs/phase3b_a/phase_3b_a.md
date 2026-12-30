# Phase 3B_A 全局规格总纲（数据库瘦身沙箱、Docker 一键部署与初步测试验证）

> **阶段定位**：Spec-Driven Development — Phase 3B_A（Phase 3B 与 Phase 3C 之间的容器化部署与冒烟验收插槽）
> **前置基线**：
> - 后端仓库 `risk-platform-backend/`（Phase 1～3B 已完成：4 模块架构、`platform/`、`datamid/`、`acl/`、`features/masterdata`、`features/integration`、`features/monitoring`、`features/fivelevel`、`features/threelist`）
> - 前端仓库 `risk-platform-ui/`（Phase 2～3B 已完成：15 个核心页面，且已具备 `deploy/docker/Dockerfile`、`deploy/nginx/risk-platform.conf`、`.dockerignore`）
> - 真实库表基线：MySQL `cebrisk_2.sql`（471 张表）+ ClickHouse `chdb` 全量 DDL CSV（281 张业务表）
> **工作区约定**：所有编排与初始化 SQL 统一落盘于 `risk-platform-backend/deploy/docker/`，引用同级 `../../../risk-platform-ui/` 的既有 Dockerfile 与 Nginx 配置；`../legacy/` 保持绝对只读。

---

## 1. 阶段目标

在进入 Phase 3C（绩效归因）之前，通过 **4 容器沙箱** 彻底断开老系统数据库、老 `fin` Python 与 `fxjx_batch`，完成“数据库瘦身 + 一键拉起 + 15 页初步验证”的闭环：

1. **数据库数量瘦身（剪表不改名）**：从老库 752 张表（MySQL 471 + ClickHouse 281）中仅抽取 Phase 1～3B 实际依赖的 **134 张存量表（MySQL 88 + ClickHouse 46，瘦身 82.2%）**，叠加 Phase 1 新增的 `jx_acl_*` 治理表。
2. **开箱即用演示沙箱**：编写幂等合成种子数据（不进老库、无敏感信息），衔接现有 `phase2_task1_auth_seed.sql`，补齐 15 个核心页面的菜单/授权、统一字典、双平台日、容器内数据源元数据、1 条只读 SQL 试跑模型及各业务域最小样本。
3. **4 容器 Docker Compose 一键编排**：`mysql:8.0` + `clickhouse-server:24.8` + `risk-app` + `risk-portal`（Nginx），固化 `--lower_case_table_names=1`、健康检查依赖顺序、SSE 关闭缓冲（`proxy_buffering off`）及 `./ext` 外挂挂载。
4. **自动化冒烟与文档同步**：提供一键冒烟脚本 `smoke-test.ps1` 验证鉴权、15 页核心接口、模型试跑、删除守卫、SSE 及切片开关裁剪，并同步更新双仓库 `README.md`。

---

## 2. 非目标（Out-of-Scope，严防越界）

- **不做表结构瘦身与改名**：保留所有历史表名与列名（如 `FUND_SORCE`、`CUSTER_NAME`、`REUSLT_FILE`、`rule_maped_logic`、`GRD_ID`），零业务代码改动。
- **不连接老库 / 老 `fin` / `fxjx_batch`**：沙箱环境完全隔离运行，不跑真实压测与日终批处理。
- **不新增 Phase 3C/3D 业务代码**：不开发 `performance` 与 `stresstest`。
- **不迁移历史生产数据**：种子数据全部为脱敏合成数据。

---

## 3. 4 容器部署拓扑与端口规划

```text
浏览器 (http://localhost:8080)
   │
   ▼
[risk-portal] (Nginx, 复用 risk-platform-ui/deploy/docker/Dockerfile)
   ├─ /                       → Vue 3 SPA 静态托管 (try_files)
   ├─ /api/v1/acl/tasks/      → http://risk-app:8080 (proxy_buffering off, SSE 专用)
   └─ /api/v1/                → http://risk-app:8080
         │
         ▼
[risk-app] (Spring Boot 3.5 / JDK 17, PropertiesLauncher, 挂载 ./ext)
   ├─ MySQL 8.0 主库          → mysql:3306/cebrisk   (--lower_case_table_names=1)
   └─ ClickHouse 副库         → clickhouse:8123/chdb
```

| 容器名 | 默认宿主机映射端口 | 健康检查端点 / 方式 | 备注 |
| :--- | :---: | :--- | :--- |
| `mysql` | `13306:3306` | `mysqladmin ping` | 首次启动自动执行 `initdb/mysql/*.sql` |
| `clickhouse` | `18123:8123` / `19000:9000` | `clickhouse-client --query "SELECT 1"` | 首次启动自动执行 `initdb/clickhouse/*.sql` |
| `risk-app` | `18080:8080` | `GET /actuator/health` | `SPRING_PROFILES_ACTIVE=docker` |
| `risk-portal` | `8080:80` | `GET /` HTTP 200 | 对外唯一推荐访问入口 |

---

## 4. 精简瘦身 DDL 基线清单（752 → 134 张，瘦身 82.2%）

### 4.1 MySQL 精简保留（88 张，来自 `cebrisk_2.sql`）
- **Phase 1 中台核心 `jxd_*`（11 张）**：`jxd_data_source`、`jxd_data_ware_info`、`jxd_datamodel_single`、`jxd_datamodel_field`、`jxd_datamodel_readinfo`、`jxd_datamodel_dubbo`、`jxd_dmdubbo_field`、`jxd_singlemodel_params`、`jxd_field_dict`、`jxd_interfacesource`、`jxd_interfacelog`（Task 1 执行时须按源码 SQL 引用查漏补缺，仅补真实引用到的表）。
- **Phase 2 平台底座（26 张）**：`sys_users`、`sys_organ`、`tm_sys_role`、`tm_sys_userrole`、`tm_module`、`tm_module_btn`、`tm_role_module_permit`、`tm_role_btn_permit`、`tm_user_lock`、`sys_users_pwd_his`、`sys_captcha_code`、`tm_sttc_datadict`、`sys_datadict`、`sys_datadict_list`、`jxu_datadict`、`jxu_datadict_list`、`sys_date`、`jxu_sys_date`、`sys_table_sort`、`li_user_search_condition`、`tm_user_view_tree`、`tm_sys_parameter`、`cjc_view`、`jxd_dubmodel_params`、`jxd_datamodel_datasource`（如有）及 `export_task`、`user_download_task`。
- **Phase 3A 主数据与集成（26 张）**：`cjc_class_*` 系列、`cjc_ast_typename_map`、`cjc_label_*` 系列、`sys_field_mapper`、`benchmark_*`、`invest_pool_list_log`、`tm_card`、`tm_card_grp`、`tmp_importing_customer` 等。
- **Phase 3B 监控/五级/三单（25 张）**：`li_isup_indicator*`、`li_isup_fix_recode`、`li_isup_rectify*`、`li_isup_log`、`li_portfolio_*`、`li_individ_*`、`li_ptl_param_pool_config`、`li_rule_*`、`li_specific_asset_type`、`remind_event_list` 等。
- **Phase 1 新增治理表**：由 `risk-app` 启动时 Flyway 执行 `V1_0_0__init_jx_acl_tables.sql` 自动建表。

### 4.2 ClickHouse 精简保留（46 张，来自 `chdb` CSV）
- **Phase 3A（24 张）**：`dwd_ptl_info`、`tag_ptl_info`、`dwd_ast_info`、`dwd_ast_open_plan`、`dwd_ptl_open_plan`、`dwd_ast_fund_manager`、`dwd_ast_institution`、`dwd_val_detail`、`dwd_mkt_benchmark*`、`dwd_mkt_index*`、`dwd_mkt_rate`、`dwd_ast_risk_free_rate`、`dwd_invest_pool_list`、`dwd_ptl_group*`、`dwd_mkt_curve*`、`tag_foreign_derivative`、`lead_person_deploy`。
- **Phase 3B（23 张，与 3A 重叠 `dwd_val_detail` 去重后合计 46 张）**：`li_isup_point_val`、`li_isup_point_det_val`、`li_specific_asset_type`、`dwd_risk_appetite`、`tag_val_pt_detail`、`vw_tag_val_pt_detail`、`tag_five_classify*`、`tag_five_risk_log`、`tag_three_summary`、`tag_three_list`、`tag_three_batch`、`tag_three_department_lead`、`tag_three_risk_log`、`tag_risk_*` 等。

---

## 5. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_3b_a_01_TASK1_SLIM_DDL_AND_MIGRATION.md` | 落盘精简 MySQL 88 表 + CK 46 表建表 SQL，按源码查漏补缺并验证初始化无报错 | Phase 3B 完成 |
| **TASK 2** | `phase_3b_a_02_TASK2_DEMO_SEED_DATA.md` | 编写幂等合成演示种子 SQL（衔接 `phase2_task1_auth_seed.sql`、15 页菜单/授权与业务样本） | 依赖 TASK 1 |
| **TASK 3** | `phase_3b_a_03_TASK3_DOCKER_COMPOSE_AND_ENV.md` | 后端 `Dockerfile`、`application-docker.yml`、`.env.example` 与 `docker-compose.yml` 4 容器一键编排 | 依赖 TASK 1、2 |
| **TASK 4** | `phase_3b_a_04_TASK4_SMOKE_TEST_AND_README.md` | 一键冒烟脚本 `smoke-test.ps1`、10 分钟手工点检清单及双仓库 `README.md` 更新 | 依赖 TASK 3 |