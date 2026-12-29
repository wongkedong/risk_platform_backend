# TASK-0.1：老系统资产盘点与废弃清单

- **前置依赖**：无（最先执行）
- **目标产物**：`docs/phase0/01_audit_and_decommission.md`

---

请执行重构计划的【TASK-0.1：老系统资产盘点与废弃清单】，扫描当前工作区内的 `jxdatamid`、`service-limitmanage`、`adapter`（以及工作区内存在的 `ycweb`、`dpweb`）源码与配置，输出文档至 `docs/phase0/01_audit_and_decommission.md`。

请重点读取并分析以下源码范围（不要遗漏隐藏配置）：
1. 各服务的父子 `pom.xml`、`application*.yml`、`dubbo/*.xml`、`hazelcast*.yaml`、`ehcache.xml`、`jixu-ehcache.xml`、`imagehelper*` 及 `webapp/WEB-INF/lib` 目录。
2. `jxdatamid` 中的 `jixuscripts/{ck,mysql,oracle,pg}`、`dao`、`chdao` 及定时任务（`cronjob`、`dcm/cron`、`export/cron`、`batchSplitJob`）。
3. `service-limitmanage` 中的 `fxjx_batch`、`fxjx_base`、`fxjx_common` 及 `limit_manage/api/` 下所有业务子模块。
4. `adapter` 中的 `JixuBasic`、`JixuUtil`、`JixuAdapter` 及 `resources/static/data/adp_forms`。
5. 私有包依赖排查：全局搜索 `com.joyintech.*`（如 `jupiter.upms`、`jupiter.cache`、`writable_ck`、`jixu`）以及 `WEB-INF/lib` 里的本地 JAR，查清它们在代码中的真实调用点与替代方案。

输出文档必须包含以下章节与表格：

## 1. 中间件与历史包袱清退清单
- 以表格列出：组件/配置项 | 所在服务与文件路径 | 当前实际用途 | 处置标签（彻底删除 / 替换为轻量标准件 / 保留兼容） | 清理风险与注意点。
- 必须覆盖：Dubbo、Feign、Eureka、Gateway、Hazelcast、Ehcache、Spring Batch、本地 `WEB-INF/lib` JAR、`com.joyintech.*` 私有能力、`JixuBasic`、`adp_forms`。

## 2. `limit_manage/api` 全量业务模块盘点表
- 逐一列出 `limit_manage/api/` 下所有子目录：模块名 | 推测业务职责 | 控制器接口数量 | 是否存在跨域调用或调 `fin`/`datamid` | 活跃度初步判断（核心高频 / 常规保留 / 疑似死代码或测试代码） | 建议处置方式。
- 特别标出代码中无任何入口引用、明显废弃或重复的模块。

## 3. 多数据库与方言依赖矩阵
- 汇总全系统实际使用的数据库类型（MySQL、PostgreSQL、ClickHouse、Oracle 等），列出特有方言语法、批量写入机制（特别是 ClickHouse 写入方式）与存储过程/脚本位置。

## 4. 定时任务与批处理总账
- 扫描所有注解定时任务、XML 调度配置、`dcm`、`batchSplitJob`、`fxjx_batch`、`export/cron`，列出所有隐蔽后台任务及其触发方式。

## 5. 前后端割裂点与鉴权入口盘点
- 梳理登录鉴权、验证码、会话/Token 机制、菜单权限接口，以及 `ycweb` 跳转 `dpweb` 的入口与公共下拉框/配置接口清单（若前端源码不在工作区，基于后端 `limit_manage` 和 `datamid` 的 Controller 与鉴权过滤器反推并标注待确认项）。

## 6. 风险与待人工确认清单
- 列出源码中无法仅靠静态分析判断死活或业务价值的疑点，供人工快速拍板。