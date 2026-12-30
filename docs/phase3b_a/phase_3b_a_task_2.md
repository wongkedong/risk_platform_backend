# Phase 3B_A — TASK 2：幂等合成演示种子数据（MySQL + ClickHouse）

> **所属阶段**：Phase 3B_A（开箱即用演示沙箱造数）
> **前置依赖**：TASK 1（瘦身 DDL 已落盘验证）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `deploy/docker/initdb/mysql/` 新增 `02_demo_seed_mysql.sql`（**幂等编写**：使用 `INSERT IGNORE` 或 `ON DUPLICATE KEY UPDATE`），并与现有 `risk-app/src/main/resources/db/seed/phase2_task1_auth_seed.sql` 保持主键兼容、不冲突：
   - **账号与机构**：1 个超级管理员账号（BCrypt 哈希，密码在文档中注明为演示专用如 `Admin@123`）、1 个普通业务测试账号、2～3 个测试机构节点（`sys_organ`）。
   - **完整菜单与授权**：补齐 **15 个核心页面** 对应的 `tm_module`（`GD-ZHFX` + `TICM-ZT`）及超级管理员 `tm_role_module_permit` 授权记录，保证登录后侧边栏直接展示全部已迁移菜单。
   - **统一字典与双平台日**：补充 `tm_sttc_datadict` / `sys_datadict_list`（包含五级分类字典项）、`sys_date` 与 `jxu_sys_date`（统一初始化为同一有效交易日）。
   - **中台数据源与试跑模型**：插入指向容器内 `mysql:3306/cebrisk` 和 `clickhouse:8123/chdb` 的数据源记录（`jxd_datamodel_datasource` / `jxd_data_source`），以及 **1 条只读 SQL 单元模型**（供 `datamid-admin` 在线试跑页开箱即用）。
   - **主数据与监控样本**：每个核心 MySQL 域插入 3～5 条虚构样本（分类树、标签、基准方案、监控指标、参数、组合监控点、整改主单/明细、监控日志）。
2. 在 `deploy/docker/initdb/clickhouse/` 新增 `02_demo_seed_clickhouse.sql`，写入最小合成宽表数据：
   - `dwd_ptl_info`（5 个演示组合，覆盖 `Array(String)` 列与正常非空列）
   - `dwd_ast_info`（8 个演示标的）
   - `dwd_mkt_curve` / `dwd_mkt_curve_quote`（1 条示范收益率曲线及 6 个期限点，供图表渲染）
   - `li_isup_point_val` / `dwd_risk_appetite`（覆盖正常/预警/违规三态，供监控概览看板渲染）
   - `tag_five_classify`（5 条五级分类记录，含 `FUND_SORCE`）
   - `tag_three_batch` / `tag_three_summary` / `tag_three_list`（1 个有效批次、3 条汇总与 5 条明细）

### Out-of-Scope（本 Task 严禁触碰）
- 严禁包含任何真实客户名称、真实生产资产代码或真实生产密码。
- 严禁写入 `jx_acl_*` 任务状态表（留给运行时自动产生）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `deploy/docker/initdb/mysql/02_demo_seed_mysql.sql`
- **新增** `deploy/docker/initdb/clickhouse/02_demo_seed_clickhouse.sql`

---

## 3. 详细技术规格

- MySQL 演示脚本的 `tm_module.PERMITTAG` 必须与前端 `apps/risk-portal/src/router/index.ts` 及 `packages/datamid-admin` 中定义的权限码 100% 一致（`datamid:*:view`、`md:*:view`、`monitoring:*:view`、`fivelevel:view`、`threelist:view`）。
- ClickHouse `CollapsingMergeTree(_sign)` 表插入样本数据时，`_sign` 显式填 `1`；月分区表 `VALID_DATE` 与 MySQL 双平台日 `sys_date` 保持一致，避免首页概览查出空数据。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3BA-2-01 | 幂等性 | 在已建表库连续执行 2 次 `02_demo_seed_mysql.sql` | 零主键冲突报错，记录数保持一致 |
| T3BA-2-02 | 正常 | 执行 `02_demo_seed_clickhouse.sql` | 零类型/非空报错，组合/标的/曲线/五级/三单/概览均可查出样本行 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
# 检查脚本中是否存在明文老库地址或真实密码痕迹
grep -iE "10\.|192\.168\." deploy/docker/initdb/mysql/02_demo_seed_mysql.sql || echo "OK: no hardcoded legacy IP"
```