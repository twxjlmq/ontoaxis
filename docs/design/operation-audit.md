# 业务变更通知与可选操作审计

[设计索引](README.md) · [后端规范](../standards/backend.md) · [ADR-0032](../adr/0032-crud-change-notification.md) · [ADR-0033](../adr/0033-spring-transaction-events.md) · [ADR-0038](../adr/0038-jpa-native-repository-service.md)

## 职责与主次

业务正确性和可用性优先。操作审计是辅助能力，运行日志、数据库历史及其他用途是相互独立的消费者。业务只发布实际发生的变更，不选择消费者或审计存储；审计异常不得回滚业务或改变成功结果。

不要求业务与审计强一致，不默认引入可靠队列、outbox、补偿或重试，不承诺每次变更都有数据库审计。当前通知在提交后同步逐个执行，进程退出可能丢失通知，消费者处理时间仍可能影响请求返回时间；后续确有需求再单独评估异步投递。

## 公共能力与模块归属

core定义实体、Spring Data仓储及服务契约。core.repository.jpa.AbstractJpaRepository统一实现原生save/delete、显式update和Spring变更通知；具体仓储提供不可变快照。旧AbstractCrudService、RoleChangeService及单独通知父类已移除，当前接入见[通用仓储设计](repository-crud.md)和[ADR-0038](../adr/0038-jpa-native-repository-service.md)。

ApplicationEventPublisher及Spring负责原生发布与监听注册，AbstractDataChangeListener提供提交后消费与异常边界。LoggingDataChangeListener记录有限摘要；SystemChangeAuditLogListener仅消费明确支持、带Auditable标识且有可信actor的快照；ChangeAuditLogService独立持久化，不由普通业务Service调用。

## 普通与特殊写入

角色、菜单、操作类型使用通用仓储CRUD。事件只在实际写入及关联钩子完成后发布，失败不发布成功变更；批量操作在同一事务中完成。更新前使用真实数据库投影，删除先保存旧快照，载荷不持有可变实体。

权限关联、成员分配、初始化与范围配置在所属仓储完成写入后复用同一通知入口。服务层继续负责业务校验及完整用例事务，不调用通知能力。一次完整业务变更只产生对应聚合通知，不为每条关联机械重复审计；幂等无变化不通知。权限替换保存实际前后权限集合，消费者不得重查后续版本。

## 通知时机与故障隔离

父类直接调用 ApplicationEventPublisher.publishEvent。监听入口使用 @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)：Spring 负责提交成功后投递、回滚不处理；无事务时直接处理。通知时机交给 Spring 的事务事件监听；业务服务、父类、发布侧及监听器不手工检查事务状态或注册同步回调。

Spring 注册和调用各监听器；AbstractDataChangeListener 只提供统一异常边界，具体监听器实现 handleChange。单个监听器运行时异常不影响其他监听器，也不改变业务成功结果。异常日志只输出消费者及异常类型，不输出快照、凭据、完整请求或原始异常消息。

审计持久化使用 REQUIRES_NEW，仅用于提交后回调里独立提交审计，避免复用已经提交但尚未清理的业务事务资源。失败只回滚该次审计事务，由通知组件记录并隔离。此边界不替代各业务用例自己的事务，也不向业务方法追加事务存在性检查。业务服务不直接调用底层审计持久化契约；直接调用者仍会收到其异常。

## 审计选择与白名单

Auditable 只控制审计消费者，不控制事件发布。新增检查新快照，删除检查旧快照，修改检查对应业务对象。请求 VO、通用变更事件和审计 DTO 不实现该标识。

当前 MenuDTO、OperationTypeDTO、RoleDTO、RoleDataScopeSnapshotDTO 已实现标识。SystemChangeAuditLogListener 仅处理这些明确支持的类型；未知类型即使带标识，也不自动反射或序列化整个对象。其他模块可以注册自己的消费者，不需要修改通用父类或添加全局资源枚举。

角色白名单包含 roleId、code、name、enabled、builtin、version、permissionCodes；角色删除保留旧值。菜单记录 id、parentId、menuType、name、icon、sortOrder、enabled、entryCode、version、routePath、accessPermissionCode 和操作绑定。数据范围仅记录 issuer、mode、version、userIds、departmentIds，不复制身份平台完整资料。

每份 JSON 快照按 UTF-8 限制为131072字节。密码、令牌、secret、完整 claims、完整请求及不受控字段不能进入事件事实或审计。超限等消费失败不回滚业务，不静默截断后冒充完整记录。

## 存储与验证

普通管理审计共用 system 的 sys_change_audit_log，不为每张业务表建立专用审计表。保留 resource_type、resource_id、operation、actor/target 身份引用、摘要、前后 JSONB 快照、版本及 UTC occurred_at。不设置指向业务资源或身份表的外键，删除资源后仍能保留历史。数据库资源不存在或不可用不能阻止主业务；消费者会报告失败。

事件不是消息队列，未实现跨进程广播、可靠送达、自动重试、事件回放、幂等消费或历史恢复。对象动作权威日志及运行状态等业务事实不属于本次辅助审计，其原子性要求由对应业务单独定义。

交付验证须覆盖：父类新增/修改/删除、无事务立即通知、提交前不通知、回滚不通知、删除旧快照、未标记对象仍通知其他消费者、已标记对象的审计白名单、单消费者异常不影响其他消费者、审计数据库失败不影响业务，以及业务自身失败仍原子回滚。

## Spring 原生事件接入约定

通用仓储及需要特殊写入的具体仓储直接注入 ApplicationEventPublisher，调用 publishEvent(change)。不保留 DataChangePublisher 接口、DefaultDataChangePublisher、自定义消费者列表或事务同步注册。

AbstractDataChangeListener.onDataChange 是继承的 Spring 监听入口，使用 @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)。Spring 负责注册、筛选事件和事务阶段；基类只捕获运行时异常并记录安全摘要，调用子类的 handleChange。新变更监听器通过@Bean等标准方式注册；不能重写全局 ApplicationEventMulticaster 的错误处理来吞掉其他 Spring 生命周期事件异常。

DataChangeConfiguration 使用 @EnableTransactionManagement 注册 Spring 的事务事件监听基础设施，不获取或检查业务事务。数据库审计的 REQUIRES_NEW 保留在实际持久化用例中，与事件发布侧无关。监听仍为进程内同步处理，未引入 @Async 或可靠消息。

数据库实体为SysChangeAuditLog，对应sys_change_audit_log。它是各类系统资源共用的变更审计日志，不是SysOperationType的专用审计；通过resource_type区分资源，operation区分具体动作。

整条变更审计链路统一使用ChangeAuditLog命名：ChangeAuditLogDTO、ChangeAuditLogService、ChangeAuditLogRepository及对应实现、SystemChangeAuditLogListener；组件由BasicConfiguration统一扫描。Service使用recordChange，仓储使用insertChangeLog，类、方法和Bean命名同步更新；不保留旧名兼容别名。

事务仅声明在Service公开方法中。仓储负责实际写入与事件发布，使用业务Service事务；审计监听器自身不声明事务，委托DefaultChangeAuditLogService.recordChange以REQUIRES_NEW保存辅助日志。
