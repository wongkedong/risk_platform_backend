# Phase 2 — TASK 1：统一 BCrypt + JWT 认证、验证码、RBAC 与 `AuthProviderExt`

> **所属阶段**：Phase 2（后端安全与权限底座）
> **前置依赖**：Phase 1 全部完成且 `mvn clean verify` 全绿

---

## 1. 任务目标与严格边界

### In-Scope（本 Task 必须完成）
1. 在 `risk-app/platform/auth` 落地全新 **BCrypt + JWT（Access Token + Refresh Token）** 认证体系，基于 Spring Security 6 无状态过滤链实现。
2. 实现图形验证码（写/校验 `sys_captcha_code`，TTL 2 分钟，校验后即删防重放）、连续失败防爆破锁定（写 `tm_user_lock` 与 `sys_users.ERRORTIMES`，默认 5 次锁定 30 分钟）、改密与历史密码防重（`sys_users_pwd_his`）。
3. 落地 **`AuthProviderExt`** 默认实现（`DefaultDbAuthProvider`），支持 `./ext` 客户外挂包通过 `@Primary` 无缝接管登录认证（如行内 SSO/IAM）。
4. 在 `risk-app/platform/rbac` 落地统一 RBAC 权限服务：兼容读取 `tm_sys_role`、`tm_sys_userrole`、`tm_module`（合并 `GD-ZHFX` 与 `TICM-ZT`）、`tm_module_btn`、`tm_role_module_permit`、`tm_role_btn_permit`，提供 `GET /api/v1/platform/profile`（返回用户信息、合并菜单树、按钮权限码集合）与方法级权限校验（`@PreAuthorize`）。
5. 提供 1 份测试/初始化用 Flyway 或可选 Seed 工具脚本，用于在测试环境将管理员账号密码初始化为 BCrypt 哈希。

### Out-of-Scope（本 Task 严禁触碰）
- 不兼容老 UPMS 密文验证、不引入 Shiro、不保留 `specialadmin -> padmin` 后门。
- 不实现机构管理 CRUD、字典、平台日、偏好设置（留给 TASK 2）。
- 不修改 Phase 1 的 `datamid-spi` 与 `datamid-plugins`。

---

## 2. 涉及文件清单

所有路径相对于 `risk-platform-backend/`：
- **修改** `risk-app/pom.xml`（引入 `spring-boot-starter-security`、JWT 库如 `jjwt`、轻量验证码库）
- **修改** `risk-ext-api/src/main/java/com/jxrisk/ext/api/ErrorCode.java`（补充 `70004` 账号锁定、`70005` 历史密码重复等细分码）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/auth/`（`SecurityConfig.java`、`JwtTokenProvider.java`、`JwtAuthenticationFilter.java`、`DefaultDbAuthProvider.java`、`CaptchaService.java`、`AccountLockService.java`、`AuthController.java`、`AuthRepository.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/rbac/`（`RbacRepository.java`、`RbacMenuService.java`、`ProfileController.java`）
- **新增** `risk-app/src/main/java/com/jxrisk/app/platform/auth/CurrentUserContext.java`（唯一服务端身份读取工具，替代旧 `curUser`）
- **修改** `risk-app/src/main/resources/application.yml`（新增 `platform.security.jwt.*`、`platform.security.captcha.*`、`platform.security.lock.*` 配置项，密钥均通过环境变量注入）
- **新增** `risk-app/src/test/java/com/jxrisk/app/platform/auth/`（登录/验证码/爆破锁定/Token 刷新/RBAC 菜单合并/外挂 `@Primary` 覆写集成测试）

---

## 3. 详细技术规格

### 3.1 认证 API 契约（全部返回 `ApiResponse<T>`）
- `GET /api/v1/auth/captcha`（白名单）：生成 4 位数字字母验证码，写入 `sys_captcha_code`（`id`, `captcha_value`, `expiration_time`），返回 `{ captchaId, imageBase64, expiresInSeconds }`。
- `POST /api/v1/auth/login`（白名单）：入参 `{ username, password, captchaId, captchaCode }`；校验顺序：验证码（可配置开关，生产默认开启）→ 账号锁定检查 → `AuthProviderExt.authenticate(...)`（默认 BCrypt 校验 `sys_users.PASSWORD`）→ 成功重置 `ERRORTIMES=0` 并签发 `{ accessToken, refreshToken, expiresIn }`；失败累加错误次数，达阈值（默认 5）写 `tm_user_lock(USER_STATUS=1)` 返回 `70004`。
- `POST /api/v1/auth/refresh`（白名单）：校验 Refresh Token 签发新 Access Token。
- `POST /api/v1/auth/logout`（需认证）：将当前 Token `jti` 写入轻量黑名单缓存（TTL = 剩余有效期）。
- `POST /api/v1/auth/password`（需认证）：校验旧密码、新密码复杂度及 `sys_users_pwd_his` 最近 3 次防重，更新 `sys_users.PASSWORD` 为新 BCrypt 哈希并记录历史。

### 3.2 统一 RBAC 菜单合并规则
- `GET /api/v1/platform/profile`（需认证）：
  - 从 `CurrentUserContext` 获取 `userId`、`orgId`、`adminFlag`（严禁从请求参数取）。
  - 超级管理员（`ADMINFLAG = 'S'` 或 `USERID = 'padmin'`）查询 `tm_module` 中 `SYSID IN ('GD-ZHFX', 'TICM-ZT') AND TM_FLAG = 'E' AND EFFECTFLAG = 'E'` 的全量菜单；普通用户通过 `tm_sys_userrole` → `tm_role_module_permit` / `tm_role_btn_permit` 过滤。
  - 按 `FUMODULEID` 与 `ORDE` 组装树形结构，返回 `{ user, roles, permissions: string[], menus: MenuNode[] }`。

### 3.3 白名单收口红线
- 仅放行：`/api/v1/auth/captcha`、`/api/v1/auth/login`、`/api/v1/auth/refresh`、`/actuator/health/**`、Phase 1 的 `fin` 反向兼容路径（受内网/签名保护）及 `/internal/acl/batch-callback`（受 HMAC 保护）。
- 所有 `/api/v1/**` 其余接口默认要求有效 JWT；未认证统一返回 HTTP 401 + `ApiResponse(code="70001")`，无权限返回 HTTP 403 + `ApiResponse(code="70003")`。

---

## 4. 依赖与防回归约束

- **不破坏 Phase 1 门禁**：`ArchitectureGatesTest` 必须持续通过；`platform/auth` 与 `platform/rbac` 不得依赖 `features.*` 或引入老包名。
- **不破坏 Phase 1 ACL 端点**：确保 `FinInboundLegacyController` 与 `AclBatchCallbackController` 的既有集成测试在开启 Spring Security 后依然全绿。

---

## 5. 验收测试矩阵

| 用例编号 | 场景类型 | 测试内容 | 预期结果 |
| :--- | :--- | :--- | :--- |
| T2-1-01 | 正常 | 获取验证码 → 正确账号密码登录 → 携带 Bearer Token 请求 `/api/v1/platform/profile` | 登录返回有效 JWT，profile 返回合并后的 `GD-ZHFX` + `TICM-ZT` 菜单树与权限码 |
| T2-1-02 | 异常/安全 | 验证码错误、过期或重复使用同一 `captchaId` | 拒绝登录，返回 `10001` |
| T2-1-03 | 异常/防爆破 | 连续 5 次输入错误密码 | 第 5 次触发锁定写 `tm_user_lock`，第 6 次即便密码正确仍返回 `70004`（HTTP 423） |
| T2-1-04 | 异常/越权 | 无 Token 访问受保护接口，或普通用户访问管理员专属接口 | 分别返回 HTTP 401（`70001`）与 HTTP 403（`70003`） |
| T2-1-05 | 边界/扩展 | 在测试上下文注册 `@Primary` 的自定义 `AuthProviderExt` Bean | 登录流程自动路由至自定义实现，`DefaultDbAuthProvider` 不被调用 |

---

## 6. 完成定义（DoD）与可执行验收命令

### DoD
- 统一认证、验证码、防爆破、改密历史校验、RBAC 合并菜单与安全过滤链全部通过单测与集成测试，Phase 1 所有测试零回归。

### 可执行验收命令
```bash
mvn test -pl risk-app -Dtest="*Auth*,*Rbac*,*Acl*,ArchitectureGatesTest"
```