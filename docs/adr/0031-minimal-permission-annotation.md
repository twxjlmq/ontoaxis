# ADR-0031：精简权限注解与可选数据来源

- 日期：2026-12-08
- 状态：已接受
- 更新：[ADR-0030](0030-unified-permission-resource-data.md) 的参数及提供者选择；保留入口授权、可信数据来源、纯业务服务和数据范围判断。

## 决定

1. RequiresPermission 只保留 value、label、resourceId、dataProvider。前两者必填，后两者可选。无 resourceId 时只检查功能权限；单独配置 dataProvider 报配置错误。
2. resourceId 读取 MVC 已绑定参数：path/query 使用 #id，body 使用 #request.id；不再添加来源开关，不执行任意表达式。
3. 显式 dataProvider 按 Bean 名和公共接口查找，错误立即拒绝。省略时以权限编码前两段与提供者 resourceTypes 匹配，必须唯一。默认空 resourceTypes 的提供者仅支持显式引用；支持 JDK 和类代理，不猜测表名。
4. 普通资源默认按真实归属校验行范围。无归属的系统角色、菜单，由可信资源事实显式 dataScoped=false；不通过注解为单个接口开关数据范围。
5. 所有操作使用请求初始化的同一授权快照；请求结束清理，下一请求重新加载。移除 write 及所有接口级刷新约定。业务事务、版本和并发控制由完整业务用例决定。
6. 角色委派上限、目标权限覆盖、敏感管理员及可信身份源保护保留，改由 Controller 的 Spring Security 原生 PreAuthorize 调用 access 专用组件执行。Service 不鉴权；不恢复 EntryPolicy、操作枚举或逐操作 SPI。
7. 菜单绑定只描述页面关联的操作，不是授予角色权限。配置者可绑定系统已有的有效权限编码，不要求其持有所绑定的全部权限；角色授权仍检查委派上限。

## 验证

验证自动唯一匹配、显式优先且错误不回退、代理兼容、缺失/重复来源、错误目标、真实 HTTP 数据范围拒绝、角色提权拒绝、菜单配置不授予权限，以及请求内快照一致与下一请求撤权生效。相关规则见[后端规范](../standards/backend.md#requirespermission-的目标参数与数据范围)。

## 请求授权装配调整

认证和会话继续由 Spring Security 管理。应用权限首次使用时读取，有效授权在 Spring MVC 请求属性内复用，下一请求重新读取。移除 AuthorizationContextFilter 和应用授权 ThreadLocal，固定授权依赖使用构造注入。
