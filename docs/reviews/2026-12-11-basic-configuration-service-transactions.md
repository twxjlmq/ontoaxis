# 基础模块装配与 Service 事务边界复查

日期：2026-12-11

## 修改结果

- 基础模块原八个配置类收敛为 BasicConfiguration 和 SystemInitializationConfiguration。普通 Service、Repository、数据提供适配器和审计监听器自动扫描、构造器注入；后者独立保留首次初始化条件与属性校验，属性 record 本身不属于配置类。
- MenuPermissionDataProvider 委托 MenuService.getPermissionResource；角色与主体授权快照委托 AuthorizationQueryService；导航适配器委托菜单查询。数据提供者不声明事务，也不执行权限判定。
- AbstractJpaRepository 不再声明事务，统一持久化与变更事件职责保持。AbstractService 在公开方法声明适用事务，移除类级事务；具体业务继续管理完整用例事务，内部步骤不检查事务。
- 提交后审计仍由审计 Service 的 REQUIRES_NEW 隔离；TransactionalEventListener 只控制消费时机，不创建事务。
- 后端规范、持久化/CRUD/审计设计及 ADR 补充新边界；边界脚本禁止生产代码在 Service 外声明事务及类级事务。

## 验证证据

- Maven verify 成功，210 项测试通过，无失败、错误或跳过；完整日志 .local/basic-service-transactions-verify.log。
- 真实 PostgreSQL 18 Testcontainers 覆盖首次初始化、CRUD/批量失败回滚、版本冲突、授权撤销、菜单树并发约束、JPA/jOOQ 共同事务、提交后事件与审计故障隔离。
- Spring Java Format 校验、check-boundaries.py、check-migrations.py 与 git diff --check 通过。
- 仓储技术测试显式提供调用方测试事务；通用服务测试通过真实代理验证事务，不恢复仓储自动事务。菜单测试补齐组件扫描后需要的外部目录测试替身；不修改生产目录配置。

本次无接口契约、数据库迁移或前端行为调整，未修改真实开发数据库及 Keycloak。
