# jOOQ仓储公共基础能力

[设计索引](README.md) · [访问管理持久化](access-persistence.md) · [后端规范](../standards/backend.md)

## 目标与边界

AbstractJooqRepository归属ont-platform的io.ontoaxis.platform.persistence.jooq包，仅统一数据库上下文、可用性与规范UUID转换。现有8个仓储及授权事务锁设施直接继承同一个父类，不增加第二层模块基类。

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
| access管理仓储与授权写锁 | 403 / DATABASE_REQUIRED |
| system菜单仓储 | 503 / MENU_UNAVAILABLE |
| 统一操作审计仓储 | 503 / AUDIT_UNAVAILABLE |
| 有效角色、有效权限准入查询 | 返回空集合，不据此放行 |
| 授权锁hasDataSource | 返回false；具体加锁操作仍拒绝 |
| 系统初始化仓储 | 构造要求非空上下文；状态行缺失仍拒绝初始化，不补种或重新授权 |

这些状态与编码是本次重构保留的契约，不表示统一推荐数据库缺失一律403。若以后调整错误规范，需要独立更新API行为与验收，不能借提取父类悄然改变。

构造器中保留模块自身的异常Supplier，属于显式失败策略声明。统一的是取得上下文与触发异常的执行逻辑，不把所有模块错误硬编码到父类分支中。

## 使用与验证

现有仓储构造器参数保持，配置无需重接；子类不再重复声明DSLContext字段、database/requireDslContext方法或UUID解析。授权锁设施公开hasDataSource与advisory事务锁的契约不变。业务服务仍负责完整事务及执行时鉴权，成功审计仍参加同一事务。

JooqRepositorySupportTest验证上下文复用且无交互、异常按需创建、严格UUID、无数据库空结果、各模块错误码及必需上下文；既有PG18测试负责真实查询、初始化、并发撤权、角色版本与审计失败回滚。单元测试不模拟SQL证明业务成功。
