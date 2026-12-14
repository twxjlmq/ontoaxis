# ADR-0034：使用 Spring Security 原生方法授权

- 日期：2026-12-09
- 状态：已接受并实施
- 更新：PermissionAdvisor 的自定义鉴权执行流程；保留精简注解、只读资源来源、请求快照、数据范围、角色防提权及纯业务Service边界。

## 决定

使用 RequiresPermissionAuthorizationManager 实现 AuthorizationManager<MethodInvocation>，从 Spring Security 取得当前认证主体，返回明确授权结果。匹配 RequiresPermission 的切点交给 AuthorizationManagerBeforeMethodInterceptor 执行，不自行调用目标方法，不返回null弃权。原生安全事件与401/403错误适配使用Spring Security类型。

可信入口元数据与授权分开：管理器只在本次 Spring ProxyMethodInvocation 私有属性中留下授权通过的事实；独立 AuthorizationMetadataContextInterceptor 在原生授权之后、PreAuthorize之前建立作用域并在finally恢复。此适配不读取身份或判断权限，不创建锁或事务。客户请求不能提供或覆盖这些私有属性。

原生授权100、上下文110、PreAuthorize200，保留角色委派等敏感管理约束。实际业务事务仍属于Service完整用例，授权不能借机套用全局锁或事务断言。删除旧PermissionAdvisor，不保留双重鉴权链。

## 验证

真实Spring代理验证实现/接口注解、JDK/类代理、已认证/未认证/匿名主体、标准AuthorizationDeniedEvent、功能/数据拒绝、错误数据来源、嵌套异常清理。实际HTTP和PostgreSQL继续验证角色保护、数据范围、目标版本冲突、可信审计身份以及业务回滚。

[权限设计](../design/authorization.md) · [后端规范](../standards/backend.md)。
