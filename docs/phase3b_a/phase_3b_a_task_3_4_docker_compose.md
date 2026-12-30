# Phase 3B_A — TASK 3：后端 `Dockerfile`、`application-docker.yml` 与 4 容器 `docker-compose.yml`

> **所属阶段**：Phase 3B_A（一键拉起容器化编排）
> **前置依赖**：TASK 1（瘦身 DDL）、TASK 2（演示种子 SQL）

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-platform-backend/` 新增：
   - `Dockerfile`（多阶段构建：`maven:3.9-eclipse-temurin-17` 构建 → `eclipse-temurin:17-jre` 运行，保留 `PropertiesLauncher` 与 `/app/ext` 目录，创建非 root 运行用户）。
   - `.dockerignore`（排除 `.git`、`target`、`docs`、`logs`、`*.md`）。
   - `risk-app/src/main/resources/application-docker.yml`（全部数据库连接、JWT 密钥、切片开关均从环境变量读取，提供合理的容器内默认服务名 `mysql` / `clickhouse`）。
2. 在 `risk-platform-backend/deploy/docker/` 新增：
   - `.env.example`（统一管理端口、DB 账号密码、JWT Secret、`features.*.enabled` 切片开关）。
   - `docker-compose.yml`：编排 **`mysql` + `clickhouse` + `risk-app` + `risk-portal`** 四容器，直接复用同级 `../../../risk-platform-ui` 的 `deploy/docker/Dockerfile` 与 `deploy/nginx/risk-platform.conf`；配置 `depends_on` + `condition: service_healthy` 确保数据库初始化完成后再启动 `risk-app`。

### Out-of-Scope（本 Task 严禁触碰）
- 不修改 `risk-platform-ui/deploy/docker/Dockerfile`（如 Nginx upstream 主机名需适配 Docker 服务名 `risk-app:8080`，做最小化核对与说明）。
- 不引入 Redis、Kafka、Prometheus、ELK 等非必需容器。

---

## 2. 涉及文件清单

- **新增** `risk-platform-backend/Dockerfile`
- **新增** `risk-platform-backend/.dockerignore`
- **新增** `risk-platform-backend/risk-app/src/main/resources/application-docker.yml`
- **新增** `risk-platform-backend/deploy/docker/.env.example`
- **新增** `risk-platform-backend/deploy/docker/docker-compose.yml`

---

## 3. 详细技术规格

### 3.1 `mysql` 容器关键参数
- 镜像：`mysql:8.0`
- 必须包含启动参数：`--lower_case_table_names=1 --character-set-server=utf8mb4 --collation-server=utf8mb4_0900_ai_ci`
- 挂载：`./initdb/mysql:/docker-entrypoint-initdb.d:ro` 与命名数据卷 `mysql_data:/var/lib/mysql`。

### 3.2 `clickhouse` 容器关键参数
- 镜像：`clickhouse/clickhouse-server:24.8`
- 挂载：`./initdb/clickhouse:/docker-entrypoint-initdb.d:ro` 与命名数据卷 `ch_data:/var/lib/clickhouse`。
- 配置 `CLICKHOUSE_DB=chdb` 及合理的内存/ulimit 参数避免本地开发机 OOM。

### 3.3 `risk-app` 与 `risk-portal`
- `risk-app`：`SPRING_PROFILES_ACTIVE=docker`，挂载 `../../ext:/app/ext:ro`，通过 `-Dloader.path=/app/ext` 启动，暴露健康检查 `GET /actuator/health`。
- `risk-portal`：构建上下文指向 `../../../risk-platform-ui`，端口 `${PORTAL_PORT:-8080}:80`；确认 Nginx 配置中 `/api/v1/acl/tasks/` 路径保留 `proxy_buffering off;`（SSE 不缓冲）。

---

## 4. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T3BA-3-01 | 正常 | 执行 `docker compose -f deploy/docker/docker-compose.yml --env-file deploy/docker/.env config` | 语法校验零错误 |
| T3BA-3-02 | 正常 | 执行 `docker compose ... up -d --build` | 4 个容器全部进入 `running` / `healthy` 状态，无反复重启 |
| T3BA-3-03 | 正常 | 访问 `http://localhost:8080` 与 `http://localhost:8080/api/v1/platform/capabilities` | 前端登录页正常打开，capabilities 接口返回已启用切片列表 |

---

## 5. 完成定义（DoD）与可执行验收命令

```bash
cd risk-platform-backend/deploy/docker
cp -n .env.example .env
docker compose config
docker compose up -d --build
docker compose ps
```