# ADR-0040 个人令牌与机器应用的归属和验证方式

2026-12-15 已实施。补充 [ADR-0026](0026-system-authorization-data-access-execution.md) 的凭据存储边界。

## 决定

- `ont-access` 管理 `ont_access_credential`，仅保存个人令牌的验证摘要、生命周期元数据或机器应用的服务账号绑定。绑定依赖签发者和稳定主体。Keycloak 管理机器密钥。
- `ont-basic-service` 继续管理身份映射、组织授权、角色、权限、菜单和审计。普通角色可委派的范围通过 `ont-core` 的 `MachineRoleProvider` 获取。两个模块之间没有直接依赖、跨模块表查询或外键。
- 应用使用 Spring Security 的无状态 Resource Server 链解析 Bearer 请求。外部身份只保留本次调用允许的权限，不携带管理员角色。受保护的接口复用现有方法授权。
- 调用 Keycloak 时不持有数据库写锁。个人令牌轮换在同一事务锁定旧记录、复核持有人和版本、撤销旧值并签发新值。授权通过后，条件更新再次校验凭据版本、状态和有效期，再记录最后使用时间。并发撤销先提交时，未通过复核的请求终止。已授权且完成复核的在途请求可完成。
- 审计沿用提交后独立处理的事件，限定为凭据标识、操作人、版本和业务摘要。禁止发布原始凭据、摘要字段、密钥或原始身份平台响应。

## 取舍和验证

外部调用依赖身份目录在线可用。每次读取授权增加一次目录校验的成本，避免用离线身份副本放行已停用的主体。具体时限、配置和故障处理见[身份接入设计](../design/foundation-identity.md#外部访问凭据)。

`scripts/check-boundaries.py` 限定凭据迁移和仓储，继续禁止访问其他模块的授权表。默认回归覆盖并发轮换、撤权、过期、越权和签名验证。显式执行 `mvn -f backend/pom.xml -Dtest=KeycloakCredentialIT -Dsurefire.failIfNoSpecifiedTests=false test` 可用固定版本的 Keycloak 和 PostgreSQL 容器验证真实签发、访问及本地失效。
