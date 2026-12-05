# jOOQ仓储公共父类交付复查

## 范围及复用依据

用户确认提取公共父类。检索access/system所有Jooq仓储、授权锁、platform现有数据库能力与依赖后，确认9个使用方重复持有上下文，3份UUID解析相同；platform已有jOOQ依赖，无需增加依赖或公共业务模块。

新增platform.persistence.jooq.AbstractJooqRepository；5个access仓储、3个system仓储和授权锁直接复用单层父类。父类只保存上下文及异常Supplier、判断装配状态、取得上下文和严格转换UUID。业务SQL、表拥有者、映射与控制流保留；本次未改DDL、HTTP契约、前端或配置注入签名。

## 逐项检查

| 检查项 | 结果与证据 |
|---|---|
| 实际复用与清理 | 9个使用方继承父类；源码扫描确认无重复上下文字段、私有上下文获取方法或UUID.fromString；3个角色相关仓储实际调用parseUuid |
| 模块与公开边界 | 父类不引用access/system，不持有业务表，不提供通用CRUD；现有模块依赖方向通过check-boundaries.py |
| 依赖与资源 | private final依赖、protected构造器及final方法；无静态容器、连接池、close、上下文替换或事务注解；测试确认返回同一上下文且没有DSL交互 |
| 缺少数据库策略 | 异常Supplier按需创建；access403/DATABASE_REQUIRED、菜单503/MENU_UNAVAILABLE、审计503/AUDIT_UNAVAILABLE保留，测试分别核对状态和编码 |
| 免数据库准入 | 有效角色/权限查询保持空集合，授权锁hasDataSource保持false；未将可用性检查当作数据库网络健康或授权通过 |
| 初始化 | 必需上下文构造时拒绝null；初始化状态行丢失拒绝重新授权的原逻辑保留；PG初始化及并发/回滚测试通过 |
| ID边界 | 规范大小写通过，null/空白/短格式/无效文本/尾部空白返回400/INVALID_ID；菜单字符串ID未强制转UUID |
| 事务与业务回归 | 原配置向子类传入同一Spring上下文；PG并发授权、最后管理员保护、CAS、菜单与统一审计失败回滚通过 |
| 命名、注释与格式 | 父类作者乌草坡、@since 0.1.0，方法/参数/返回及异常契约齐全；子类@see链接父类；导入引用及120列检查通过，Spring Java Format通过 |
| 文档与规范 | 新详细设计、设计索引、持久化说明及后端规范同步；更新文档本地链接通过 |

## 实际命令与结果

先运行新增JooqRepositorySupportTest，排除格式门禁后确认因AbstractJooqRepository尚未实现而编译失败；实现迁移后6项边界测试通过。加强上下文无交互断言后，使用JDK25、指定本地Maven缓存和隔离Testcontainers PG18执行backend clean verify：76项测试，0失败、0错误、0跳过。

check-boundaries.py、check-migrations.py、check-deployment-artifacts.py、git diff --check通过。后端clean验证同时重新生成jOOQ表类型，未使用旧生成源码掩盖问题。

## 不适用与边界

未改前端或登录/API协议，本次不重复浏览器回归，不宣称本次运行了真实Keycloak页面测试；数据库与服务行为通过现有PG集成测试及新增边界测试验证。未做负载压测，不宣称性能提升。原业务SQL与非本次变更的控制流不额外重构；不建立通用CRUD框架。未操作用户原有数据库、未提交代码；之前未提交的工作完整保留。
