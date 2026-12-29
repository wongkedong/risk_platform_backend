# Phase 2 — TASK 5：`apps/risk-portal` 统一门户、扩展槽、Nginx 模板与双仓库 README 维护

> **所属阶段**：Phase 2 收口验收（统一工作台 + 客户前端扩展 + 运维部署模板 + 文档同步）
> **前置依赖**：TASK 1 ~ TASK 4 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `apps/risk-portal` 实现 **统一登录页与现代多标签工作台壳层**：
   - 登录页：对接 `GET /api/v1/auth/captcha` 与 `POST /api/v1/auth/login`，支持回车提交与锁定/错误提示。
   - 路由守卫与动态菜单：登录后拉取 `/api/v1/platform/profile` 与 `/api/v1/platform/capabilities`，将 `createDatamidAdminRoutes()` 与已激活模块路由按权限动态挂载；普通用户看不到中台配置菜单，管理员点击中台配置在当前工作台内平滑切换（零跳转、零二次登录）。
   - 顶栏全局能力：明暗主题切换、当前平台日展示（管理员支持推进平台日弹窗）、全局“下载中心”抽屉（对接 `GET /api/v1/platform/downloads` 与 SSE 进度通知）、修改密码与安全登出。
2. 实现 **前端客户扩展槽（`registerExtension`）与 1 个冒烟扩展样例**：支持通过环境变量 `VITE_CUST_EXT=smoke` 在打包期挂载客户专属路由与页面，不传该变量时零冗余打入标品。
3. 产出 **全环境标准 Nginx 配置模板（`deploy/nginx/risk-platform.conf`）** 与前端多阶段构建 `Dockerfile`（仅托管 Vue 3 SPA + 反代 `/api/v1/**` + 为 SSE 路径关闭 `proxy_buffering`）。
4. **维护双仓库 `README.md`**（方便后期查阅与新人/AI 快速上手）：
   - 更新 `risk-platform-backend/README.md`：记录 4 模块结构、JDK17/Maven 构建与门禁命令、轻量单进程 vs 多角色启动参数（`--app.role`）、`./plugins` 与 `./ext` 外挂用法、核心环境变量与认证初始化说明。
   - 创建/更新 `risk-platform-ui/README.md`：记录 pnpm Monorepo 3 包结构、本地开发与构建命令、Element Plus + Tailwind + 虚拟表格规范、客户前端扩展 `VITE_CUST_EXT` 用法及 Nginx 部署说明。

### Out-of-Scope（本 Task 严禁触碰）
- 不在 Nginx 配置中添加任何指向老 `limit_manage`、`ycweb`、`dpweb`、`jxdatamid` 的过渡代理规则。
- 不开发 Phase 3 的具体业务域页面。

---

## 2. 涉及文件清单

### 前端仓库 `risk-platform-ui/`
- **新增** `apps/risk-portal/vite.config.ts`、`apps/risk-portal/index.html`、`apps/risk-portal/src/main.ts`、`apps/risk-portal/src/App.vue`
- **新增** `apps/risk-portal/src/stores/authStore.ts`（Token、用户信息、权限码、capabilities 状态）
- **新增** `apps/risk-portal/src/router/index.ts` & `guards.ts`（动态路由挂载、权限守卫、403/404 兜底）
- **新增** `apps/risk-portal/src/layouts/PortalLayout.vue`（侧边栏菜单、多标签页、顶栏平台日/主题/下载中心抽屉）
- **新增** `apps/risk-portal/src/pages/LoginPage.vue`、`HomePage.vue`、`ForbiddenPage.vue`
- **新增** `apps/risk-portal/src/components/DownloadCenterDrawer.vue`
- **新增** `apps/risk-portal/src/extensions/`（`registry.ts`：`registerExtension` 协议、`smokeExt.ts`：冒烟扩展样板）
- **新增** `deploy/nginx/risk-platform.conf` & `deploy/docker/Dockerfile`
- **新增** `README.md`（前端仓库完整使用与架构说明）

### 后端仓库 `risk-platform-backend/`
- **修改/新增** `README.md`（同步 Phase 1 + Phase 2 完整后端架构、启动、认证、外挂与测试指南）

---

## 3. 详细技术规格

### 3.1 动态路由与能力裁剪规则
- 路由守卫在已登录且路由未初始化时，并行调用 `GET /api/v1/platform/profile` 与 `GET /api/v1/platform/capabilities`。
- 仅当路由 `meta.permission` 命中用户 `permissions`（或管理员放行）**且**对应模块在 `capabilities` 中已启用时，才通过 `router.addRoute` 挂载并渲染至侧边栏菜单。

### 3.2 Nginx 标准配置要点（零历史包袱）
- `location /`：`try_files $uri $uri/ /index.html;`（SPA History 路由兜底），对 `index.html` 禁用缓存，对 `assets/` 启用长缓存。
- `location ^~ /api/v1/acl/tasks/`（含 `/events/stream`）：显式设置 `proxy_buffering off;`、`proxy_cache off;`、`proxy_read_timeout 3600s;`、`add_header X-Accel-Buffering no;`。
- `location ^~ /api/v1/`：反代至 `risk-app` 后端，透传 `X-Real-IP`、`X-Forwarded-For`、`X-Request-Id`。

### 3.3 README.md 必备章节规范
两份 `README.md` 均必须包含：**项目定位与目录结构、环境要求、本地一键启动步骤、核心配置/环境变量表、插件/外挂扩展指南、验收测试命令**，严禁出现明文生产密码或已废弃的老系统命令。

---

## 4. 依赖与防回归约束

- 前端生产构建 `pnpm build` 必须零报错，且主入口首包 JS（gzip）满足 Phase 0 基线 `<= 300KB`（通过路由懒加载与 ECharts 按需引入保障）。
- 后端 `mvn clean verify` 必须保持全绿。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-5-01 | 正常 | 管理员登录 `risk-portal` → 侧边栏点击“中台配置”各子菜单 | 工作台内无缝打开 5 个中台管理页，无跨页跳转、无二次登录 |
| T2-5-02 | 正常/权限 | 普通业务用户登录 `risk-portal` 并手动在地址栏输入 `/datamid/datasources` | 侧边栏不显示中台菜单，地址栏直访被守卫拦截跳转 `/403` |
| T2-5-03 | 正常/扩展 | 分别以 `VITE_CUST_EXT=smoke` 与不设该变量执行 `pnpm build` | 前者包含冒烟扩展路由与页面；后者产物体积不含扩展代码 |
| T2-5-04 | 正常/部署 | 使用 `nginx -t -c deploy/nginx/risk-platform.conf` 校验配置 | 语法校验通过，且确认无任何老路径代理残留 |
| T2-5-05 | 文档 | 检查 `risk-platform-backend/README.md` 与 `risk-platform-ui/README.md` | 6 大必备章节齐全，命令与实际工程路径 100% 一致 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 统一门户、中台内嵌、下载中心抽屉、前端扩展槽、Nginx 模板与双仓库 `README.md` 全部完成并通过构建与校验，Phase 2 正式收口。

### 可执行验收命令
```bash
# 1. 前端全量类型检查、代码规范、单测与生产构建
cd F:\company\risk-platform-ui
pnpm -r typecheck
pnpm -r lint
pnpm -r test
pnpm --filter @risk-platform/risk-portal build

# 2. 验证带客户扩展槽的构建
VITE_CUST_EXT=smoke pnpm --filter @risk-platform/risk-portal build

# 3. 后端全量回归与门禁复核
cd F:\company\risk-platform-backend
mvn clean verify
```