# 操作类型目录与菜单动态配置

> 当前菜单类型已改为显式menuType枚举：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮仍归页面operations。原DIRECTORY/ENTRY及由父级推断应用的方案已替代，字段约束与开发库说明以[菜单枚举设计](menu-types-and-enum-validation.md)为准。

状态：已实现并通过后端、前端及隔离真实服务验收，详见[交付复查](../reviews/2026-12-08-operation-types-menu-configuration.md)。

## 统一操作类型

system拥有ont_operation_type，字段id、code、name、description、builtin、enabled、sort_order、version。code稳定且唯一，前端按钮通过code识别操作，不根据中文名称猜测；名称允许展示调整。内置常用read/create/update/delete/export/import/approve/reject/publish/archive/execute/retry/authorize/members，允许增加业务语义类型。新增目录项不自动生成按钮或业务实现。

内置类型不可删除、code不可修改；普通类型被引用时禁止删除。停用仅禁止新增引用，不静默撤销已有授权或使已有菜单操作失效。菜单维护中允许保留原已引用停用类型，不能把它新挂到其它菜单。

## 菜单配置

页面菜单填写routePath，后端仅保存配置并校验合法站内绝对路径，不维护另一份写死的前端页面列表。前端Vue Router仍实现实际页面，填写不存在的路由不会生成页面。

页面访问选择已注册read授权编码；菜单操作选择目录类型、显示名称、已有授权编码、排序及启停。同一菜单操作类型不得重复。权限编码必须是已经实现的后端能力，不能用任意接口URL或任意字符串制造权限。菜单操作配置不重写业务接口本身的校验语义。

建议新增ont_menu_route及ont_menu_operation分别拥有路由配置和操作关联；不要破坏已执行SQL的校验和。原菜单树主表的版本保护整次菜单编辑，树、路由和操作修改在同一业务事务，成功后发布变更通知，审计由独立消费者处理。新数据模型和JSON字段在实施前固定。

角色授权按配置的菜单和操作组织，仍保存同一角色权限关联。界面通过稳定operation code匹配实现的按钮，结合菜单绑定和当前用户权限控制显示；没有绑定、配置停用或无对应权限均不显示按钮。后端接口继续用相同受保护业务能力判定，不依赖按钮隐藏。

## 模块边界

所有目录、菜单及授权配置表归system。access通过中立数据提供端口执行页面/功能/数据授权，不依赖system具体仓储。platform仅提供必要契约；app组合，frontend/system承载管理页面。

## 验收

统一目录CRUD、稳定code、内置/引用/版本/停用边界；菜单手填路由、操作类型下拉、已注册权限选择、重复操作拒绝；角色按动态配置授权、前端按钮对标识、接口写权限独立；无配置不能默认放行；原数据保留及迁移校验和一致。

## 已固定的接口契约

操作类型管理使用`/api/system/operation-type`，包含分页list、菜单编辑选项options、create、`/{id}/update`及`/{id}/delete`。类型拥有String id和整型version；创建请求不含version，更新携带当前版本。编码格式为小写字母开头、字母数字下划线或短横线，最多64字符；名称80字、描述500字，排序0至100000。修改不改变稳定编码。

MenuModel及NavigationItemDTO包含routePath、accessPermissionCode、operations；目录的路由和访问编码为空，operations为空。页面操作包含operationTypeId、operationCode、name、permissionCode、enabled、sortOrder；写入请求不接受operationCode，由服务端从目录派生。旧entryCode仅为历史数据过渡，不再作为路由或鉴权依据。授权树提供相同配置，requiredPermissions仅包含页面访问权限。

新增操作类型管理页面`/system/operation-types`，使用`system:operation-type:read/create/update/delete`权限。管理列表与选项分开授权：列表要求类型read，菜单选项要求菜单read；停用项仍返回用于旧引用回显，禁止新增引用由后端执行。OpenAPI为跨端契约来源，生成TS类型后使用。

数据库新增V015操作类型、V016菜单路由及旧约束调整、V017菜单操作及V018种子。既有13份历史迁移保持字节不变，已存在菜单及角色关联保留。

实现容量边界：最多500项菜单、500种操作类型，每页面最多50个操作；路径最多256字符且全局唯一，授权编码最多128字符。批量查询与批量写入操作绑定，超限明确拒绝。

授权维护须保留撤销通道：停用操作仍已被角色授予时允许取消；菜单或操作绑定被删除后，已有真实权限不会自动撤销，角色授权页单独列出未绑定的已有授权，允许管理员撤销但不在该区新增授权。不能因隐藏菜单配置而使仍有效的权限无法管理。

旧菜单迁移的唯一拥有者选择及重复目标处理见[ADR-0027](../adr/0027-configurable-menu-operation-types.md)。不删除旧菜单或角色授权，未完成路由的ENTRY在管理页明确提示待配置。

菜单编辑的已注册授权编码选项由`/api/system/menu/permission-options`提供，仅要求菜单read，不能强制菜单管理员同时拥有角色管理或授权权限。角色管理目录查询仍使用独立受保护入口。

## 固定菜单配置恢复入口

系统设置提供显式“恢复菜单配置”入口，要求当前真实权限包含菜单read及至少一项菜单写权限，不检查客户端administrator标志。进入`/system/menus?recovery=true`时显示恢复模式提示，菜单的创建、修改、删除分别只按实际`system:menu:create/update/delete`判断，后端仍执行同一RequiresPermission、委派约束、版本与审计。恢复模式不扩大角色持有的权限，也不应用到角色或其它业务页面。

此入口处理父目录停用、菜单被删除、菜单自身操作绑定误配置等情况。普通页面与普通菜单管理仍使用canOperate并对缺失/停用绑定拒绝；退出恢复模式后恢复普通配置控制。不能因为导航隐藏导致已经合法持有菜单维护权限的人无法修复配置。
