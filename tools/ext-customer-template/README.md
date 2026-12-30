# 客户外挂工程模板（`./ext` 生产级脚手架）

独立 Maven 工程，只依赖 `risk-ext-api`（`provided`）与 Spring Boot 自动装配接口，**不依赖 `risk-app`**。打包后放入 `ext/` 目录，主程序通过 `PropertiesLauncher` 的 `-Dloader.path=/app/ext` 热插拔加载，主干代码零侵入。

## 包含样板

- `CustomerZgriskPushListener`：实现 `ExternalRiskPushExt`，订阅 `EVENT_FIVELEVEL_CHANGED` 事件，按配置的 Webhook 推送 JSON。
- `CustomerSsoAuthProvider`：实现 `AuthProviderExt`，支持 HMAC-SHA256 验签的行内 SSO Header（`X-SSO-User` / `X-SSO-Timestamp` / `X-SSO-Signature`）或签名 Token（`X-SSO-Token: base64url(userId).expires.signature`）。
- `CustomerExtAutoConfiguration`：通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 自动装配上述扩展与模块描述。

## 构建与部署

```bash
mvn -f tools/ext-customer-template/pom.xml clean package
copy tools\ext-customer-template\target\customer-ext-1.0.0-SNAPSHOT.jar ext\
java -Dloader.path=./ext -jar risk-app/target/risk-app-1.0.0-SNAPSHOT.jar --app.role=all
```

## 配置项

| 配置键 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `ext.zgrisk.enabled` | `true` | 是否启用 zgrisk 推送 |
| `ext.zgrisk.webhook-url` | 空 | 目标 Webhook 地址，为空时跳过推送 |
| `ext.zgrisk.api-key` | 空 | 可选，写入 `X-Api-Key` 请求头 |
| `ext.zgrisk.timeout-ms` | `3000` | 推送超时毫秒 |
| `ext.sso.enabled` | `true` | 是否接管登录认证（`@Primary`）；设为 `false` 保留默认 DB 认证 |
| `ext.sso.shared-secret` | 空 | HMAC-SHA256 共享密钥（启用 SSO 时必填） |
| `ext.sso.token-header` | `X-SSO-Token` | Token 请求头 |
| `ext.sso.user-header` / `timestamp-header` / `signature-header` | `X-SSO-User` / `X-SSO-Timestamp` / `X-SSO-Signature` | Header 验签模式请求头 |
| `ext.sso.roles-header` / `tenant-header` | `X-SSO-Roles` / `X-SSO-Tenant` | 角色（逗号分隔）与租户请求头 |
| `ext.sso.default-tenant` | `ORG-ROOT` | 未携带租户头时的默认机构 |
| `ext.sso.max-clock-skew-seconds` | `300` | Header 时间戳允许偏差 |
