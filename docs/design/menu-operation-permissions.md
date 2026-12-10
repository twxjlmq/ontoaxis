# 页面访问与按钮操作权限

## 用户可见语义

菜单授权只决定能否进入页面并查看内容。功能操作授权控制该页面新增、修改、删除及专属操作按钮，并保护相应后端用例。系统管理仅为菜单目录，不是笼统功能权限。

| 页面 | 页面访问 | 独立操作 |
|---|---|---|
| 角色管理 | system:sysRole:read | system:sysRole:create、update、delete、authorize、members（均带system:sysRole:前缀） |
| 菜单管理 | system:menu:read | system:menu:create、update、delete（均带system:menu:前缀） |
| 操作类型 | system:operation-type:read | system:operation-type:create、update、delete |

角色授权和数据范围配置使用system:sysRole:authorize；数据范围配置另外保留服务端系统管理员身份限制，不能靠普通授权管理员给自己扩大数据范围。

## 实现约束

- 页面入口和路由只依赖read，菜单树选择只改变read，不自动授予任何写操作。
- 角色授权树按已配置的菜单和菜单操作展示，不再按笼统模块分组；页面read与操作逐项选择，不因选择目录就隐式获得全部写权限。
- 所有权限仍由实际 Controller 的 RequiresPermission(value, label) 声明，存入现有角色权限关联；没有第二套角色菜单关联，没有从URL或方法名动态生成的权限。
- 前端共享有效权限与菜单操作绑定，按钮通过canOperate(routePath,operationCode)独立判定，不因administrator字段或页面可进入而放行。撤权刷新后即时更新展示。
- 后端Controller入口以RequiresPermission声明相同操作码，由access拦截；即使手工构造请求，未获对应写权限仍403。角色/菜单的调用者委派范围由access验证，Service保留业务版本、事务和审计约束。
- 创建权限不隐含修改/删除，修改权限不隐含新增/删除。目录启停不替代实际功能授权。未获read而仅获create的身份不能通过菜单进入页面；配置者应明确同时配置所需页面访问。
- 旧的system:authorization:manage和system:menu:manage不继续作为大权限兜底，也不自动把旧普通角色扩展为全部新操作。内置管理员由受控目录同步获得新的已声明且启用的权限。

## 验收

只读用户可查询不可创建/修改/删除，新增用户仅显示新增按钮且服务端拒绝其它写操作；编辑与删除分别验证。角色授权、成员操作独立于角色编辑。验证页面菜单选择不会勾选操作、普通操作授权不因管理员标识绕过、撤权后按钮更新及直接构造HTTP请求仍拒绝，直接Service测试只验证业务规则。

菜单手填路由、统一操作类型、绑定与类型CRUD的当前基线见[配置设计](operation-type-menu-configuration.md)。
