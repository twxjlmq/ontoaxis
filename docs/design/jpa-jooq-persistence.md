# JPA与jOOQ持久化协作

[设计索引](README.md) · [ADR-0035](../adr/0035-jpa-jooq-persistence.md) · [后端规范](../standards/backend.md)

## 职责

basic 的角色、权限、成员、最小身份映射、初始化、菜单/路由/操作绑定、操作类型、数据范围/目标与普通操作审计全部采用JPA。角色、菜单和操作类型通过 Spring Data 代理和仓储片段实现。身份映射只声明所需的查询和原子写入方法。复杂关联及加锁操作由所属模块仓储实现。access 通过 core 契约读取授权数据，不依赖 basic 实体。

数据清洗和动态数据查询按场景使用jOOQ，core 保留 jOOQ starter、Spring事务接入和AbstractJooqRepository；尚未实现的Trino等能力不宣称已经接入。不能为简单CRUD继续保留旧system.jooq源码或两套写实现。

## 数据对象

SysRole等是entity包中的可变JPA实体，字段映射默认 schema 下的 sys_* 表，复合关联键由实体嵌套 Key 表达。RoleDTO 等是 dto 包中的不可变业务快照。Auditable 标记定义在来源实体上，仓储事件通过实体类型传递该信息。HTTP VO与跨边界DTO仍独立，禁止响应序列化托管实体或向变更事件传递可变对象。

当前实体使用标量外键。菜单查询批量读取路由/操作，成员用左关联，不使用逐项懒加载。列表必须数据库筛选、分页和统计；候选、菜单与范围目标保留原有读取上限。

## 装配

Boot BOM管理JPA/Hibernate版本，core提供技术依赖和通用仓储支持，basic的BasicConfiguration声明实体扫描、组件扫描及validate缺省设置，不手工创建事务管理器、连接池或SessionFactory。后续其他实体模块须显式合并扫描归属，禁止通过实体关系绕过模块接口。

权限拦截仅开启方法安全，Spring Boot 根据事务管理器自动启用事务代理。BasicJpaRepositoryConfiguration 在存在实体工厂时注册 Spring Data 仓储和权限目录启动同步任务。

Flyway先迁移，Hibernate启动校验。spring.jpa.hibernate.ddl-auto=validate，spring.jpa.open-in-view=false。缺少数据库的准入查询保持无授权结果，管理操作仍拒绝；开启首次初始化但缺少实体工厂时启动失败，不补建内存状态。

## 事务与一致性

同一PG使用JpaTransactionManager。JPA 仓储直接注入 Spring Data 注册的共享 EntityManager，参与当前事务，jOOQ通过Boot装配的事务感知连接参与同一事务；两者的完整业务用例都在公开 Service 实现方法上由@Transactional控制。仓储和独立适配器不声明事务。查询 Service 可直接实现只读契约，独立适配器通过 Service 代理调用查询用例，仓储发布事件仍参与调用方事务。测试使用独立PG，验证混合写提交和回滚，不读取部署凭据。Trino、Neo4j和远端API不参与PG本地事务。

新增的@Version由JPA初始化；角色、菜单、操作类型、数据范围的条件更新继续显式匹配预期版本。批量JPQL不自动维护版本或一级缓存，必须先flush、执行明确条件、清理旧缓存。锁定角色与初始化状态时读取并刷新真实状态；锁仍由完整业务用例选择，不新增授权全局锁。

persist后刷新确保约束在业务写入时暴露，也让同事务jOOQ查询看到新记录。若将来jOOQ读取尚未刷新的其他JPA实体，所属用例必须明确flush。原则上禁止jOOQ写已托管系统实体；必要例外必须在仓储边界刷新/清理缓存并提供并发验证。

## 特殊写入

权限目录启动同步、并发身份映射、角色成员/权限幂等关联与首次范围定义采用少量固定参数化JPA native upsert，保留唯一约束与ON CONFLICT原子语义。普通CRUD使用实体、Spring Data Specification或JPQL，不把全部SQL搬到EntityManager。

初始化状态行仍由Flyway种子创建，缺失拒绝重新初始化。菜单树锁保护跨行环路和数量约束，不影响其他角色写入。授权增量不要求客户端版本，实际变化推进角色版本；完整替换仍需版本，改用JPA不改变这些规则。

审计实体JSONB使用显式Hibernate JSON类型映射。监听仍在业务提交后执行，持久化采用独立REQUIRES_NEW事务，故障由辅助监听边界隔离；失败不回滚已提交业务，业务自身失败仍回滚。变更事件的前后快照与主体白名单保持原有约束。

## 开发流程

系统增表：更新所属Flyway脚本和中文说明，新增Sys*实体及仓储，校验结构和真实PG行为；不用先生成jOOQ源码。SQL模块：按所属DDL/运行时元数据选择生成表或受控动态DSL；生成产物仅在target，不引用 basic 私有表。

验收包含schema validation、混合事务、分页/特殊搜索字符、重复写、版本竞争、并发初始化、权限及审计故障；契约生成与真实Keycloak登录/角色菜单管理需回归。

当前实体已接入core实体契约，通用JPA CRUD统一通知，Service不再发布变更；创建/更新信息、String/UUID和复合Key细节见[通用仓储设计](repository-crud.md)。


## JPA实体及普通查询约定

基础模块的数据库映射在entity包，使用Sys*实体及默认@Entity名称；不再使用model/PersistenceModel包。JPQL使用实体类名，表结构仍由@Table显式对应既有Flyway定义。不可变传输和事件快照归DTO。find/finds直接复用原生JPA查询与缓存；写入前数据库快照是私有历史采集能力，不混入普通查询。完整规则见[后端规范](../standards/backend.md#jpa查询复用与实体名称)。

基础模块不再按菜单、角色、操作类型及审计分别定义配置类。普通服务、仓储、授权数据适配器和审计监听器通过扫描注入；BasicConfiguration 绑定初始化属性，仅在显式开启时创建首次初始化服务。
