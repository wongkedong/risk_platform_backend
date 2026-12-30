# Slim DDL Baseline (Phase 3B_A Task 1)

## Slimming Summary

| Database | Baseline tables | Retained core tables | Slimmed | Reduction |
| :--- | :---: | :---: | :---: | :---: |
| MySQL (`cebrisk`) | 471 (`docs/phase0/cebrisk.sql`) | 88 | 383 | 81.3% |
| ClickHouse (`chdb`) | 281 (`docs/phase3a/table_ck.csv`) | 46 | 235 | 83.6% |
| **Total** | **752** | **134** | **618** | **82.2%** |

- Phase 1 new governance tables (`jx_acl_task`, `jx_acl_idempotency`, `jx_acl_cache_invalidation_log`) are NOT part of the 88 baseline tables: they are created by Flyway `risk-app/src/main/resources/db/migration/V1_0_0__init_jx_acl_tables.sql`.
- Excluded from slim DDL: `act_*`, `flw_*`, `qrtz_*`, `_bak`, `_backup`, `_tmp`, `xsong`, backup/test tables.
- Baseline table names, column names, primary keys, indexes, charsets and ClickHouse engines/ordering keys are preserved verbatim.

## Files

- `mysql/01_mysql_slim_ddl.sql` — 88 MySQL tables, `CREATE TABLE IF NOT EXISTS`, header sets `SET NAMES utf8mb4`, creates `cebrisk` and runs `USE cebrisk;`.
- `clickhouse/01_clickhouse_slim_ddl.sql` — 46 ClickHouse tables, first line `CREATE DATABASE IF NOT EXISTS chdb;`, all tables use `chdb.` prefix and `CREATE TABLE IF NOT EXISTS`.

## MySQL Retained Tables (88)

### Phase 1 core metadata (`jxd_*`, 13)
`jxd_data_source`, `jxd_data_ware_info`, `jxd_datamodel_single`, `jxd_datamodel_field`, `jxd_datamodel_readinfo`, `jxd_datamodel_dubbo`, `jxd_dmdubbo_field`, `jxd_singlemodel_params`, `jxd_field_dict`, `jxd_interfacesource`, `jxd_interfacelog`, `jxd_dubmodel_params`, `jxd_datamodel_datasource`

### Phase 2 platform foundation (26)
`sys_users`, `sys_organ`, `tm_sys_role`, `tm_sys_userrole`, `tm_module`, `tm_module_btn`, `tm_role_module_permit`, `tm_role_btn_permit`, `tm_user_lock`, `sys_users_pwd_his`, `sys_captcha_code`, `tm_sttc_datadict`, `sys_datadict`, `sys_datadict_list`, `jxu_datadict`, `jxu_datadict_list`, `sys_date`, `jxu_sys_date`, `sys_table_sort`, `li_user_search_condition`, `tm_user_view_tree`, `tm_sys_parameter`, `cjc_view`, `export_task`, `user_download_task`, `adpt_interfacelog`

### Phase 3A masterdata and integration (26)
`cjc_class_info`, `cjc_class_astrule`, `cjc_class_astrule_logic`, `cjc_class_astrule_sql`, `cjc_class_info_map`, `cjc_class_data_role`, `cjc_class_data_user`, `cjc_class_report_map`, `cjc_ast_typename_map`, `cjc_class_index_logic`, `cjc_class_index_map`, `cjc_class_info_enum_map`, `sys_field_mapper`, `cjc_label_cfg`, `cjc_label_attr_cfg`, `cjc_label_params`, `cjc_label_params_ctrl`, `cjc_label_sat_field`, `cjc_label_info`, `benchmark_config`, `benchmark_effective_date`, `benchmark_scheme`, `invest_pool_list_log`, `tm_card`, `tm_card_grp`, `tmp_importing_customer`

### Phase 3B monitoring, fivelevel and threelist (23)
`li_isup_indicator`, `li_isup_indicator_para`, `li_isup_indicator_para_dtl`, `li_isup_fix_recode`, `li_isup_rectify`, `li_isup_rectify_det`, `li_isup_log`, `li_portfolio_indicator`, `li_portfolio_package`, `li_portfolio_package_dtl`, `li_ptl_param_pool_config`, `li_rule_indicator`, `li_rule_info`, `li_rule_pool_config`, `li_individ_condition`, `li_individ_condition_custom`, `li_individ_condition_line`, `li_individ_special_stage`, `li_individ_asset_del`, `li_individ_unite`, `li_specific_asset_type`, `remind_event_list`, `li_mst_bank_netvalue`

## ClickHouse Retained Tables (46)

### Phase 3A masterdata (24)
`dwd_ptl_info`, `tag_ptl_info`, `dwd_ast_info`, `dwd_ast_open_plan`, `dwd_ptl_open_plan`, `dwd_ast_fund_manager`, `dwd_ast_institution`, `dwd_val_detail`, `dwd_mkt_benchmark`, `dwd_mkt_benchmark_det`, `dwd_mkt_benchmark_quote`, `dwd_mkt_benchmark_kind`, `dwd_mkt_index`, `dwd_mkt_index_member`, `dwd_mkt_index_quote`, `dwd_mkt_rate`, `dwd_ast_risk_free_rate`, `dwd_invest_pool_list`, `dwd_ptl_group`, `dwd_ptl_group_fund`, `dwd_mkt_curve`, `dwd_mkt_curve_quote`, `tag_foreign_derivative`, `lead_person_deploy`

### Phase 3B monitoring / fivelevel / threelist (22, `dwd_val_detail` already counted in 3A)
`li_isup_point_val`, `li_isup_point_det_val`, `li_specific_asset_type`, `dwd_risk_appetite`, `tag_val_pt_detail`, `vw_tag_val_pt_detail`, `tag_five_classify`, `tag_five_classify_his`, `tag_five_classify_his_temp`, `tag_five_risk_log`, `tag_three_summary`, `tag_three_list`, `tag_three_batch`, `tag_three_department_lead`, `tag_three_risk_log`, `tag_risk_appetite_log`, `tag_risk_manager_feedback`, `tag_risk_monitor_feedback`, `tag_risk_monitor_log`, `tag_three_list_risk`, `li_isup_over_limit_adjust_detail`, `li_isup_over_limit_history_ledger`

## Source Reference Gap-Fill Record

Static scan of `risk-app/src/main/java` (Repository/Mapper SQL) against the baseline list plus `V1_0_0__init_jx_acl_tables.sql`:

- **MySQL gap filled**: `adpt_interfacelog` is queried at runtime by `DatamidAdminController.readAdptLogs()` (`GET /api/v1/admin/etl/logs`) but was not explicitly named in the baseline list; added from `docs/phase0/cebrisk.sql`.
- **MySQL Phase 3B supplemental `li_*`**: `li_mst_bank_netvalue` retained under the Phase 3B monitoring `li_*` family to complete the 88-table baseline.
- **ClickHouse supplemental wildcard tables**: `dwd_mkt_benchmark_kind` (Phase 3A `dwd_mkt_benchmark*`), plus `tag_three_list_risk`, `li_isup_over_limit_adjust_detail`, `li_isup_over_limit_history_ledger` (Phase 3B `tag_three_*` / `li_isup_*` families) retained to complete the 46-table baseline.
- **Missing baseline tables intentionally skipped**: `dwd_ind_label_cfg`, `tag_international_business`, `ptl_portfolio_authority`, `rsk_event_para_rel`, `tag_risk_manager_feedback_his` (absent from both baselines).
- **Runtime governance tables**: `jx_acl_task`, `jx_acl_idempotency`, `jx_acl_cache_invalidation_log` belong to Flyway migration `V1_0_0__init_jx_acl_tables.sql`, not this slim DDL.

## Acceptance Commands

```bash
grep -iE "CREATE TABLE.*(act_|flw_|qrtz_|_bak|_backup|xsong)" deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql || echo "OK: clean"
grep -c "CREATE TABLE IF NOT EXISTS" deploy/docker/initdb/mysql/01_mysql_slim_ddl.sql
grep -c "CREATE TABLE IF NOT EXISTS" deploy/docker/initdb/clickhouse/01_clickhouse_slim_ddl.sql
```
