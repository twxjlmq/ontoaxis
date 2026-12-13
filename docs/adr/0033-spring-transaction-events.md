# ADR-0033：复用 Spring 原生事务事件

当前通知位置已由[ADR-0036](0036-repository-crud-change-events.md)调整为通用仓储；原生Spring事件与辅助审计故障隔离约束保留。


- 日期：2026-12-09
- 状态：已接受并实施
- 更新：[ADR-0032](0032-crud-change-notification.md) 中自定义发布、分发和事务回调实现；保留 CRUD 模板、变更事实、Auditable 及辅助处理故障隔离。

## 决定

业务与父类直接注入 ApplicationEventPublisher，调用 publishEvent；删除 DataChangePublisher、DefaultDataChangePublisher、DataChangeConsumer 以及手工消费者枚举、事务状态判断和同步回调。

具体监听器继承 AbstractDataChangeListener，其公共入口通过 @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true) 交给 Spring 管理提交后时机，无事务时直接执行。基类只提供运行时异常隔离，子类在 handleChange 决定用途及支持的资源。

不重写全局事件广播器或其错误处理，不影响普通 Spring 生命周期事件。不增加异步线程池或可靠队列。数据库辅助审计的独立事务仍由审计持久化用例承担，不能放回发布器或业务模板。

## 验证

使用真实 Spring Bean 和 PostgreSQL 验证继承的监听注解可被识别、提交前不处理、回滚不处理、提交后及无事务处理，以及故障监听器不影响业务或其他监听器。不能仅直接调用监听器方法证明事件链路正确。

[详细设计](../design/operation-audit.md) · [后端规范](../standards/backend.md)。

## 后续调整

实体事件携带实际实体。默认日志监听器和监听器基类已移除，业务消费者通过 Spring 注解自行订阅，系统审计继续消费独立的业务快照。
