# 授权数据接口的锁机制封装复查

> 历史实现记录：其中全局授权锁及MANDATORY方案已被[ADR-0028](../adr/0028-business-owned-transactions-concurrency.md)替代，不作为当前实现规范。


范围：从AuthorizationDataProvider移除锁方法，将具体PG事务锁作为实现层技术协作者，不新增公开业务锁SPI。

当前实施：共享具体技术类platform.persistence.jooq.AuthorizationTransactionSupport；access执行器和system授权变更/启动同步内部复用。数据提供者只读取授权快照，仓储层旧锁接口和重复实现删除。原锁键、同一数据源、锁内权限重读和事务提交/回滚释放语义保持；没有数据库迁移或前端契约变化。

验证：JDK25下backend clean verify通过142项测试，0失败、0错误、0跳过。新增接口只读契约及有数据源但无Spring事务时拒绝调用的回归；原锁先于权限重读、缺数据源403、真实PG并发撤权、初始化及审计回滚继续通过。源码互相引用为零，未使用导入检查为零；项目边界及diff检查通过。

复查确认：数据提供者不持有、转发或暴露锁；共享支持类不创建新事务、不挂起外层事务、不更换连接。保留原PG键71012026和事务自动释放语义。本次不调整全局排他锁粒度；后续高并发业务的粒度设计仍需独立评估。

前端构建不适用：没有前端、HTTP或生成契约变更。新Jar、隔离PG18、独立Nginx及现有Keycloak的真实登录验收exit0：首次初始化、角色/菜单/操作类型管理、权限与成员、CSRF及版本保护、退出、重启后登录均通过。测试后临时容器/进程已清理，未迁移或重置用户实际业务库。

## 后续修正：声明式事务

移除DefaultAuthorizationService和AuthorizationTransactionSupport中的TransactionSynchronizationManager手动状态检查。业务入口保持@Transactional默认REQUIRED，锁支持方法声明MANDATORY，由Spring代理参与外层事务；数据提供接口仍仅返回快照。

真实Spring代理及隔离PG测试已验证：无外层事务由框架拒绝；锁方法返回后第二数据库连接仍无法获取该锁；外层提交和回滚后分别恢复可获取。没有通过手工设置线程事务标志代替真实传播验证。最终完整回归结果待补。
