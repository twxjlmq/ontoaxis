# 角色菜单及数据范围

部门使用 Keycloak Realm Groups。单条校验、JPA 和 jOOQ 共用按操作计算的用户范围。见 [ADR-0041](../adr/0041-creator-data-scope.md)。

## 决策

- 角色授权分为菜单/页面、功能操作、数据权限。菜单树只组织已声明功能权限，仍保存ont_role_permission，不新增第二套role-menu关联；多个页面共享一个功能权限时在界面明确说明，不能宣称可独立隔离。
- 每个普通角色配置一个数据范围：SELF、DEPARTMENT、DEPARTMENT_AND_DESCENDANTS、ALL、CUSTOM。未配置默认SELF，管理员内置角色固定ALL且不可编辑。
- 当前身份域的所有 Realm Groups 均作为部门。一个人直接属于多个部门时，部门范围取这些部门的并集；部门不默认包含祖先，部门及下级才展开后代。CUSTOM的部门选择只含指定部门，不暗含其子部门；人和部门取并集。
- 按创建人授权的记录使用服务端写入的 `creator_id`，取登录身份的稳定 subject。部门范围读取 SSO 当前成员。创建人调动后，原部门和新部门在下一请求按新成员关系查询历史记录。修改人、展示名与客户端提交的身份不参与授权。
- 数据范围只能缩小功能权限允许的数据；按当前操作权限筛选有效角色后合并范围，避免把无该功能权限的ALL角色扩大另一SELF角色的权限。未匹配、目录不可用或归属缺失均不放行。
- 操作日志、登录日志、安全审计按操作人过滤，应用接入管理列表按负责人过滤。角色、菜单等全局配置仍由独立管理权限保护。个人令牌、本人通知保留原有的个人边界。
- 数据范围写入首期仅系统管理员可配置，避免有角色管理功能权限的受限管理者给自己扩权；查询仍受角色管理权限保护。后续委派扩展须证明范围包含关系，不默许全量委派。
- 用户和部门候选从Keycloak Admin REST读取，无本地目录兜底。独立client_credentials注册keycloak-directory，网页登录client不获取管理权限；只授予实际读取所需最小realm-management权限。不限定单一根群组。未配置只读客户端时目录接口明确503，其它登录和SELF配置仍可用。
- 自定义选择保存稳定用户/群组ID及服务端核实的配置时展示快照；当前列表来自Keycloak，快照不作为身份或成员事实来源。最多100用户、100部门。失效引用不扩权。
- 保存以独立数据范围版本防止整批覆盖，创建版本为0、成功保存后递增。变更提交成功后发布事件，由独立审计消费者按需处理；外部目录核实先于数据库写事务。

## 接口契约

- GET /api/system/role/{roleId}/data-scope：DataResponse<RoleDataScopeVO>
- POST /api/system/role/{roleId}/data-scope/save：请求SaveRoleDataScopeVO，DataResponse<RoleDataScopeVO>
- GET /api/system/identity-platform/user/list?q=&page=1&pageSize=20：PageResponse<DirectoryUser>
- GET /api/system/identity-platform/department/list?parentId=：ListResponse<DirectoryDepartment>，按需加载所有顶级群组或指定群组的直接子节点，每次最多500，超过上限拒绝并提示。
- 菜单授权树通过/api/system/authorization-menu/list提供受角色授权权限保护的完整菜单/路由/操作配置，不让前端用本人已过滤导航充当完整授权目录，也不要求角色管理员拥有菜单管理权限。旧/entry/list固定页面目录已移除。

DirectoryUser={id,username,displayName,enabled}。
DirectoryDepartment={id,parentId,name,path,hasChildren}。
SaveRoleDataScopeVO={mode,userIds:string[],departmentIds:string[],version:integer>=0}。
RoleDataScopeVO={roleId,mode,userIds:string[],departmentIds:string[],users:DirectoryUser[],departments:DirectoryDepartment[],version:integer>=0,editable:boolean}。

Java出站目录契约：io.ontoaxis.core.security.identity.IdentityPlatformDirectory：issuer()、findUsers(q,page,pageSize):AccessPage<DirectoryUser>、findDepartments(parentId):List<DirectoryDepartment>、getUser(userId):DirectoryUser、getDepartment(departmentId):DirectoryDepartment、findUserDepartmentIds(userId):Set<String>、findDepartmentMemberIds(departmentId):Set<String>、findDepartmentAndDescendantIds(Set<String>):Set<String>。按稳定标识实时核对当前身份域中的部门。调用上限和故障降级见[身份目录](identity-platform-directory.md)。

## 验收

覆盖五类范围、多角色按操作合并、跨issuer、撤权、停用、无部门、未知目录/失效选择、恶意ID、并发保存及回滚；菜单权限与页面实际准入一致。用户候选分页、部门懒加载、读写目录错误态及标签提示/遮罩防关闭均须验证。

## 业务模块接入

1. 入口用 `@RequiresPermission` 声明功能权限。列表在调用业务服务前向 `DataScopeService.getCurrentUserDataScope(permissionCode)` 传入同一操作编码。接口不指定角色范围，客户端不能提交授权结果。
2. access 先筛选当前操作与当前身份域的角色。有效 ALL 不需要读取部门。SELF 加入本人 ID。部门范围按需展开下级，再对各部门读取直属成员。自定义用户按稳定 ID 核实启用状态，指定部门仅取直属成员。去重后的用户集合为空时返回空页，总数为零。
3. 同一 MVC 请求以有效授权快照隔离结果，按操作复用完整范围，按部门复用成员。新请求或凭据变化重新计算。目录不可用、读取超时或超限时中止查询。单次范围最多合并 1000 个部门和 1000 个用户。目录读取限制见[身份目录](identity-platform-directory.md)。
4. 业务服务显式传递 `UserDataScopeDTO`，不读取登录上下文。JPA 单一身份域创建人表用 `DataScopeSpecification.forCreator(scope, dataIssuer)`，具有身份源和归属主体的记录用 `createDataScopePredicate`。jOOQ 用 `DataScopeConditionFactory.createDataScopeCondition(scope, issuerField, creatorIdField)`。单一身份域表可将已确认的数据来源用 `DSL.val(dataIssuer)` 绑定，不得把请求参数或当前用户身份域当作数据来源证明。
5. 列表和总数共用过滤条件，先过滤再排序、分页、统计。单条资源提供者返回可信身份源与归属 ID，用 `UserDataScopeDTO.hasDataPermission` 检查。更新、删除仍须保护真实写入范围与并发条件。

仅有创建人 ID 的表须保证所有记录来自同一受信身份域。数据混合多个身份域时必须提供行级来源，无法确认来源或创建人时拒绝。SSO 人员调动不回写业务表。

## 单条注解接入与实际边界

RequiresPermission 的 resourceId 指定具名目标，dataProvider 可选；显式配置优先，省略时按权限编码前两段与提供者 resourceTypes 唯一匹配。缺失或歧义拒绝，不枚举操作类型。数据来源实现 PermissionResourceDataProvider，只返回数据库真实归属和可选版本。请求自报的所属人、部门无效；需要防止检查后陈旧写入的业务必须消费可信版本，通用权限拦截不替所有业务强制版本。

该链路已经使用真实角色权限关联、五种范围和临时PG资源表验证HTTP删除允许/拒绝、伪造归属、撤权优先及归属变化409。测试资源表不进入生产迁移；数据集及本体实际资源由后续业务模块映射自身来源。

系统角色和菜单没有所属人/部门字段，其可信资源事实显式返回 dataScoped=false，执行功能权限和独立敏感角色授权约束。列表、分页和统计仍需在数据库查询前接入可信范围，不能因单条注解可用而省略列表过滤，也不要求业务Service读取当前登录人。
