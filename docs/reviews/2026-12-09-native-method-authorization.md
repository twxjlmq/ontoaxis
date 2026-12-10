# Spring Security 原生方法授权复查

- 日期：2026-12-09
- 范围：RequiresPermission 方法授权、可信入口上下文、原生安全异常及事件、装配和回归测试。
- 依据：[ADR-0034](../adr/0034-native-method-authorization.md)、[权限设计](../design/authorization.md)、[后端规范](../standards/backend.md)。

## 检查结果

- 通过：移除 PermissionAdvisor，由 RequiresPermissionAuthorizationManager 实现 AuthorizationManager<MethodInvocation>，Spring AuthorizationManagerBeforeMethodInterceptor 执行允许或拒绝；管理器不执行目标方法，不返回弃权结果。
- 通过：从 Spring 提供的认证 Supplier 获取当前主体，未认证或匿名主体不能执行方法；功能与数据范围拒绝使用原生授权拒绝，发布标准 AuthorizationDeniedEvent。
- 通过：可信操作者和目标版本只通过本次 Spring 调用私有属性交给上下文适配器；适配器没有权限逻辑，正常返回、异常及嵌套调用后恢复或清理上下文。
- 通过：真实代理覆盖接口注解及类注解，原生 PreAuthorize 的角色委派保护仍生效；业务 Service 没有入口鉴权或安全上下文依赖，没有新增业务锁或事务判断。
- 通过：401/403 返回统一安全响应，保留参数、目标不存在、版本及存储异常原有状态；上下文 Bean 标记为基础设施，避免不必要的提前代理警告。
- 通过：新增类型中文说明、作者、版本及方法契约符合项目规范；配置留在 config 包，Spring Java Format、边界检查通过。

## 验证证据

- `mvn -f backend/pom.xml clean verify`：退出码0，193项测试，0失败、0错误、0跳过，包含真实PostgreSQL测试。
- 基础设施 Bean 注册修正后再次运行 `mvn -f backend/pom.xml verify`：退出码0，193项测试全部通过，上下文 Bean 提前处理警告已消除。
- `node frontend/tools/contracts.mjs --check`：退出码0，OpenAPI与TypeScript契约一致。
- 本地隔离真实服务浏览器回归：退出码0；真实Keycloak登录、独立Nginx、角色增删改/授权/成员、菜单操作、CSRF/版本/内置保护、刷新、退出及后端重启场景通过。使用临时数据库并清理专用容器，未重置开发数据库。
- `python scripts/check-boundaries.py`：通过，规则禁止恢复旧Advisor及在上下文适配器中混入鉴权。
- `git diff --check`：通过。

## 边界

Spring 原生方法授权仍使用 Spring 代理基础设施，不能依靠同一对象内部调用触发代理拦截。HTTP Controller 为受保护入口；非HTTP调用仍由具体实现决定，不新增通用任务身份框架。上下文适配器保留方法拦截仅为作用域清理，不承担授权判断。业务变更事件及辅助审计与本次安全拒绝事件分别处理。
