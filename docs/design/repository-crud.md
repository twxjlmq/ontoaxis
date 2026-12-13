# JPA 基础仓储、Service 与变更事件

[设计索引](README.md) · [ADR-0038](../adr/0038-jpa-native-repository-service.md)

## 契约及职责

`BaseRepository<T>` 继承 `JpaRepository<T, String>`，并为基础 Service 提供少量实体管理别名。`DefaultJpaRepository<T>` 直接继承 `SimpleJpaRepository<T, String>`。保存扩展使用 Spring Data 的 `isNew` 判断操作，缺少 ID 时生成标识，再调用 `super.save`。删除调用 `super.delete`。普通查询、计数、分页、Example、保存批量入口和保存刷新入口使用父类实现。

角色、菜单和操作类型通过 Spring Data 接口使用通用仓储。统一指定 DefaultJpaRepository 为基类，由工厂注入 Spring 事件发布器。派生查询直接声明在仓储接口上。菜单关联替换、角色关联清理和写入所需审计快照由对应仓储片段处理。专用操作依赖业务数据库，缺少数据库时沿用原来的业务错误。通用仓储不采集旧值、不反射实体字段，也不定义固定列表或批量限额。

## 实体变更与审计

- 新增、更新、删除分别发布 `SaveEntityEvent`、`UpdateEntityEvent`、`DeleteEntityEvent`。事件携带实际实体。保存使用 JPA 返回的实体，删除使用删除前取得的实体。监听器可以按单一事件类型订阅，也可以通过 `DataChangeEvent` 接收全部变更。实体引用供应用内只读使用，可能随持久化过程变化。需要固定快照、异步消费或跨进程传输时，按业务需要提取字段。
- 业务 Service 声明事务。仓储代理在调用方事务内运行，关闭其默认事务。提交后监听器在提交时消费，事务回滚不消费成功事件。
- `deleteAllInBatch` 及同类入口沿用逐实体删除以保留事件。需要 SQL 批量效率时，由业务仓储显式定义相应操作和通知。直接执行 SQL 或依赖 JPA 脏检查不会自动发布本仓储事件。
- 基础模块使用 `SystemAuditEvents` 校验来源实体的 `Auditable`、可信操作者与字段白名单，将前后业务快照映射为现有 `ChangeAuditLogDTO` 并作为 Spring 载荷发布。监听器在提交后请求独立事务记录审计。操作人和业务快照归具体模块。

## 基础模块实体归属与默认名称

基础数据映射统一在io.ontoaxis.basic.entity，类名为SysRole、SysMenu、SysPermission、SysOperationType等；@Entity不显式指定name，JPQL使用默认的实体类名，@Table映射sys_*表且不指定schema。初始化状态及复合关联同样遵循该规则，实体扫描只覆盖明确的entity包。

原model包已移除。原不可变角色、菜单、操作类型、身份及范围快照分别为RoleDTO、MenuDTO、OperationTypeDTO、IdentityDTO、RoleDataScopeSnapshotDTO，归dto包；不把这些快照改造成另一个表实体。实体负责映射，DTO负责传输/快照，VO负责HTTP契约。


## 基础实体与公共记录基类

基础模块表名为sys_前缀，@Table不指定schema，表及字段同时维护实体comment和Flyway中文COMMENT。普通独立实体复用core.entity.AbstractRecordEntity；最小身份映射只继承AbstractRecordCreatorEntity，初始化状态与资源锁只继承AbstractCreateTime。角色权限、身份角色、菜单操作等真实复合键以及菜单路由共享主键保留其键语义和唯一约束，不为统一外观破坏幂等约束。

基础数据ID及其关联列统一String/varchar(50)。UUID只是生成值的格式，不再在业务仓储把角色或权限ID转换成数据库UUID；核心独立UUID映射和jOOQ设施仍可供其他场景使用。身份的独立ID不取代issuer+subject的业务唯一约束。初始化状态固定字符串ID为1，判断初始化仍依据持久化状态，不依据用户数量。

String主键由通用仓储/原子SQL缺省生成，也允许初始化菜单使用system等稳定标识；公共基类不再用生成器覆盖这些显式ID。公共记录基类的创建人可空，无可信来源的内部调用不伪造身份；创建时间非空，创建信息更新时保留。创建和更新时间由实体映射生成。

开发期直接更新初始DDL，不提供旧ont_数据库的自动升级/兼容迁移。已有开发库需在用户明确授权下单独备份重建，本次代码调整不操作真实开发数据；迁移文件改名后需clean清除target中的旧资源。


资源并发协调使用统一sys_resource_lock表，按lock_key取得独立行锁，菜单键为menu:tree。锁仅由完整业务事务在必要时获取，不在授权层、普通CRUD或数据提供者默认加锁；其他业务优先使用业务行、版本和约束。跨模块复用core技术契约ResourceLockOperations，不直接访问基础模块仓储或锁表。详见[资源锁设计](resource-lock.md)。
