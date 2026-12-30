# Phase 4C — TASK 1：后端业管权限硬隔离与三角色沙箱种子

> **所属阶段**：Phase 4C（后端业管分离）
> **前置依赖**：Phase 4B 完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **利用现有 `tm_module.PERMITFLAG` 分域标识下发菜单**：
   - `B`（业务工作台）：驾驶舱、主数据、风险监控、五级分类、三单、绩效归因、压力测试；
   - `A`（管理控制台）：用户/角色/机构/菜单权限、统一字典与平台日、数据源与 SQL 模型、声明式语义视图、数据质量探针、标品配置包、ACL 任务与缓存监控；
   - `C`（公用）：个人设置、下载中心等。
   - 在 `/api/v1/platform/profile`（或现有用户信息/菜单接口）返回值中新增 `workspaces` 字段（如 `["BUSINESS"]`、`["ADMIN"]`、`["BUSINESS","ADMIN"]`）及按 `workspace` 分组的菜单列表。
2. **新增严格业管分离配置开关**：
   - 在 `application.yml` / `application-docker.yml` 新增 `security.strict-biz-admin-separation: false`（开发/演示默认 `false` 允许超管切换双空间；生产设为 `true` 时强制管理员不可访问业务接口）。
3. **补齐三类典型演示账号种子**（幂等 SQL：`deploy/docker/initdb/mysql/08_phase4c_workspace_roles_seed.sql`）：
   - `analyst`（`ADMINFLAG='N'`，仅授权 `B+C` 业务菜单，登录后只进业务工作台）；
   - `sysadmin`（`ADMINFLAG='Y'`，仅授权 `A+C` 管理/中台菜单，登录后只进管理控制台）；
   - `admin`（`ADMINFLAG='S'`，保留双空间菜单，用于在两个空间之间显式切换验收）。
4. **管理接口硬校验**：确保 `/api/v1/datamid/**`、`/api/v1/platform/dq/**`、`/api/v1/platform/config-packs/**`、`/api/v1/acl/**`（除任务 SSE 查询自身任务外）与 RBAC 管理接口拒绝纯业务账号（`ADMINFLAG='N'` 且无对应 `A` 类权限）访问，返回 HTTP `403`。

### Out-of-Scope（本 Task 严禁触碰）
- 不新建表、不修改业务域（`masterdata`/`monitoring`/`fivelevel`/`threelist`/`performance`/`stresstest`）的计算与查询逻辑。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **修改** `risk-app/src/main/java/com/jxrisk/app/platform/auth/`（菜单/用户信息返回 DTO 增加 `workspaces` 与 `workspace` 归属）
- **修改** `risk-app/src/main/resources/application.yml` & `application-docker.yml`（增加 `security.strict-biz-admin-separation`）
- **新增** `deploy/docker/initdb/mysql/08_phase4c_workspace_roles_seed.sql`
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/auth/WorkspaceIsolationTest.java`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4C-1-01 | 权限 | 使用 `analyst` 登录查询菜单与调用管理接口 | 仅返回业务菜单，`workspaces=["BUSINESS"]`，访问管理接口返回 HTTP `403` |
| T4C-1-02 | 权限 | 使用 `sysadmin` 登录查询菜单 | 仅返回管理/中台菜单，`workspaces=["ADMIN"]` |
| T4C-1-03 | 开关 | 开启 `security.strict-biz-admin-separation=true` 后用管理员访问业务写入接口 | 被拒绝返回 HTTP `403` |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
cd F:\company\risk-platform-backend
mvn test -pl risk-app -Dtest="WorkspaceIsolationTest,ArchitectureGatesTest"
```