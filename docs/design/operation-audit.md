# 业务变更通知与可选操作审计

[设计索引](README.md) · [后端规范](../standards/backend.md) · [ADR-0032](../adr/0032-crud-change-notification.md)

## 职责与主次

业务正确性和可用性优先。操作审计是辅助能力，运行日志、数据库历史及其他用途是相互独立的消费者。业务只发布实际发生的变更，不选择消费者或审计存储；审计异常不得回滚业务或改变成功结果。

不要求业务与审计强一致，不默认引入可靠队列、outbox、补偿或重试，不承诺每次变更都有数据库审计。当前通知在提交后同步逐个执行，进程退出可能丢失通知，消费者处理时间仍可能影响请求返回时间；后续确有需求再单独评估异步投递。

## 公共能力与模块归属

| 类型 | 职责 |
|---|---|
| core.Auditable | 无方法的标识接口，由允许记录审计的业务 Model 实现 |
| platform.service.impl.AbstractCrudService<T> | 通用 insert、update、delete 模板，统一执行实际写入并安排变更通知；也提供特殊用例的受保护通知入口 |
| platform.dto.DataChangeMetadataDTO | 来源类型、资源 ID、操作、可信操作者、目标身份、版本及有界补充事实 |
| platform.event.DataChangeEvent | 不可变变更前后快照与元数据，不是审计 DTO |
| DataChangePublisher / DefaultDataChangePublisher | 提交后投递与逐消费者故障隔离；不选择审计对象 |
| DataChangeConsumer | 消费者公共契约，由实现决定是否处理及处理用途 |
| LoggingDataChangeConsumer | 输出有限运行日志，不依赖 Auditable，不输出完整载荷 |
| system.SystemOperationAuditConsumer | 检查审计标识，对本模块支持的 Model 显式提取白名单字段，再调用持久化用例 |
| platform.dto.OperationAuditDTO | 消费者生成的审计持久化输入，不实现 Auditable，也不冒充变更事件 |
| OperationAuditService / DefaultOperationAuditService | 独立事务保存数据库审计，由消费者调用，不由普通业务服务调用 |

AbstractCrudService 是公共扩展基类，虽位于 service.impl，业务模块可以继承其公开模板契约；不因此允许跨模块依赖其他业务服务私有实现。core 保持纯 Java，不依赖 Spring、system 或审计数据库。

## 通用 CRUD 模板接入

业务实现继承 AbstractCrudService，显式注入 DataChangePublisher。完整业务用例负责校验、版本、引用约束和必要的 @Transactional。使用父类模板执行实际写入，而不是写入完成后再手工发送事件：

```java
insert(menu, menuRepository::insert, changeMetadata);
update(before, () -> {
    // 执行业务更新，检查影响行数或预期版本，返回修改后快照。
    return after;
}, after -> changeMetadata);
delete(before, () -> {
    // 执行实际删除，必要时检查引用或影响行数。
}, changeMetadata);
```

模板不拥有 Repository，不推断 SQL，不自动判断审计标识，不创建业务事务或全局锁。写入异常正常传播，不产生成功通知；通知生成或投递异常只记录安全日志，不反向影响已完成的写入。绕过模板直接写仓储不会自动产生事件。

新增的 before 为空；删除的 after 为空，删除前保存原快照，不在消费时查询已删除资源；修改提供真实前后快照。Model 和补充事实必须不可变或先复制，不能传会在提交前继续改变的实体、懒加载代理或可变集合。

## 特殊业务用例

角色授权、成员分配及初始化按完整业务操作发布事件，不将每条关联表写入伪装为独立 CRUD 审计。RoleChangeService 负责采集并发布完整角色及权限关联事实；无实际变化的幂等操作不通知。角色常规新增、修改和删除仍通过 CRUD 父类模板执行实际写入。

数据范围以 RoleDataScopeModel 聚合定义及已核实的用户、部门目标，通过统一更新模板保存后通知。消费者只能使用事件中冻结的事实，不得重新读取后续版本冒充本次快照。

## 通知时机与故障隔离

有事务时，基础设施注册提交后回调：仅提交成功投递，回滚不通知。无事务时，在写入成功后立即投递，不断言必须存在事务。仅发布基础设施因通知时机需要读取事务状态；业务服务、子步骤和数据提供者不重复判断锁或事务。

逐个调用消费者，单个消费者抛出运行时异常不影响后续消费者，也不改变业务成功结果。异常日志只输出消费者及异常类型，不输出快照、凭据、完整请求或原始异常消息。

审计持久化使用 REQUIRES_NEW，仅用于提交后回调里独立提交审计，避免复用已经提交但尚未清理的业务事务资源。失败只回滚该次审计事务，由通知组件记录并隔离。此边界不替代各业务用例自己的事务，也不向业务方法追加事务存在性检查。业务服务不直接调用底层审计持久化契约；直接调用者仍会收到其异常。

## 审计选择与白名单

Auditable 只控制审计消费者，不控制事件发布。新增检查新快照，删除检查旧快照，修改检查对应业务对象。请求 VO、通用变更事件和审计 DTO 不实现该标识。

当前 MenuModel、OperationTypeModel、RoleModel、RoleDataScopeModel 已实现标识。SystemOperationAuditConsumer 仅处理这些明确支持的类型；未知类型即使带标识，也不自动反射或序列化整个对象。其他模块可以注册自己的消费者，不需要修改通用父类或添加全局资源枚举。

角色白名单包含 roleId、code、name、enabled、builtin、version、permissionCodes；角色删除保留旧值。菜单记录 id、parentId、menuType、name、icon、sortOrder、enabled、entryCode、version、routePath、accessPermissionCode 和操作绑定。数据范围仅记录 issuer、mode、version、userIds、departmentIds，不复制身份平台完整资料。

每份 JSON 快照按 UTF-8 限制为131072字节。密码、令牌、secret、完整 claims、完整请求及不受控字段不能进入事件事实或审计。超限等消费失败不回滚业务，不静默截断后冒充完整记录。

## 存储与验证

普通管理审计共用 system 的 ont_operation_audit，不为每张业务表建立专用审计表。保留 resource_type、resource_id、operation、actor/target 身份引用、摘要、前后 JSONB 快照、版本及 UTC occurred_at。不设置指向业务资源或身份表的外键，删除资源后仍能保留历史。数据库资源不存在或不可用不能阻止主业务；消费者会报告失败。

事件不是消息队列，未实现跨进程广播、可靠送达、自动重试、事件回放、幂等消费或历史恢复。对象动作权威日志及运行状态等业务事实不属于本次辅助审计，其原子性要求由对应业务单独定义。

交付验证须覆盖：父类新增/修改/删除、无事务立即通知、提交前不通知、回滚不通知、删除旧快照、未标记对象仍通知其他消费者、已标记对象的审计白名单、单消费者异常不影响其他消费者、审计数据库失败不影响业务，以及业务自身失败仍原子回滚。
