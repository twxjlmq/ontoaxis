# HTTP入口授权与业务服务分离复查

范围：Controller功能/目标policy声明，access入口拦截，system纯事实提供，业务Service仅业务规则/事务/并发；审计actor和目标前置版本由入口独立服务端参数传递。

非HTTP调用仅规范说明，不实现任务身份或通用执行授权框架。

当前规则以[ADR-0029](../adr/0029-entry-authorization-business-services.md)和[后端规范](../standards/backend.md#入口授权与业务服务边界)为准。
## 复查结果

- 通过：HTTP Controller声明功能权限及显式目标policy，access的PermissionAdvisor和ManagementEntryPolicyEvaluator执行判定；Controller仅映射参数和消费已检查结果，不主动调用check/authorize。非HTTP没有新增框架或配置。
- 通过：业务Service无RequiresPermission、CurrentIdentityProvider、AuthorizationService、CheckedEntryContext或SecurityContext/Session依赖；调用者的委派上限、管理员限制、可信来源规则已迁移到访问层。权限编码集中在system.capability元数据类，不留在业务Service接口。
- 通过：system目标提供者只返回版本、内置属性和权限/菜单绑定等事实；单菜单按SQL ID查询，复用路由/操作映射，不在策略查询中加载全树。
- 通过：actor与目标版本由入口独立服务端参数传入WriteMetadata，不属于HTTP请求体，不在Service重新鉴权。业务Service清空SecurityContext后仍可验证纯业务；最后管理员、内置角色、引用、版本、事务及目标资源并发约束保留。
- 通过：真实PG与HTTP入口覆盖READ/CREATE等细粒度、匿名与撤权拒绝、角色权限增撤/替换、成员可信源/内置成员保护、管理员数据范围、菜单新增绑定权限上限。
- 通过：无客户端版本的DELETE竞态：策略读取目标后，另一个事务真实提交更高权限；业务行保护内比较服务端前置版本返回409，角色及新权限保留；下一请求按新目标权限返回403，未靠旧客户端编辑版本掩盖竞态。
- 通过：拦截器11项定向测试覆盖精确Controller权限/policy、事实类型错配拒绝、嵌套异常后的上下文恢复/清理、可信actor与目标版本。错配不会落入默认允许分支。
- 通过：JDK25下backend clean verify，150 tests，0 failures，0 errors，0 skipped。其后仅强化菜单有效operation越权载荷和DELETE服务端版本竞态断言，15项及单项定向复验通过，生产逻辑未变。
- 通过：新增/修改Java未使用import检查为零，业务与访问层依赖边界、无全局授权锁、公共仓储包归属、18份迁移静态检查、diff及文档链接检查通过；13份历史迁移SHA与原清单一致。
- 通过：最后整理本次生产文件的Java/jakarta/第三方/Spring/静态导入分组，仅导入顺序变化，Maven validate再次通过。

## 真实部署验证

最新Jar、独立Nginx生产前端、临时隔离PG和现有Keycloak执行已提交的真实管理Playwright用例，最终exit0。验证首次初始化、登录、角色CRUD/授权/成员、菜单及操作类型配置、CSRF/版本/内置保护、刷新、退出和临时后端重启后登录。临时容器及进程测试后清理，用户IDE/Vite未被停止。

## 文档与范围

已更新后端、设计、安全与验证规范及当前授权设计，旧Service注解/主动鉴权/全局授权锁说明被替换；ADR-0024旧决定标明后继ADR。增加静态门禁，禁止业务Service重新引入权限注解、调用者安全上下文或权限编码常量。

非HTTP仅说明由具体实现基于实际数据决定是否及如何鉴权，不提供统一任务身份或执行授权框架。通用字段权限和未来资源表达式不在本次已实现范围。HTTP路径/JSON、SQL迁移和前端未改，不重复无关前端构建；真实用户数据库、Keycloak客户端和秘密配置未改，代码未提交。
