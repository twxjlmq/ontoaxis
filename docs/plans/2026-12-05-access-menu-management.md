# 角色授权、菜单管理与工作台实施计划
> 历史方案说明：当前权限目录已改为扫描 Controller 的 RequiresPermission(value, label)，ModuleCapabilityProvider/NavigationEntry 已移除；以[现行权限设计](../design/authorization.md)为准。

依据：已确认的 docs/design/authorization.md 与 menu-authorization.md；用户已批准按建议实现。

## 范围与约束
沿用 Spring Security OAuth2 会话、PostgreSQL 18、jOOQ、Vue 与 Element Plus。显式 Service 授权，GET/POST，CSRF，参数校验、乐观版本、事务审计；无管理员隐式绕过。业务包互不依赖；platform 不依赖业务模块。Java 中文注释、作者乌草坡、since 0.1.0-SNAPSHOT；前端四空格。
角色统一使用 system:authorization:manage 管理；菜单使用 system:menu:manage。保护内置角色，禁止删除/停用或改权；非管理员不能委派自己没有的权限，不能分配管理员角色。管理员成员撤销须保留最后一人。菜单只绑定已注册入口；删除有子项时拒绝；最多 500 菜单、8 层。权限每次请求读数据库，不使用旧权限缓存。

## 共享契约
platform.capability.ModuleCapabilityProvider 提供 permissions()、entries()；PermissionDefinition(code,name,module)；NavigationEntry(entryCode,name,path,icon,requiredPermissions)。CapabilityRegistry 汇总并拒绝重复，entries 路径仅为受控根路径。
access.service.AuthorizationService：void requirePermission(String code)、Set<String> currentPermissions()。从可信 SecurityContext 获得主体，拒绝客户端身份。
platform.security.identity.IdentityObservationService：void observe(AuthenticatedIdentity identity)，OIDC 验证后、准入前登记最小身份信息，以便管理员在用户首次尝试登录后选择授权；不复制账号密码。

## HTTP 契约
GET /api/access/roles?q=&page=1&pageSize=20 -> {items:Role[],total:number}。
Role {code,name,enabled,builtin,version}；POST /api/access/roles/create {code,name,enabled}；POST /api/access/roles/{code}/update {name,enabled,version}；POST .../delete {version}。写入返回 Role，删除返回 {success:true}。
GET /api/access/permissions -> PermissionDefinition[]；GET /api/access/capabilities -> string[]（当前身份的有效权限）。
GET /api/access/roles/{code}/permissions -> string[]；POST 同路径 {permissionCodes:string[],version:number} -> Role。
GET /api/access/identities?q=&page=1&pageSize=20 -> {items:Identity[],total}；Identity {issuer,subject,username}。
GET /api/access/roles/{code}/members -> Identity[]；POST .../members/assign 与 .../members/revoke {issuer,subject,version} -> Role。只能选择可信 issuer 的已登记身份。
GET /api/system/menus -> Menu[]；GET /api/system/entries -> NavigationEntry[]；GET /api/system/navigation -> Menu[]（已过滤的扁平树，只包含可见节点）。
Menu {id:string,parentId:string|null,kind:DIRECTORY|ENTRY,name,icon,sortOrder:number,enabled:boolean,entryCode:string|null,version:number}。
POST /api/system/menus/create {parentId,kind,name,icon,sortOrder,enabled,entryCode} -> Menu；POST /api/system/menus/{id}/update 上述字段及 version -> Menu；POST .../delete {version} -> {success:true}。
错误 {code,message}，400输入、401登录、403权限、404不存在、409版本/引用冲突。均 no-store。

## 执行任务
- [x] A：角色 CRUD、有效权限查询、权限目录、成员映射/分配/撤销；V003 增量 SQL；角色权限变更审计；真实 PG 安全与事务测试。
- [x] B：菜单 CRUD、可信入口注册、导航过滤；V004 SQL；版本及树结构/上限/并发校验；菜单审计；真实 PG 测试。
- [x] C：共享契约、OIDC 登记扩展、API 安全链与统一错误映射。
- [x] D：OpenAPI 生成契约、kernel CSRF JSON 写入；角色/授权/成员与菜单页面；app 路由工作台、失效处理、深链刷新。
- [x] E：全量后端验证、前端格式/类型/构建、边界检查、浏览器闭环与交付记录。

## 审查重点
未登录/普通用户调用管理 Service；撤权后旧会话；委派超出自身权限；最后管理员并发撤销；过期版本；菜单循环/禁用父级/未知入口；CSRF；错误及网络失败界面。

验收证据见 docs/reviews/2026-12-05-access-menu-management-review.md。
