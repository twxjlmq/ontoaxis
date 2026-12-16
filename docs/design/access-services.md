# 入口访问控制与业务服务职责

当前基线：[ADR-0030](../adr/0030-unified-permission-resource-data.md)、[ADR-0029](../adr/0029-entry-authorization-business-services.md)、[模块职责](access-system-boundary.md)、[事务并发](../standards/backend.md#业务事务与并发控制)。

## HTTP访问层

Controller公开入口声明权限编码、可选目标参数及数据来源。access执行功能权限、数据范围与必要的通用防提权约束。Controller不主动check/authorize，只做协议适配，消费已检查的目标版本及可信actor元数据。

Controller 通过 `AuthorizationMetadataContext.requireCurrent()` 读取本次授权元数据。已有目标 ID 时使用 `requireMatchingTarget(id)` 核对目标并取回同一份元数据。拦截器在 finally 中恢复外层调用或清理线程变量。客户端不能提供已经授权或管理员标志替代检查；角色或菜单目标在授权后变化，业务前置版本比较返回409，必须重新授权。

## basic 业务层

| 用例/设施 | 职责 |
|---|---|
| RoleManagementService | 角色查询/CRUD、内置角色保护、业务版本和引用 |
| RolePermissionService | 角色权限数据、增量/替换形状、版本与关联变更 |
| RoleMemberService / RoleMemberWriter | 实时复核目录用户，按角色保护版本、成员完整性和最后管理员，原子保存展示缓存与成员关联 |
| RoleDataScopeService / RoleDataScopeWriter | 范围配置形状、目标引用与原子保存，不判断调用者是否管理员 |
| MenuService / MenuAuthorizationService | 菜单/路由/操作配置、配置授权树，不判断调用者权限 |
| OperationTypeService | 类型目录、稳定编码、引用和内置保护 |
| IdentityDirectoryService | 实时查询外部用户，登录或分配角色时更新已验证身份的展示缓存 |
| IdentityPlatformDirectory | 向已鉴权的 IdentityPlatformController 提供外部身份源的只读目录 |
| PermissionCatalogService | 同步代码声明并向 PermissionController 提供权限目录 |
| RoleGrantService / AuthorizationQueryService | 前者实现 AuthorizationDataProvider，在事务外核验直属群组。后者在只读事务中统一查询角色、权限和数据范围 |
| IdentityAccessService | 读取用户详情，保护本地访问状态和本人时区更新 |
| RoleGroupService | 锁定目标角色并处理直属群组映射的绑定、去重和解除 |
| AuditQueryService | 按入口固定的日志类别做时间、关键词过滤和分页 |
| 具体Repository / ChangeAuditLogService | 仓储写入后统一通知，独立消费者按需调用审计持久化 |

完整写用例自行声明@Transactional默认REQUIRED，保留目标角色行、树或初始化状态等必要业务保护。不声明RequiresPermission，不依赖当前登录身份或access策略上下文，不以调用者的角色/管理员标志决定是否执行业务。

内置保护、最后管理员、版本与引用是业务不变量；当前人是否允许管理内置角色成员、能授予哪些权限则属于access访问策略，两者不能混淆。

## 非HTTP

不实现通用任务身份或执行授权框架。具体调用实现根据实际数据决定是否及如何鉴权；业务Service不自动知道调用者是谁，审计主体等必要业务元数据由调用入口明确提供。

验证实际HTTP越权、目标变化409、直接Service无SecurityContext的业务测试、业务并发与审计消费者故障隔离，不再以Service直接调用拒绝代表入口授权正确。

## basic 包结构与数据流

| 包（相对 io.ontoaxis.basic） | 内容 |
|---|---|
| service / service.impl | service统一放公开接口，service.impl统一放实现及内部协作类，不再按功能细分子包 |
| service.impl | 同时包含平台初始化、操作审计契约的本模块实现，不再设置单类功能子包 |
| dto | 写入元数据、服务命令和聚合传输对象，统一 DTO 后缀 |
| vo | 独立请求、接口展示对象，统一 VO 后缀 |
| entity | 角色、菜单、身份映射、操作类型等 JPA 实体 |
| repository / repository.impl | basic 仓储契约及 JPA 实现，持久化技术设施归 core |
| integration.authorization | 向 access 提供数据事实的中立契约实现 |

HTTP 请求 VO → Controller 协议适配 → DTO 或明确业务参数 → Service → Repository/Entity；Controller 将查询结果转换为展示 VO。菜单 SaveMenuVO 与操作类型 SaveOperationTypeVO 显式调用 toDTO，业务服务不接收 HTTP VO。统一权限参数读取器按注解明确的参数或属性路径取值，access 查询可信资源事实并检查，业务层不读取入口安全上下文。

该整理不更改数据库结构、接口 URL、JSON 字段、权限编码或授权规则。稳定的公共响应容器及其他模块已有契约不因本次局部整理强制重命名。命名约束见[后端规范](../standards/backend.md#服务包与数据对象职责)。

数据对象直接存放在 io.ontoaxis.basic.entity、io.ontoaxis.basic.dto、io.ontoaxis.basic.vo，不再增加 sysRole、menu、identity、operation 子包。其他后端模块遵循相同扁平规则；service 的职责分包保持不变。

共享授权契约已按服务、上下文、策略、DTO 分开，具体包位置见[模块协作中的公共契约](access-system-boundary.md#core-契约位置)。系统数据范围管理聚合使用 RoleDataScopeDetailsDTO，与平台 RoleDataScopeDTO 配置事实区分。

## 统一功能权限与数据权限

当前基线：[ADR-0031](../adr/0031-minimal-permission-annotation.md)，承接 ADR-0030 的统一资源鉴权。EntryPolicy、逐操作事实解析器、访问策略执行器和注册分发器已移除。

RequiresPermissionAuthorizationManager 从 Spring Security 获取当前认证主体，检查 RequiresPermission.value，并由 ResourcePermissionChecker 读取可信资源事实、合并数据范围后返回明确决策。AuthorizationManagerBeforeMethodInterceptor 执行允许或拒绝；通过后 AuthorizationMetadataContextInterceptor 只管理入口事实作用域，Controller 将可信操作者和版本元数据传给业务。异常、返回及嵌套调用均恢复原上下文，不在作用域拦截器中重新鉴权。

```java
@RequiresPermission(
    value = "dataset:dataset:delete",
    label = "删除数据集",
    dataProvider = "datasetPermissionDataProvider",
    resourceId = "#request.id")
```

上例是未来数据集业务的接入示例，不表示数据集删除功能已经实现。dataProvider 是该模块提供的只读 Spring Bean 名称，必须实现 PermissionResourceDataProvider；resourceId 仅定位记录，所属模块提供可信身份源和实际创建人 ID，部门由 access 按 SSO 当前成员展开。普通业务资源事实默认 dataScoped=true；角色和菜单配置无归属字段，由可信提供者返回 dataScoped=false，保留功能权限及独立的敏感角色授权保护。dataProvider 可省略，此时按权限前两段与提供者 resourceTypes 唯一匹配；显式配置失败不回退，匹配缺失或歧义均拒绝。

RolePermissionDataProvider、MenuPermissionDataProvider 分别提供当前配置资源事实，由 basic 组件扫描装配；独立菜单功能不需要注册角色操作。Bean 名称与公共接口查询兼容 JDK、类代理，不强制全局代理方式。数据读取端没有授权判断，access 没有业务表访问或逐操作策略选择。

通用注解只声明功能及可选资源目标。敏感角色委派、目标覆盖、管理员和可信身份源由 Controller 原生 PreAuthorize 调用 access 的 RoleManagementAuthorization 检查；菜单绑定不是授予权限，不要求配置者持有被绑定的全部权限。不通过控制器名、方法名或 URL 猜测规则。接口地址、JSON、业务事务和数据结构保持。

同一请求复用调用者的授权快照。查询数据范围时，每批最多读取 32 个权限编码，每个编码仍限制 500 个有效角色。敏感角色操作在委派检查时重新读取目标权限，防止两次检查之间目标获得调用者未持有的权限。写入时还会核对受保护资源的版本。

规则与参数边界见[统一注解要求](../standards/backend.md#requirespermission-的目标参数与数据范围)；单条数据、查询范围及并发要求见[权限设计](authorization.md)。
