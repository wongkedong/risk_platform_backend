# Phase 4A — TASK 4：Docker 生产化限流编排、`lite`/`full` 双规格与备份恢复脚本

> **所属阶段**：Phase 4A（4B：聚焦 Docker Compose 生产级交付形态）
> **前置依赖**：TASK 1 ~ TASK 3 全部完成

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. **升级 `deploy/docker/docker-compose.yml` 为生产级编排**：
   - 为 4 个核心容器补齐 CPU 与内存硬限额（`deploy.resources.limits` / `mem_limit`、`cpus`），配置日志滚动（`json-file` `max-size: 50m`, `max-file: 5`）与 `restart: unless-stopped`；
   - `risk-app` 固化容器感知 JVM 参数：`-XX:MaxRAMPercentage=70.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError`，并挂载 `./ext:/app/ext:ro`；
   - 新增可选 **`redis` Profile**（`profiles: ["redis"]`，镜像 `redis:7-alpine`，带健康检查与内存上限），配合 `PLATFORM_CACHE_PROVIDER=redis` 启用集群缓存模式。
2. **落地双规格环境变量预设**：
   - `deploy/docker/.env.lite.example`（**轻量版**：仅开启 `masterdata`、`monitoring`、`integration` + `caffeine` 缓存，关闭 `fivelevel`、`threelist`、`performance`、`stresstest`，适合中小客户 4C8G 单机部署）；
   - `deploy/docker/.env.full.example`（**完整版**：开启全部 7 个垂直切片 + 可选 `redis` Profile，适合中大型理财子/银行）。
3. **提供数据卷备份与恢复脚本**：
   - `deploy/docker/backup.ps1`：一键导出 MySQL（`mysqldump --single-transaction`）与 ClickHouse 表结构/关键快照至 `deploy/docker/backups/<timestamp>/`；
   - `deploy/docker/restore.ps1`：从指定备份目录安全恢复并执行健康校验。
4. **双规格装配自动化验证测试**：新增 `DualEditionAssemblyTest`，分别在 `lite` 与 `full` 配置下启动 Spring 上下文，验证 `lite` 模式下禁用切片的 Controller、DeleteGuard、DashboardWidget 与 `capabilities` 零残留。

### Out-of-Scope（本 Task 严禁触碰）
- 不编写裸机离线安装包、`systemd` unit 或宿主机 `cgroups` 脚本（4B 已明确暂缓）。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **修改** `deploy/docker/docker-compose.yml`
- **新增** `deploy/docker/.env.lite.example` & `deploy/docker/.env.full.example`
- **新增** `deploy/docker/backup.ps1` & `deploy/docker/restore.ps1`
- **新增** `risk-app/src/test/java/com/jxrisk/app/DualEditionAssemblyTest.java`

---

## 3. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T4A-4-01 | 正常/编排 | 分别用 `.env.lite.example` 与 `.env.full.example`（含 `--profile redis`）执行 `docker compose config` | 语法校验零错误，资源限额与环境变量正确展开 |
| T4A-4-02 | 边界/双规格 | 运行 `DualEditionAssemblyTest` 对比 `lite` 与 `full` 上下文 | `lite` 仅含 3 个切片，`fivelevel`/`threelist`/`performance`/`stresstest` 路由与卡片零残留 |
| T4A-4-03 | 正常/运维 | 在运行中的沙箱执行 `backup.ps1` | 成功生成带时间戳的 MySQL 备份文件且文件非空 |

---

## 4. 完成定义（DoD）与可执行验收命令

```bash
mvn test -pl risk-app -Dtest="DualEditionAssemblyTest,ArchitectureGatesTest"
cd deploy/docker
docker compose --env-file .env.lite.example config > /dev/null
docker compose --env-file .env.full.example --profile redis config > /dev/null
```