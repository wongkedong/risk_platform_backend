# Phase 2 全局规格总纲（平台通用底座与统一现代前端工作台基座）

> **阶段定位**：Spec-Driven Development — Phase 2（后端认证/公共底座 + 统一前端 Monorepo + 中台核心运维页）
> **前置基线**：Phase 1 已完成验收并打基线（4 模块后端 `risk-platform-backend`、MySQL/ClickHouse 方言、SQL 模型引擎、轻量缓存与 DB 队列、ACL 防腐层及 `./ext` 外挂机制）。
> **工作区约定**：
> - 后端增量全部落在现有仓库 `risk-platform-backend/`（不新增 Maven 模块）；
> - 新建独立前端仓库 `risk-platform-ui/`（与 `risk-platform-backend/` 同级，pnpm Monorepo）；
> - **完全新老并行**：不建设任何老系统会话桥接或 Nginx 老路径代理；`../legacy/` 保持绝对只读。

---

## 1. 背景与目标

Phase 1 已打通后端数据中台微内核与兼容区 ACL，但系统尚缺少统一的身份认证、RBAC 权限控制、公共平台基础服务以及现代化前端工作台。Phase 2 的目标是一次性甩掉老系统 `ycweb` / `dpweb` 双前端割裂、Shiro+Hazelcast 会话包袱与自报 `curUser` 安全漏洞，建立可支撑 Phase 3 业务域迁移的完整底座：

1. **后端平台底座（`risk-app/platform`）**：落地全新 BCrypt + 标准 JWT 认证体系、图形验证码、账号防爆破锁定、合并 `GD-ZHFX` 与 `TICM-ZT` 的统一 RBAC 菜单权限、机构树、三轨统一字典门面、双表平台日联动缓存失效、用户偏好与下载中心，以及 `AuthProviderExt` 客户外挂认证扩展点。
2. **现代前端 Monorepo（`risk-platform-ui`）**：基于 Vue 3 + TypeScript + Vite + Pinia + Vue Router 4 + Element Plus + Tailwind CSS + ECharts 5 + `@tanstack/vue-table`/`@tanstack/vue-virtual` 构建金融级组件基座。
3. **中台管理端（`packages/datamid-admin`）**：紧扣 Phase 1 真实 `/api/v1/` 接口，落地 5 个核心运维管理页（数据源、模型调试、ETL 插件、ACL 异步任务 SSE 监控、缓存失效审计），支持内嵌主门户与独立挂载双模式。
4. **统一门户、扩展槽与运维文档**：落地 `apps/risk-portal` 统一登录与多标签工作台、全局下载中心抽屉、前端客户扩展槽 `registerExtension` 冒烟、全环境标准 Nginx 配置，并在 Phase 2 收口时同步更新双仓库 `README.md`。

---

## 2. 非目标（Out-of-Scope，严防 AI 越界重构）

以下内容**严禁在 Phase 2 中实现或引入**：
- **老系统共存与兼容**：不编写老 UPMS 密文验证、不引入 Shiro/Hazelcast 会话、不在 Nginx 中代理 `/limitmanage/**`、`/dataportal/**`、`/tool/**` 或内嵌老 `ycweb`/`dpweb` 页面。
- **老 `dataportal` 全量 74 页搬运**：不迁移自助取数拖拽器（`cjc_zzqs`）、血缘图谱（`jxd_bld_ts`）、旧指标树编辑器等尚无 Phase 1 后端接口的页面。
- **具体金融业务域页面**：不开发主数据、风险监控、五级分类、三单、绩效归因、压力测试业务页面（留至 Phase 3）。
- **前端内置进 JAR**：不将前端静态产物打包进 `risk-app.jar`，全环境统一由 Nginx 托管。
- **重型分布式中间件**：不引入 Redis 集群或分布式消息队列（保持 Phase 1 轻量默认模式）。

---

## 3. 整体架构与数据流

### 3.1 双仓库协作架构

```text
F:\company\
├─ risk-platform-backend\          # 后端主仓库（复用 Phase 1 的 4 模块，增量落在 platform/ 与 risk-ext-api/）
│  └─ risk-app\src\main\java\com\jxrisk\app\
│     ├─ platform\                 # 【Phase 2 新增】auth / rbac / org / dict / bizdate / preference / download / capability
│     ├─ datamid\                  # Phase 1 已完成（补充只读管理查询端点供 datamid-admin 调用）
│     └─ acl\                      # Phase 1 已完成
└─ risk-platform-ui\               # 【Phase 2 新建】pnpm Monorepo
   ├─ packages\
   │  ├─ shared-ui\                # Element Plus + Tailwind 金融主题、虚拟表格、ECharts、Request/SSE、权限指令
   │  └─ datamid-admin\            # 5 个核心中台管理页（默认内嵌 risk-portal，可独立导出路由）
   ├─ apps\
   │  └─ risk-portal\              # 统一登录页、多标签工作台壳、全局下载中心抽屉、registerExtension 扩展槽
   └─ deploy\nginx\                # 标准 Nginx 模板（SPA 静态托管 + /api/v1/ 反代 + SSE 关闭缓冲）
```

### 3.2 核心数据流
1. **登录与能力驱动渲染**：用户输入账号密码 + 验证码 → `POST /api/v1/auth/login`（BCrypt 校验 + `tm_user_lock` 防爆破）→ 签发 JWT（Access Token 30min + Refresh Token 7d）→ 前端并行拉取 `GET /api/v1/platform/profile`（用户信息 + 合并后的 RBAC 菜单与按钮权限码）与 `GET /api/v1/platform/capabilities`（已启用标品切片 + `./ext` 外挂模块）→ 动态挂载路由与菜单。
2. **平台日推进与缓存闭环**：管理员调用 `POST /api/v1/platform/biz-date/advance` → 事务同步更新 `sys_date` 与 `jxu_sys_date` → 发布 `PLATFORM/DATE_ADVANCED` 事件 → 触发 Phase 1 `CacheInvalidationService` 自增全局 `cache_epoch`（L3）。
3. **中台运维与实时进度**：`datamid-admin` 与全局“下载中心”抽屉直接调用 `/api/v1/platform/**`、`/api/v1/acl/**`，通过 `shared-ui` 的 `useTaskProgress`（SSE `EventSource` + 断线重连）实时渲染异步任务进度。

---

## 4. 跨 Task 共享契约

### 4.1 认证与鉴权契约
- **Token 载体**：请求头 `Authorization: Bearer <accessToken>`；Refresh Token 支持 `HttpOnly; SameSite=Lax` Cookie 或刷新接口显式传入。
- **服务端身份解析**：`SecurityContext` 唯一来源为已验签 JWT，**严禁读取或信任请求体/参数中的 `curUser`**。
- **权限码格式**：`<domain>:<resource>:<action>`（例如 `datamid:datasource:view`、`datamid:model:execute`、`platform:bizdate:update`），同时兼容映射老表 `tm_module.PERMITTAG` / `tm_module_btn.PERMITTAG`。
- **错误码对齐 Phase 1**：未登录/Token 失效返回 `70001`/`70002`（HTTP 401）；无权限返回 `70003`（HTTP 403）；账号锁定返回 `70004`（HTTP 423）；验证码错误/过期返回 `10001`（HTTP 400）。

### 4.2 真实基线 MySQL 表锚定（基于 `cebrisk_2.sql`）
- **认证与用户**：`sys_users`（PK `USERID`，`PASSWORD varchar(64)` 存 60 位 BCrypt 哈希，`STATUS`、`ADMINFLAG`、`ERRORTIMES`、`LASTERRORTIME`、`EFFECTFLAG`）、`tm_user_lock`（PK `ID`，`USER_ID`、`ERROR_COUNT`、`LOCK_END_TIME`、`USER_STATUS`）、`sys_users_pwd_his`（PK `(USERID, TIMES)`）、`sys_captcha_code`（PK `id`，`captcha_value`、`expiration_time`）。
- **RBAC 权限**：`tm_sys_role`、`tm_sys_userrole`、`tm_module`（合并 `SYSID IN ('GD-ZHFX', 'TICM-ZT')` 且 `TM_FLAG='E' AND EFFECTFLAG='E'`）、`tm_module_btn`、`tm_role_module_permit`、`tm_role_btn_permit`。
- **公共服务**：`sys_organ`（PK `ORGID`，`SUPTOTORG`、`ORGNAME`、`EFFECTFLAG`）、三套字典表（`tm_sttc_datadict` / `sys_datadict`+`sys_datadict_list` / `jxu_datadict`+`jxu_datadict_list`）、双平台日表（`sys_date` + `jxu_sys_date`）、用户偏好（`sys_table_sort`、`li_user_search_condition`、`tm_user_view_tree`）、下载中心（`export_task` 保留历史列 `REUSLT_FILE`、`user_download_task`）。

### 4.3 前端扩展槽契约（`registerExtension`）
`apps/risk-portal` 暴露标准扩展注册协议：`ExtensionManifest { id, name, routes?, menuOverrides?, dashboardWidgets?, setup? }`，构建期通过 `VITE_CUST_EXT` 环境变量按需装配客户定制子包，标品主干零改动。

---

## 5. 全局不变量与防回归红线

1. **后端架构门禁不退化**：Phase 1 的 `ArchitectureGatesTest`（Enforcer 黑名单 + ArchUnit 单向依赖 + `datamid-spi` 零框架零业务词）必须持续全绿。
2. **禁止历史认证回流**：严禁引入 Shiro、`com.joyintech.jupiter.upms.*`、`specialadmin -> padmin` 硬编码后门或明文 SM4 密钥。
3. **前端依赖与性能红线**：`apps/*` 仅依赖 `@risk-platform/shared-ui` 与 `packages/*`，禁止 `packages/*` 反向依赖 `apps/*`；禁止页面直接 `import axios` 或全量 `import * as echarts`；大表 >200 行自动启用虚拟滚动（万行渲染 ≤800ms）。
4. **文档同步红线**：Phase 2 收口时，后端与前端 `README.md` 必须反映最新启动命令、环境变量、角色参数与扩展机制。

---

## 6. Task 拆分与串行依赖清单

| 顺序 | Task 文件 | 核心目标 | 前置依赖 |
| :--- | :--- | :--- | :--- |
| **TASK 1** | `phase_2_01_TASK1_AUTH_AND_RBAC.md` | 统一 BCrypt+JWT 认证、验证码、防爆破、合并 RBAC 与 `AuthProviderExt` | Phase 1 完成 |
| **TASK 2** | `phase_2_02_TASK2_PLATFORM_SERVICES.md` | 机构树、三轨统一字典、双表平台日联动缓存、用户偏好、下载中心与中台只读管理端点 | 依赖 TASK 1 |
| **TASK 3** | `phase_2_03_TASK3_UI_MONOREPO_AND_SHARED.md` | `risk-platform-ui` Monorepo 与 `shared-ui`（Element Plus+Tailwind+虚拟表格+ECharts+SSE） | 可与 TASK 1/2 并行 |
| **TASK 4** | `phase_2_04_TASK4_DATAMID_ADMIN_PAGES.md` | `packages/datamid-admin` 5 个核心中台运维页（直连 Phase 1/2 真实接口） | 依赖 TASK 2、3 |
| **TASK 5** | `phase_2_05_TASK5_PORTAL_EXT_AND_NGINX.md` | `apps/risk-portal` 工作台、下载中心抽屉、前端扩展槽、Nginx 模板与双仓库 `README.md` 维护 | 依赖 TASK 1 ~ 4 |