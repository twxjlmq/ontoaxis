# 角色菜单及数据范围

状态：角色配置、目录适配、范围解析与jOOQ条件接口已实现，部署验收见复查记录。用户已确认部门使用 Keycloak Realm Groups 层级群组。

## 决策

- 角色授权分为菜单/页面、功能操作、数据权限。菜单树只组织已声明功能权限，仍保存ont_role_permission，不新增第二套role-menu关联；多个页面共享一个功能权限时在界面明确说明，不能宣称可独立隔离。
- 每个普通角色配置一个数据范围：SELF、DEPARTMENT、DEPARTMENT_AND_DESCENDANTS、ALL、CUSTOM。未配置默认SELF，管理员内置角色固定ALL且不可编辑。
- 当前身份域的所有 Realm Groups 均作为部门。一个人直接属于多个部门时，部门范围取这些部门的并集；部门不默认包含祖先，部门及下级才展开后代。CUSTOM的部门选择只含指定部门，不暗含其子部门；人和部门取并集。
- 个人数据以可信ownerIssuer/ownerSubject判定，部门数据以资源归属departmentId判定；修改人不是所有者。数据所属部门由资源拥有模块受控写入，不能信任客户端伪造。
- 数据范围只能缩小功能权限允许的数据；按当前操作权限筛选有效角色后合并范围，避免把无该功能权限的ALL角色扩大另一SELF角色的权限。未匹配、目录不可用或归属缺失均不放行。
- 当前业务数据模块仍是骨架；实现可执行的统一范围解析、单资源判定及jOOQ条件接口，并在隔离PG验证分页/统计/更新/删除，不虚构已有数据集对象页面已接入。全局角色/菜单配置仍由独立管理权限保护，不按个人数据范围过滤。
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

Java出站目录契约：io.ontoaxis.core.security.identity.IdentityPlatformDirectory：issuer()、findUsers(q,page,pageSize):AccessPage<DirectoryUser>、findDepartments(parentId):List<DirectoryDepartment>、getUser(userId):DirectoryUser、getDepartment(departmentId):DirectoryDepartment、findUserDepartmentIds(userId):Set<String>、findDepartmentAndDescendantIds(Set<String>):Set<String>。按稳定标识实时核对当前身份域中的部门。调用上限和故障降级见[身份目录](identity-platform-directory.md)。

## 验收

覆盖五类范围、多角色按操作合并、跨issuer、撤权、停用、无部门、未知目录/失效选择、恶意ID、并发保存及回滚；菜单权限与页面实际准入一致。用户候选分页、部门懒加载、读写目录错误态及标签提示/遮罩防关闭均须验证。

## 业务模块接入

业务入口仍使用RequiresPermission拦截功能权限。access统一拦截器/查询适配层取得 `DataScopeService.resolveCurrentScope(permissionCode)`，将 `DataScopeConditionFactory.createCondition` 产生的条件与业务条件同时用于查询、count、更新和删除，不在内存分页后过滤。单条归属使用ResolvedDataScopeDTO.allows；它不替代功能权限、资源状态或写入并发校验。

资源拥有模块维护可信归属签发者、所有者主体和部门ID。身份变动不修改资源历史归属，转移数据部门必须走受保护业务动作。未提供归属或身份源不同拒绝，不允许以客户端提交的所有者替代数据库当前值。普通角色缺省SELF；只有实际授予当前操作的角色参与范围合并。

配置时实时核实目录先于写事务；范围保存与目标替换使用同一业务事务，审计在提交后独立消费，预期版本冲突返回409。运行时目录读取去重并有整体时间预算；上游超时/失效不扩大范围。

## 单条注解接入与实际边界

RequiresPermission 的 resourceId 指定具名目标，dataProvider 可选；显式配置优先，省略时按权限编码前两段与提供者 resourceTypes 唯一匹配。缺失或歧义拒绝，不枚举操作类型。数据来源实现 PermissionResourceDataProvider，只返回数据库真实归属和可选版本。请求自报的所属人、部门无效；需要防止检查后陈旧写入的业务必须消费可信版本，通用权限拦截不替所有业务强制版本。

该链路已经使用真实角色权限关联、五种范围和临时PG资源表验证HTTP删除允许/拒绝、伪造归属、撤权优先及归属变化409。测试资源表不进入生产迁移；数据集及本体实际资源由后续业务模块映射自身来源。

系统角色和菜单没有所属人/部门字段，其可信资源事实显式返回 dataScoped=false，执行功能权限和独立敏感角色授权约束。列表、分页和统计仍需在数据库查询前接入可信范围，不能因单条注解可用而省略列表过滤，也不要求业务Service读取当前登录人。
