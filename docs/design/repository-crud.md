# JPA 基础仓储、Service 与变更事件

[设计索引](README.md) · [ADR-0038](../adr/0038-jpa-native-repository-service.md)

## 契约及职责

`BaseRepository<T extends BaseEntity>` 继承 Spring Data `JpaRepository<T, String>`，通过 `@NoRepositoryBean` 排除基础接口实例化；`CapableManageEntities` 只提供仓储和服务共用的实体管理契约。`BaseService` 不继承 JpaRepository。

`AbstractJpaRepository<T>` 是唯一的通用实体仓储抽象类，实现 BaseRepository，统一包装原生保存、刷新、删除入口及事件。移除 AbstractJpaCrudRepository。内部复用 SimpleJpaRepository 的 persist/merge、实体状态识别与实际删除能力，而不是将普通 CRUD 改写为原生 SQL。

现有具体仓储通过 @Repository 注册，公共依赖由 Spring 注入，实体类型由泛型推导；不直接 new 未注入的业务仓储。当前采用受控的实体仓储实现，不承诺只声明任意派生查询接口即可自动得到通用事件。

`JpaOperations<T, ID>` 是非业务的 JPA 技术支持，集中共享 EntityManager、SimpleJpaRepository、固定参数化查询和原生事件操作。特殊复合键关联、初始化状态和审计写入使用它保留真实主键，不为套用 String 实体契约伪造 ID；它不是另一层 CRUD 抽象类，也不增加一个审计分发器。

`AbstractService<T, R extends BaseRepository<T>>` 实现 BaseService，构造器接收所属仓储，提供简单实体管理委托。完整业务事务和校验由具体服务组织；有菜单树、角色引用等业务不变量时不能用无校验通用接口替代现有用例。Service 不发布事件、不调用辅助审计，也不读取安全上下文。

## JPA 保存与更新语义

- `save` 新增或合并实体，返回保存后的实例。调用方应使用返回值；不能继续约定为仅新增的 void 方法。新实体缺少 ID 时生成 UUID 字符串。
- JPA 没有独立的标准 `update` 仓储方法。项目保留的 update 是“必须已存在”的显式更新，内部仍使用原生保存/合并，并校验已定义版本。
- `saveAll`、`saveAllAndFlush` 和 batchSave 支持新增与更新混合，统一有界预读旧状态、校验、保存和刷新；重复 ID 拒绝，失败整体回滚。
- `saveAndFlush` 等入口复用相同写入路径，不能重复发布事件。普通事件在刷新确认约束并完成聚合关联写入后生成，由 Spring 提交后监听器消费。
- 实体已有 @Version 时保留乐观并发控制。菜单关联整体替换等显式更新即使标量相同也须按既有业务约定推进版本。

## 删除及查询

统一覆盖 delete(entity)、deleteById、deleteAll、deleteAllById，以及项目的 ID/集合重载。缺失删除幂等且无事件；实体删除校验已声明版本，必要关联清理仍由所属仓储完成。

`deleteAllInBatch` / `deleteAllByIdInBatch` 在本项目的事件仓储中明确走有界实体删除，以保留旧快照、生命周期、关联清理和版本控制；不承诺一条批量 DELETE 的性能。真正的大批量 SQL 加工由专用 jOOQ/JPQL 用例实现，不能把这些方法当作无界清库工具。批量输入最多 500 项，全删也受同一上限限制。

find(id)直接返回findById(id).orElse(null)，finds()委托有界findAll；普通查询复用JPA当前持久化上下文的托管实体、一级缓存、分页与Example能力，不再复制实体。无分页目录最多1000条，大列表使用数据库分页。readBeforeState/readBeforeStates是内部写入历史采集，使用独立数据库投影避免已修改托管对象覆盖旧值，不是普通查询或通用对象图复制器。

## 原生事件复用与边界

复用 ApplicationEventPublisher、@TransactionalEventListener(AFTER_COMMIT, fallbackExecution=true)，不手工注册事务同步、不自建事件广播。事务仅在 Service 公开方法声明：AbstractService 的写用例默认 REQUIRED，读取按需要声明 readOnly。AbstractJpaRepository 不声明或开启事务，复用调用方 Service 的完整事务；内部步骤不检查事务是否存在、不套全局锁。直接仓储写入的技术测试显式提供调用方测试事务，不将测试辅助封装用于生产。

Spring Data 的 @DomainEvents 要求聚合自行准备事件，并不能自动生成前后快照，且不覆盖 deleteById；因此不能直接替代本项目统一仓储通知。当前统一入口负责不可变快照，继续使用同一 Spring 原生事件通道，避免在实体和仓储重复发布。

仅修改托管对象、依靠提交时脏检查而不调用统一 save/update，或直接执行批量 JPQL/native SQL，不会自动获得仓储事件。需要通知的实体用例必须调用统一入口；特殊关联仓储在完整写入后复用通知能力。不要宣称 @PostUpdate 能可靠提供完整聚合历史或批量 SQL 事件。

来源使用可信入口传入的元数据。无来源仍可生成技术事件，但不伪造审计操作者。事件载荷为显式选择的不可变业务快照，不传托管实体、懒加载对象、令牌或密码。SupportRecordCreator/Updater 的创建信息在更新时保留，更新时间按 PG 微秒精度记录。

Auditable 标识及资源白名单由独立监听器解释。数据库审计使用独立事务，消费者故障隔离，不改变业务成功；事件不承诺可靠消息送达。审计实体不递归产生管理审计。

依据：[Spring Data domain events](https://docs.spring.io/spring-data/jpa/reference/repositories/core-domain-events.html)、[JPA entity persistence](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html)。


## 基础模块实体归属与默认名称

基础数据映射统一在io.ontoaxis.basic.entity，类名为SysRole、SysMenu、SysPermission、SysOperationType等；@Entity不显式指定name，JPQL使用默认的实体类名，@Table映射sys_*表且不指定schema。初始化状态及复合关联同样遵循该规则，实体扫描只覆盖明确的entity包。

原model包已移除。原不可变角色、菜单、操作类型、身份及范围快照分别为RoleDTO、MenuDTO、OperationTypeDTO、IdentityDTO、RoleDataScopeSnapshotDTO，归dto包；不把这些快照改造成另一个表实体。实体负责映射，DTO负责传输/快照，VO负责HTTP契约。


## 基础实体与公共记录基类

基础模块表名为sys_前缀，@Table不指定schema，表及字段同时维护实体comment和Flyway中文COMMENT。普通独立实体复用core.entity.AbstractRecordEntity；最小身份映射只继承AbstractRecordCreatorEntity，初始化状态与资源锁只继承AbstractCreateTime。角色权限、身份角色、菜单操作等真实复合键以及菜单路由共享主键保留其键语义和唯一约束，不为统一外观破坏幂等约束。

基础数据ID及其关联列统一String/varchar(50)。UUID只是生成值的格式，不再在业务仓储把角色或权限ID转换成数据库UUID；核心独立UUID映射和jOOQ设施仍可供其他场景使用。身份的独立ID不取代issuer+subject的业务唯一约束。初始化状态固定字符串ID为1，判断初始化仍依据持久化状态，不依据用户数量。

String主键由通用仓储/原子SQL缺省生成，也允许初始化菜单使用system等稳定标识；公共基类不再用生成器覆盖这些显式ID。公共记录基类的创建人可空，无可信来源的内部调用不伪造身份；创建时间非空，创建信息更新时保留。JPA显式字段访问与继承getter映射均可被元模型快照读取，不能假定所有映射成员都是Field。

开发期直接更新初始DDL，不提供旧ont_数据库的自动升级/兼容迁移。已有开发库需在用户明确授权下单独备份重建，本次代码调整不操作真实开发数据；迁移文件改名后需clean清除target中的旧资源。


资源并发协调使用统一sys_resource_lock表，按lock_key取得独立行锁，菜单键为menu:tree。锁仅由完整业务事务在必要时获取，不在授权层、普通CRUD或数据提供者默认加锁；其他业务优先使用业务行、版本和约束。跨模块复用core技术契约ResourceLockOperations，不直接访问基础模块仓储或锁表。详见[资源锁设计](resource-lock.md)。
