# Phase 3B_A — TASK 4：一键冒烟脚本 `smoke-test.ps1`、手工点检与双仓库 README 维护

> **所属阶段**：Phase 3B_A 收口验收（自动化冒烟 + 演示就绪 + 文档同步）
> **前置依赖**：TASK 1 \~ TASK 3 全部完成且 4 容器健康运行

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）

1. 编写 **`risk-platform-backend/deploy/docker/smoke-test.ps1`**（PowerShell 一键冒烟脚本，零第三方依赖）：

   * 自动检查 `http://localhost:8080` 前端入口与 `/actuator/health` 后端健康检查；

   * 验证登录流（获取验证码 / 登录拿 JWT / 带 Bearer Token 请求 `/api/v1/platform/profile` 与 `/api/v1/platform/capabilities`）；

   * 逐一探测 **15 个核心页面的主列表只读 API**（数据源、模型、插件、任务、缓存、组合、标的、分类树、标签、基准、监控概览、监控指标、整改、五级分类、三单），打印 `[PASS]` / `[FAIL]` 汇总与耗时；

   * 探测 1 次只读 SQL 模型试跑与未认证请求返回 `401` 安全检查。

2. 在 `risk-platform-backend/deploy/docker/SMOKE_CHECKLIST.md` 固化 **10 分钟人工点检清单**（含明暗主题、虚拟滚动、列排序持久化、DeleteGuard 拦截、SSE 进度及 `features.fivelevel.enabled=false` 切片开关裁剪验证步骤）。

3. **维护双仓库 `README.md`**：

   * 更新 `risk-platform-backend/README.md`：新增「Docker 一键部署与数据库瘦身（752→134）」章节，写清 `up` / `down` / 重置数据卷命令、演示账号提示、环境变量与国内镜像加速提示。

   * 更新 `risk-platform-ui/README.md`：补充与后端 `docker-compose.yml` 联动的容器访问地址及常见排查项（菜单为空、SSE 缓冲、代理地址）。

### Out-of-Scope（本 Task 严禁触碰）

* 不引入重型 E2E 框架（如 Playwright/Cypress）；仅使用轻量 PowerShell 冒烟脚本 + 人工点检清单。

* 不修改任何 Phase 1～3B 的既有业务契约。

## 2. 涉及文件清单

* **新增** `risk-platform-backend/deploy/docker/smoke-test.ps1`

* **新增** `risk-platform-backend/deploy/docker/SMOKE_CHECKLIST.md`

* **修改** `risk-platform-backend/README.md`

* **修改** `risk-platform-ui/README.md`

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 | 
| ----- | ----- | ----- | ----- | 
| T3BA-4-01 | 正常 | 在 4 容器运行状态下执行 `.\deploy\docker\smoke-test.ps1` | 全部检查项输出 `[PASS]`，退出码为 `0` | 
| T3BA-4-02 | 异常/安全 | 脚本校验无 Token 访问受保护接口 | 返回 HTTP `401` | 
| T3BA-4-03 | 文档 | 复核 `SMOKE_CHECKLIST.md` 与双仓库 `README.md` | 命令、端口、表瘦身数字与实际配置 100% 一致 | 

## 4. 完成定义（DoD）与可执行验收命令

```
# 1. 运行一键冒烟验证脚本
cd F:\company\risk-platform-backend
pwsh -File deploy/docker/smoke-test.ps1

# 2. 验证重置数据卷命令可查阅（演示结束后按需清理）
# docker compose -f deploy/docker/docker-compose.yml down -v

```