# Spring 原生事务事件改造复查

- 日期：2026-12-09
- 范围：CRUD 模板及业务依赖、原生事件监听、辅助审计与日志、配置装配、相关文档及边界检查。
- 依据：[ADR-0033](../adr/0033-spring-transaction-events.md)、[详细设计](../design/operation-audit.md)、[后端规范](../standards/backend.md)。

## 检查结果

- 通过：删除 DataChangePublisher、DefaultDataChangePublisher、DataChangeConsumer；父类及业务配置直接使用 Spring ApplicationEventPublisher，不注册自定义发布器 Bean，不手工枚举监听器或检查事务状态。
- 通过：AbstractDataChangeListener 使用 @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)，只封装运行时异常隔离；日志和审计监听器实现 handleChange，不修改全局事件广播器。
- 通过：真实 ApplicationContext 及 PostgreSQL 验证继承的监听注解可被识别、提交前不处理、回滚不处理、提交后处理、无事务处理；故障监听器不影响业务及其他监听器。
- 通过：保留 Auditable、白名单、不可变快照、独立审计持久化事务、业务版本与权限约束；业务自身错误仍回滚，辅助审计错误不改变业务成功结果。
- 通过：配置类位于config，导入分组及局部Spring Java Format校验完成；新增监听基类具有中文契约、作者与实际版本，不添加 inheritDoc 占位注释。

## 验证证据

- `mvn -f backend/pom.xml clean verify`：退出码0，190项测试，0失败、0错误、0跳过。
- `node frontend/tools/contracts.mjs --check`：退出码0，OpenAPI与TypeScript契约一致。
- `python scripts/check-boundaries.py`：通过，新增规则禁止恢复自定义发布器、分发及事务同步代码。
- 本地隔离真实服务浏览器回归：退出码0；真实Keycloak登录、独立Nginx、角色及菜单操作、CSRF、版本与内置保护、刷新、退出及后端重启后初始化不重复授权通过。测试使用临时数据库并清理专用容器，未重置实际开发数据库。
- 文档相对链接与 `git diff --check`：通过。

## 边界

仍采用 Spring 默认的进程内同步监听，未引入 @Async、线程池、可靠消息或重试，不承诺跨进程广播或可靠送达。新增辅助监听器须继承统一异常边界或实现等价的本地异常隔离，不能依赖全局广播器隐藏其他 Spring 事件故障。
