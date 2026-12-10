# jOOQ仓储公共基础能力

[设计索引](README.md) · [访问管理持久化](access-persistence.md) · [后端规范](../standards/backend.md)

## 目标与边界

AbstractJooqRepository归属ont-web的io.ontoaxis.platform.repository.jooq包，仅统一数据库上下文、可用性与规范UUID转换。使用jOOQ的仓储复用同一个父类，不增加第二层模块基类。

各模块仍拥有自己的表、SQL、记录映射、业务引用检查和状态约束。父类不提供通用CRUD、默认表、角色或菜单规则，不引用业务模块，不统一业务事务。这里提取的是已经重复的技术能力，不按未来假设搭建持久化框架。

## 父类契约

| 能力 | 语义 |
|---|---|
| Optional上下文构造器 | 接收Optional<DSLContext>和模块异常Supplier，保存依赖，不提前创建异常 |
| 必需上下文构造器 | 接收非空DSLContext，构造时拒绝null，适用于只在数据库装配后创建的初始化仓储 |
| requireDslContext | 返回注入的同一上下文，缺少时才调用模块异常工厂，不自动连接其他数据库 |
| hasDslContext | 只检查是否装配上下文，不发起连接，也不代表数据库网络健康 |
| parseUuid | 严格转换规范UUID字符串，允许大小写；拒绝null、空白、短格式、无效文本和额外空白，受控400/INVALID_ID |

公共状态private final，操作protected final；子类不能覆盖基础取得逻辑，可用性与缺省策略通过显式业务分支和构造异常策略保留。数据库上下文由Spring模块配置注入，父类不创建连接池、不关闭上下文、不启动事务、不改变线程绑定或锁顺序。

## 保留的差异

| 设施/场景 | 数据库缺失时的现有行为 |
|---|---|
| system授权管理仓储 | 403 / DATABASE_REQUIRED |
| system菜单仓储 | 503 / MENU_UNAVAILABLE |
| 统一操作审计仓储 | 503 / AUDIT_UNAVAILABLE |
| 有效角色、有效权限准入查询 | 返回空集合，不据此放行 |
| 系统初始化仓储 | 构造要求非空上下文；状态行缺失仍拒绝初始化，不补种或重新授权 |

这些状态与编码是本次重构保留的契约，不表示统一推荐数据库缺失一律403。若以后调整错误规范，需要独立更新API行为与验收，不能借提取父类悄然改变。

构造器中保留模块自身的异常Supplier，属于显式失败策略声明。统一的是取得上下文与触发异常的执行逻辑，不把所有模块错误硬编码到父类分支中。

## 使用与验证

当前公共父类只提供上下文和标识转换等持久化基础能力，不提供通用授权锁；完整业务用例通过各自仓储处理必要的目标记录并发保护。

JooqRepositorySupportTest继续验证jOOQ上下文复用且无交互、异常按需创建、严格UUID与必需上下文，并验证JPA系统仓储缺少数据库时的原有失败策略；既有PG18测试负责真实查询、初始化、并发撤权、角色版本与审计消费者故障隔离。单元测试不模拟SQL证明业务成功。

## 授权、事务及并发职责（当前决定）

AuthorizationDataProvider只提供授权快照，NavigationDataProvider只提供菜单数据；access只执行授权判断，不获取全局授权锁、不检查或管理业务事务。所有读写入口统一使用请求级授权快照，撤权对下一请求生效。各完整业务用例用@Transactional默认REQUIRED管理必要事务，以原子SQL、约束、版本或限定资源的锁保护自身不变量，内部步骤不重复检查事务或锁。

撤权后新请求拒绝；已经通过检查的在途操作允许完成，不承诺中断正在执行的事务。不得用全局程序锁或Redis锁替代原全局数据库授权锁。当前决定见[ADR-0028](../adr/0028-business-owned-transactions-concurrency.md)。

系统基础仓储已按[ADR-0035](../adr/0035-jpa-jooq-persistence.md)切换JPA，原有system的Jooq实现不再存在；本设施保留供数据处理与SQL模块使用，详见[JPA与jOOQ协作](jpa-jooq-persistence.md)。
