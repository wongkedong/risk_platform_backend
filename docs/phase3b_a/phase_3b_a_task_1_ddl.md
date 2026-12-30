# Phase 3B_A — TASK 1：精简瘦身 DDL 落盘与源码表引用查漏补缺

> **所属阶段**：Phase 3B_A（容器沙箱数据库底座）
> **前置依赖**：Phase 3B 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-platform-backend/deploy/docker/initdb/mysql/` 落盘 `01_mysql_slim_ddl.sql`，仅保留 Phase 1～3B 所需的 **88 张核心 MySQL 表**（从 `cebrisk_2.sql` 原样抽取，保留真实列名、主键、索引与字符集，不加 `DEFINER`、不加外键）。
2. 在 `risk-platform-backend/deploy/docker/initdb/clickhouse/` 落盘 `01_clickhouse_slim_ddl.sql`，首行包含 `CREATE DATABASE IF NOT EXISTS chdb;`，仅保留 **46 张核心 ClickHouse 表**（从 `chdb` DDL CSV 原样抽取，统一加上 `IF NOT EXISTS`）。
3. **源码表引用查漏补缺**：静态扫描 `risk-app/src/main/java` 中所有 Repository/Mapper 的 SQL 表名引用，与上述 `88 + 46` 张表及 `V1_0_0__init_jx_acl_tables.sql` 做差集比对；若发现漏掉的 `jxd_*` 或业务表，从基线 DDL 中精准补齐并记录到清单。

### Out-of-Scope（本 Task 严禁触碰）
- 严禁修改 `risk-app` 任何 Java 业务代码或重命名数据库列。
- 严禁将 `act_*`、`flw_*`、`qrtz_*`、`_bak`、`_backup`、`_tmp`、`xsong` 残留表混入瘦身 DDL。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **新增** `deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql`
- **新增** `deploy/docker/initdb/clickhouse/01_clickhouse_slim_ddl.sql`
- **新增** `deploy/docker/initdb/README_TABLES.md`（记录最终保留表清单与瘦身前后对比计数）

---

## 3. 详细技术规格

### 3.1 MySQL 兼容性规范
- 全部 `CREATE TABLE` 改为 `CREATE TABLE IF NOT EXISTS`，避免重复初始化失败。
- 头部显式设置 `SET NAMES utf8mb4;`、`CREATE DATABASE IF NOT EXISTS cebrisk DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`、`USE cebrisk;`。
- 若基线 DDL 中存在 `jxd_datamodel_readinfo` 的 `` `SQL` ``、`export_task` 的 `REUSLT_FILE`、`cjc_class_astrule_logic` 的 `rule_maped_logic`、`tm_card_grp` 的 `GRD_ID`、`li_isup_fix_recode`，**必须原样保留**。

### 3.2 ClickHouse 兼容性规范
- 所有建表语句必须带 `chdb.` 库名前缀与 `IF NOT EXISTS`。
- 原样保留 `dwd_ptl_info` 的 `Array(String)` 列、`tag_five_classify` 的 `FUND_SORCE`、`tag_five_risk_log` 的 `ORDER BY (SEC_ID, assumeNotNull(COMMENT_TIME))`、`tag_three_summary`/`tag_three_list` 的 `CUSTER_NAME` 与 `LAST_PERIOD_BANLANCE`。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3BA-1-01 | 正常 | 在干净的 `mysql:8.0`（`--lower_case_table_names=1`）执行 `01_mysql_slim_ddl.sql` | 零语法报错，建表数量等于清单数（约 88 张） |
| T3BA-1-02 | 正常 | 在干净的 `clickhouse-server:24.8` 执行 `01_clickhouse_slim_ddl.sql` | 零语法报错，`chdb` 库建表数量等于清单数（46 张） |
| T3BA-1-03 | 完整性 | 源码表名差集扫描 | `risk-app` 所有运行时 SQL 引用的表均已覆盖，无 `act_*`/`qrtz_*` 残留 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
# 确认无冗余工作流/定时任务/备份残留表
grep -iE "CREATE TABLE.*(act_|flw_|qrtz_|_bak|_backup|xsong)" deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql || echo "OK: clean"
grep -c "CREATE TABLE IF NOT EXISTS" deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql
grep -c "CREATE TABLE IF NOT EXISTS" deploy/docker/initdb/clickhouse/01_clickhouse_slim_ddl.sql
```