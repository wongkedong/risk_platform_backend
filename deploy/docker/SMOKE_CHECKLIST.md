# Phase 3B_A 10 分钟人工点检清单

> 前置条件：`risk-platform-backend/deploy/docker/docker-compose.yml` 4 容器已启动且全部 `healthy`；已在 `deploy/docker/` 下由 `.env.example` 生成 `.env`。
>
> 推荐先执行自动冒烟：
>
> ```powershell
> cd F:\company\risk-platform-backend
> pwsh -File deploy/docker/smoke-test.ps1
> # 若本机只有 Windows PowerShell 5.1：
> powershell -ExecutionPolicy Bypass -File deploy\docker\smoke-test.ps1
> ```
>
> 预期 23 项检查全部 `[PASS]`，退出码 `0`。演示账号：`padmin / Admin@12345`（超级管理员）、`demo / Admin@12345`（普通业务账号）。

## 0～1 分钟：容器与访问入口

- [ ] 执行 `docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env ps`：`mysql`、`clickhouse`、`risk-app`、`risk-portal` 全部 `Up (healthy)`。
- [ ] 访问 `http://localhost:8080/`：打开统一登录页，静态资源正常加载；后端直连 `http://localhost:18080/actuator/health` 返回 `{"status":"UP"}`。
- [ ] 未登录直接访问 `http://localhost:8080/api/v1/platform/profile` 返回 HTTP `401`（错误码 `70001`）。

## 1～2 分钟：登录、菜单与主题

- [ ] 输入验证码并登录 `padmin / Admin@12345`；顶部平台日显示 `2026-12-30`，侧边栏出现 5 个分组、15 个已迁移页面菜单（中台配置 5、主数据 5、风险监控 3、五级分类 1、三单管理 1）。
- [ ] 退出后使用 `demo / Admin@12345` 登录：仅展示业务菜单（不展示中台配置的 5 个页面），确认 RBAC 菜单裁剪生效。
- [ ] 点击顶栏“深色模式/浅色模式”反复切换：全站 CSS 变量与主题状态即时生效；刷新页面后仍保持所选主题（`localStorage` 键 `risk-platform-theme`，根节点 `data-theme` 与 `dark` class 同步）。

## 2～4 分钟：15 个核心页面只读数据

- [ ] 中台配置：数据源管理（2 条数据源）、模型调试与试跑（含 `DEMO_INDICATOR_LIST`）、ETL 插件与跑批、ACL 异步任务监控、缓存治理与失效审计均能加载且无 4xx/5xx。
- [ ] 主数据管理：组合主数据（5 个演示组合）、标的主数据（8 个演示标的）、分类维度规则（5 个分类节点及规则）、标签体系（4 个演示标签）、基准与曲线（3 个基准方案 + `DEMO_CURVE_001` 曲线 6 个期限点折线图）。
- [ ] 风险监控：监管概览（正常/预警/违规统计与趋势图）、指标配置（4 个指标、4 个参数、4 条组合监控点、3 个组合包、3 条特定资产）、整改与监控日志（3 条整改主单、5 条明细、5 条日志）均有演示数据。
- [ ] 五级分类：5 条分类记录正常展示，包含 `FUND_SORCE` 资金来源字段与五级分类字典项。
- [ ] 三单管理：1 个有效批次、3 条汇总、5 条明细正常展示，包含 `CUSTER_NAME` 等历史列语义数据。

## 4～5 分钟：表格排序持久化与虚拟滚动

- [ ] 在“组合主数据”等列表页点击列头排序并切换列显隐，刷新页面或退出重登：排序与列显隐自动恢复；`sys_table_sort` 中存在当前用户与对应 `table_id`（如 `md-portfolios`）的记录。
- [ ] 将任一列表扩充至 `> 200` 行（可通过批量导入/接口造数或临时扩充演示数据）：表格自动启用 `<FinanceTable>` 虚拟滚动，滚动流畅，DOM 中仅渲染可视区域附近的行。

## 5～6 分钟：DeleteGuard 删除守卫拦截

- [ ] 在“组合主数据”删除 `DEMO_PTL_001`（已被 `li_portfolio_indicator` 监控点引用）：前端提示删除被拦截，接口返回 HTTP `409`、错误码 `61001`，组合仍在列表中。
- [ ] 在“标的主数据”删除 `DEMO_AST_001`（已被五级分类/三单明细引用）：同样被拦截并返回 HTTP `409`、错误码 `61001`，标的未被删除。
- [ ] 可选接口复核：
  ```bash
  curl -i -X DELETE "http://localhost:8080/api/v1/md/portfolios/DEMO_PTL_001?bizDate=2026-12-30" \
    -H "Authorization: Bearer <accessToken>"
  ```

## 6～7 分钟：SSE 进度与不缓冲验证

- [ ] 在五级分类工作台或三单管理触发一次导出，打开右上角“下载中心”，确认真实跟踪任务 `taskId` 出现并接收进度事件。
- [ ] 浏览器 DevTools → Network：`/api/v1/acl/tasks/<taskId>/events/stream` 为 `text/event-stream` 长连接且持续接收，无整包缓冲；可同时执行：
  ```bash
  curl -N -H "Authorization: Bearer <accessToken>" \
    http://localhost:8080/api/v1/acl/tasks/<taskId>/events/stream
  ```
- [ ] 核对 `risk-platform-ui/deploy/nginx/risk-platform.conf` 的 `/api/v1/acl/tasks/` 配置包含 `proxy_buffering off;`、`proxy_cache off;`、`X-Accel-Buffering no`。

## 7～9 分钟：切片开关裁剪验证（`features.fivelevel.enabled=false`）

- [ ] 编辑 `deploy/docker/.env`，将 `FEATURES_FIVELEVEL_ENABLED=false`；在 `risk-platform-backend` 根目录执行：
  ```bash
  docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env up -d risk-app
  ```
- [ ] 等待 `risk-app` healthy 后重新登录：`GET /api/v1/platform/capabilities` 不包含 `fivelevel` 模块；侧边栏不再展示“五级分类工作台”；直接访问 `http://localhost:8080/fivelevel/workbench` 被路由守卫重定向至 `/403`；`GET /api/v1/fivelevel/classifications` 返回 `404`。
- [ ] 将 `FEATURES_FIVELEVEL_ENABLED=true` 恢复并重新执行 `docker compose ... up -d risk-app`：重新登录后“五级分类工作台”与接口恢复。

## 9～10 分钟：收口复核与重置

- [ ] 再次执行 `pwsh -File deploy/docker/smoke-test.ps1`：23/23 `[PASS]`、退出码 `0`。
- [ ] 演示结束需要清空数据时执行 `docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env down -v`；下次 `up -d` 会重新执行 `initdb` 下的 88+46 张表与合成种子脚本。
