# ADR-0013：首次初始化状态与管理员稳定身份绑定

- 日期：2026-12-04
- 状态：已采纳；用户要求首次仅配置管理员用户名，并由系统表记录是否完成。

## 决定

系统初始化状态由 ont-basic-service 独立表持久化，管理员授权与审计由 ont-access 保存；不复制 Keycloak 用户目录。
可信 OIDC 用户信息加载后，platform 调用可选 IdentityInitializationService；system 实现扩展并调用 access 公开服务。
保持 system → access → platform 依赖方向，不让 access 读取系统表或让 platform 依赖业务模块。
固定状态行、数据库行锁与共享数据源事务保证跨实例一次性初始化。只按显式 preferred_username 精确匹配进行首次绑定，后续按 issuer/sub 授权。

生成 jOOQ 表对象使用模块 Flyway DDL 作为输入，输出 target/generated-sources，不提交生成物，避免干净构建依赖实际业务库凭据。
该方式替代技术选型早期“只从活 PG 生成”的构建假设；DDL 解释器只用于构建元数据，不作为业务数据库或 PostgreSQL 测试替身。
迁移、实际 SQL、锁及事务必须用 PostgreSQL18 集成测试验证。复杂 PG 特性若超出 DDLDatabase 支持范围，须调整生成机制并保留同一迁移来源。
jOOQ 生成插件与扩展使用项目 BOM 的 jooq.version，Testcontainers 测试依赖由 Boot BOM 管理；不进入产品运行依赖。

## 代价与约束

首次初始化需要数据库；login-local 免数据库模式仅保留原有白名单调试，不提供管理员初始化。
初始化前管理员用户名必须已由部署者确认，禁止通过开放注册或用户名修改抢占该身份。
系统已初始化后，即使授权删除、用户名修改或同名账号重建，也不重新引导；状态行丢失或数据库异常失败关闭。
完整说明见[系统首次初始化](../design/system-initialization.md)。

官方依据：[jOOQ DDLDatabase](https://www.jooq.org/doc/latest/manual/code-generation/codegen-meta-sources/codegen-ddl/)、[Testcontainers PostgreSQL](https://testcontainers.com/modules/postgresql/)。

## 2026-12-06 更新

按用户要求移除免数据库登录调试配置和旧登录模板。本文此前保留调试模式的决定已失效；登录及首次初始化统一使用业务 PostgreSQL，当前启动步骤见[登录实现说明](../design/login-implementation.md)。其他初始化与事务决策保持。
