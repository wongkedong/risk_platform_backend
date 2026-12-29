# Phase 3A — TASK 2：`features/masterdata` 分类规则（`classinfo`）与标签体系（`labelsystem`）

> **所属阶段**：Phase 3A（主数据域第一部分，收口 `cjc_class_*` 写主权）
> **前置依赖**：TASK 1（`DomainEventPublisher`、`ClickHouseDataSource`、`ArchitectureGatesTest`）
> **定点参考老源码（仅只读核对规则）**：
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/classinfo/`
> - `../legacy/service-limitmanage/fxjx_parent/limit_manage/src/main/java/com/cebwm/limitmanage/api/labelsystem/`

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app/src/main/java/com/jxrisk/app/features/masterdata/` 注册 `FeatureModuleDescriptor("masterdata", "主数据域", "1.0.0", List.of("platform"), true)`，受 `@ConditionalOnProperty(name = "features.masterdata.enabled", havingValue = "true", matchIfMissing = true)` 控制。
2. 实现 **`classinfo` 子域**：
   - 分类树查询与维护（`cjc_class_info`，支持按 `FATHERNODE` 组装树，或只读查询视图 `v_class_info`）；
   - 资产维度规则与逻辑维护（`cjc_class_astrule`、`cjc_class_astrule_logic`、`cjc_class_astrule_sql`）；
   - 分类关联/权限/报表映射查询（`cjc_class_info_map`、`cjc_class_data_role`、`cjc_class_data_user`、`sys_field_mapper`）。
3. 实现 **`labelsystem` 子域**：
   - 标签与标签组 CRUD、批量加标、属性查询（`cjc_label_info`、`cjc_label_attr_cfg`、`cjc_label_params`、`cjc_label_params_ctrl`、`cjc_label_sat_field`）。
4. **删除守卫与缓存闭环**：删除分类节点/规则/标签前，必须依次调用所有注入的 `List<EntityDeleteGuardExt>`，被下游引用时抛出 `61001`（HTTP 409）；所有增删改事务提交后发布 `MASTERDATA_CLASS_CHANGED` / `MASTERDATA_LABEL_CHANGED` 事件触发 L1 缓存失效。

### Out-of-Scope（本 Task 严禁触碰）
- **跳过 `dwd_ind_label_cfg`**：本期不编写该表对应的任何 SQL 或接口，在 API 清单中标注 `[待核实表归属]`。
- 不实现组合/标的/基准/曲线等其余主数据子域（留给 TASK 3）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/risk-app/src/main/java/com/jxrisk/app/features/masterdata/`：
- **新增** `MasterDataModuleConfiguration.java`（注册 `FeatureModuleDescriptor`）
- **新增** `classinfo/`（`ClassInfoRepository.java`、`ClassRuleRepository.java`、`ClassInfoService.java`、`ClassInfoController.java`）
- **新增** `label/`（`LabelRepository.java`、`LabelService.java`、`LabelController.java`）
- **新增** `risk-app/src/test/java/com/jxrisk/app/features/masterdata/ClassAndLabelSliceTest.java`

---

## 3. 详细技术规格

### 3.1 真实 MySQL 列名锚定（`cebrisk_2.sql`）
- `cjc_class_info`：PK `CODE`，父节点 `FATHERNODE`，排序 `ORDER_NO`，逻辑删除/有效标识 `ACTIVE_FLAG`（`1` 有效、`0` 删除）。
- `cjc_class_astrule_logic`：逻辑映射列名严格使用 **`rule_maped_logic`**（历史单 `p` 拼写，严禁自动改为 `mapped`）。
- `cjc_label_info`：PK `LABEL_ID`，含 `LABEL_NAME`、`LABEL_TYPE`、`LABEL_DYNAMIC`、`SORT_ORDER`。

### 3.2 REST API 契约（全部返回 `ApiResponse<T>`，严格使用 `/api/v1/md/...`）
- `GET /api/v1/md/classes/tree`（支持 `rootCode` 筛选，接入统一缓存，TTL 15min）
- `POST /api/v1/md/classes` / `PUT /api/v1/md/classes/{code}` / `DELETE /api/v1/md/classes/{code}`
- `GET /api/v1/md/classes/{code}/rules` / `PUT /api/v1/md/classes/{code}/rules`
- `GET /api/v1/md/labels`（分页 + 关键词筛选）/ `POST /api/v1/md/labels` / `PUT /api/v1/md/labels/{labelId}` / `DELETE /api/v1/md/labels/{labelId}`
- `POST /api/v1/md/labels/batch-assign`（批量加标）

---

## 4. 依赖与防回归约束

- 写操作权限码：`md:class:write`、`md:label:write`；读操作：`md:class:view`、`md:label:view`（操作人强制取自 `CurrentUserContext`）。
- `cjc_class_*` 写主权收口在本切片，后续域只能通过 `MasterDataReadContract` 只读消费。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3A-2-01 | 正常 | 新增分类节点 → 查分类树 → 修改规则（含 `rule_maped_logic`） | 写入成功，查询命中新树结构与规则，事务提交后触发 `MASTERDATA_CLASS_CHANGED` L1 失效 |
| T3A-2-02 | 异常/守卫 | 注册一个返回“拒绝”的 Mock `EntityDeleteGuardExt` 后删除分类节点或标签 | 返回 HTTP 409 与错误码 `61001`，数据库记录未被删除 |
| T3A-2-03 | 正常 | 分页查询标签列表并执行批量加标 | 返回标准 `PageResult`，批量更新原子成功并触发 `MASTERDATA_LABEL_CHANGED` |
| T3A-2-04 | 门禁 | 运行 `ArchitectureGatesTest` | 零跨切片违规、零老包引用 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- `classinfo` 与 `labelsystem` 切片代码及集成测试全部通过，删除守卫与缓存失效联动验证无误。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="ClassAndLabelSliceTest,ArchitectureGatesTest"
```