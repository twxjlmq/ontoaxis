# ADR-0030：以统一注解执行功能权限与数据范围

- 日期：2026-12-08
- 状态：已接受；注解参数及提供者选择由 [ADR-0031](0031-minimal-permission-annotation.md) 更新，部门归属判定由 [ADR-0041](0041-creator-data-scope.md) 更新；验证记录见[统一鉴权复查](../reviews/2026-12-08-unified-permission-resource-data.md)。
- 替代：ADR-0029 中的操作策略枚举、逐操作事实/策略注册与分发方案；保留其入口鉴权、纯业务服务、可信审计元数据和版本前置条件。

## 问题

ROLE_TARGET、ROLE_GRANT 等全局枚举无法穷举业务功能，并使新增操作需要修改 platform。按枚举强制注册解析/执行器还会耦合独立功能装配。现有 ont_permission、用户角色与 ont_role_permission 已提供功能授权依据，无需再建设逐操作访问策略体系。

## 决定

1. RequiresPermission.value 声明当前方法需要的稳定权限编码，PermissionAdvisor 统一检查当前用户有效角色、权限关联和当前已实现能力。方法已在拦截调用中确定，不以编码反查或执行任意方法。
2. 单条记录声明 dataProvider（所属模块只读 Bean 名称）和 resourceId（具名参数或属性路径），access 经 PermissionResourceDataProvider 查询真实归属及版本，使用 DataScopeService 合并该操作相关角色范围并判断。
3. PermissionResourceDTO 是中立事实，包含 id、version、ownerIssuer、ownerSubject、departmentId 及可选内置状态、管理权限关联。数据来源不自行鉴权、不接收当前人作为可信归属、不允许任意表名或 SQL。
4. 数据来源按 Bean 名称加公共接口查找，支持 JDK 和类代理，无业务操作注册表、全局策略枚举、逐操作 SPI 或空缺省实现。
5. 参数只允许 #id、#request.id、#request.operations[].permissionCode 等明确取值，拒绝任意执行表达式、类型或 Bean 方法访问、缺失/歧义值以及越界展开。
6. 普通业务资源有来源时默认 dataScope=true。系统角色、菜单没有归属字段，明确 dataScope=false；保留功能权限、版本及通用管理防提权约束。不得伪造所有者或给普通业务资源默认关闭范围。
7. grantPermissions/revokePermissions/bindPermissions、requireTargetPermissions、requireAdministrator/requireAdministratorForBuiltin、trustedIssuer 是可组合的明确参数约束，用于保留授权管理的安全性，不识别“角色新增/撤权”等具体业务操作。
8. 检查结果隔离于当前入口并 finally 恢复。数据范围写入必须提供资源版本，业务以普通版本前置条件或原子 SQL 拒绝检查后的陈旧变更，不在访问层加锁或事务。

## 边界

当前角色、菜单配置已迁移，通用单条数据范围链路有真实 PG/HTTP 验证。数据集、本体等业务模块尚需按各自存储映射接入，只读来源是业务数据查询能力，不是附加访问策略。列表、分页、统计应在数据库层合并范围条件，不能逐条读取或内存分页后过滤；单条注解不自动生成任意列表查询。

业务 Service 不读取登录上下文、不主动判断权限。最后管理员、内置资源、引用和状态等仍是业务不变量；非 HTTP 由具体调用实现根据实际数据决定鉴权，本次不引入其通用框架。

## 相关文档

[权限控制详细设计](../design/authorization.md)、[数据范围](../design/role-data-scope.md)、[入口与业务职责](../design/access-services.md)、[后端规范](../standards/backend.md#requirespermission-的目标参数与数据范围)。
