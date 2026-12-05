# 访问管理服务职责

[设计索引](README.md) · [权限设计](authorization.md) · [持久化职责](access-persistence.md)

## 拆分原因

AccessManagementService原先同时实现AuthorizationService和IdentityObservationService，并处理角色定义、权限授权、成员变更、身份目录及启动同步。它承载实际规则与多个事务，不是只做转发的门面；不同能力变化都要修改同一类。

现已删除该聚合类。HTTP控制器直接调用对应服务，不再建立同名包装器或另一层万能门面。Facade模式本身可以用于需要统一入口的流程，但不能据此把独立业务职责集中到一个类。

## 服务分工

| 契约或协作者 | 职责 | 实现或实际调用方 |
|---|---|---|
| RoleManagementService | 角色分页查询及创建、修改、删除；保护内置角色、检查引用与编辑版本 | DefaultRoleManagementService；管理控制器 |
| RolePermissionService | 权限目录与角色权限查询；增量grant/revoke/change；显式replace | DefaultRolePermissionService；管理控制器 |
| RoleMemberService | 成员查询、assignRoleMember、revokeRoleMember；可信身份、成员上限及最后管理员保护 | DefaultRoleMemberService；管理控制器 |
| AuthorizationService | 当前有效权限、读鉴权、已有事务内锁定授权并重新鉴权 | DefaultAuthorizationService；各管理服务及system菜单服务 |
| IdentityDirectoryService | 实现IdentityObservationService登记可信身份，提供受保护身份查询 | 登录准入前回调及管理控制器 |
| OidcIdentityProvider | 从当前已认证OIDC主体提取身份，精确匹配OAuth2客户端配置的issuer | 授权、角色管理及身份目录 |
| PermissionCatalogService | 可信模块声明读取与启动同步；不作为面向用户的未鉴权管理入口 | 模块ApplicationRunner、授权过滤及权限管理 |
| RoleDelegationPolicy | 权限列表边界、操作者委派范围及原有有效权限的共同规则 | 角色定义、权限与成员管理服务 |
| RoleAuditService | 当前角色/权限快照读取、白名单事件组装及提交后结果日志；不包含业务鉴权 | DefaultRoleAuditService；角色写服务与可信初始化 |
| RoleService | 登录准入的有效角色/权限查询，以及已有事务中的可信初始化关联 | DefaultRoleService；准入服务和AdministratorService |

RoleManagementService管理角色定义；RoleService保持登录准入与可信初始化契约，后者不能替代受保护管理入口。仓储按持久化职责继续复用，不随Service拆分复制SQL。

管理权限编码由RoleManagementService.MANAGE_PERMISSION单点声明，值仍为system:authorization:manage；不是类名、方法名或HTTP路径自动推导的编码。

## 事务与安全不变量

角色、权限、成员写入口在公开实现方法上开启事务，先调用AuthorizationService.requirePermissionForWrite，取得固定授权写锁后重新校验当前有效权限，再读取并修改目标。不要把事务放回Controller，也不要依赖同类自调用开启事务。

成员分配与撤销是两个明确的公开方法，内部可共享完整变更流程；各自通过Spring代理开启事务。成员增量不推进角色版本；权限真实差量推进版本且只记录一次审计，无实际变化保持幂等；显式replace与角色编辑保持客户端CAS。

最后管理员检查和成员写入处于同一个授权锁事务中。审计同步参加业务事务，失败回滚；结果日志在成功提交后输出，回滚不误报成功。角色删除使用删除前快照，其他操作取得当前结果快照。

身份登记仍只接收框架已验证的身份，不授予角色，不复制Keycloak用户、群组或密码。可信身份解析与显示映射保存分开，默认不信任客户端自报操作者。

## 对外契约与验证

已有HTTP路径、请求与响应保持一致，前端无需适配。控制器只做绑定、验证及禁止缓存的响应适配；服务直接调用同样执行鉴权。真实PG回归覆盖未登录直接调用、内置保护、委派范围、并发增量、CAS、撤权、成员幂等、最后管理员及审计回滚。
