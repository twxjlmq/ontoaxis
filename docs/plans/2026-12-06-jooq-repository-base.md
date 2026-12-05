# jOOQ仓储公共父类实施计划

**目标：** 按已确认建议提取ont-platform的AbstractJooqRepository，统一技术共性，业务SQL和数据拥有者保持。

**公共契约：** io.ontoaxis.platform.persistence.jooq.AbstractJooqRepository，单层抽象基类。protected构造器接收Optional<DSLContext>与Supplier<? extends RuntimeException>，另提供必需DSLContext构造器；private final保存依赖。protected final requireDslContext()/hasDslContext()/parseUuid(String)分别处理上下文取得、可用性及严格规范UUID转换。上下文必须来自Spring配置，不建连接、不关闭连接、不启动事务、不引用模块表，不实现通用CRUD。

**行为边界：** access管理仍为403/DATABASE_REQUIRED；system菜单503/MENU_UNAVAILABLE；审计503/AUDIT_UNAVAILABLE。无DB的角色/有效权限查询仍返回空集合。初始化仓储构造时要求DSLContext，状态行缺失仍拒绝初始化。授权锁设施复用同一技术基类，advisory事务锁及hasDataSource公开契约不变。UUID接受规范大小写，不接受宽松短格式，非法值400/INVALID_ID。

**范围：** 5个access仓储、授权锁、3个system仓储；配置注入签名保持。不改SQL、接口、权限、事务或前端。新增类作者乌草坡，@since 0.1.0。

- [x] 先补充JooqRepositorySupportTest：上下文原样复用、异常按需创建、严格ID、无DB空结果、各模块错误码及必需上下文；确认未实现时失败。
- [x] 实现技术父类并迁移9个访问设施，删除子类同名字段、上下文获取方法及3份UUID校验；子类只声明异常策略及业务规则。
- [x] Spring格式化、后端clean verify、脚本/边界/部署检查；保留现有PG事务、并发及审计回归。
- [x] 更新详细设计与后端规范，人工核对异常/空结果/生命周期、作者/版本/参数注释及导入；记录复查，不提交、不操作原库。

验证证据见[交付复查](../reviews/2026-12-06-jooq-repository-base-review.md)。
