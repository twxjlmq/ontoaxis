# ADR-0029：入口访问控制与业务服务分离

> 当前修订：操作枚举与逐操作策略注册已由 [ADR-0030](0030-unified-permission-resource-data.md) 替代；本文入口鉴权、纯业务、可信审计及业务版本边界仍有效。

- 日期：2026-12-08。
- 状态：已接受，已实现并通过验证。
- 替代：ADR-0024及后续设计中在业务Service挂RequiresPermission、Service主动检查调用者委派/管理员范围的方案。
- 保留：ADR-0026的system配置数据/access执行边界，ADR-0028的业务用例拥有事务及资源粒度并发控制。

## 决定

HTTP Controller以RequiresPermission声明功能权限及显式目标policy，access统一拦截执行功能及目标访问策略。Controller只做协议与安全事实适配，不主动调用授权判断；业务Service不读取SecurityContext/Session或当前调用者角色，不持有权限注解/AuthorizationService/入口策略上下文。

system提供角色版本、内置属性、有效权限及菜单绑定等纯事实，access决定可委派范围、管理员限制、可信身份源等访问规则。内置保护、最后管理员、版本、引用及事务原子性保留在业务用例。

目标授权判断后的并发变化以服务端目标版本作为普通业务前置条件；业务在目标行保护下比较，不相符返回409，不能继续操作权限已变化的目标。HTTP客户端不需要新增删除/成员请求version字段，checked version不来自请求体。原修改客户端版本也继续生效。

审计actor由可信HTTP身份端提供，经Controller独立参数传给业务，只用作元数据；不作为Service自行查权限的依据，不让客户端提交checked/administrator布尔值绕过授权。入口结果每次finally清理/恢复。

## 非HTTP范围

本次只记录职责，不实现定时任务身份、通用执行网关或其它非HTTP鉴权框架。非HTTP调用是否鉴权、基于何种数据，由具体实现决定；需要时在对应调用入口执行，不能默认借用HTTP会话或业务Service的权限兜底。

## 验收

真实HTTP功能/目标策略越权拒绝，直接业务Service无SecurityContext仍可执行业务约束，目标变化409，审计元数据可信，业务事务/并发/回滚保持，跨请求及异常上下文无泄漏。现有HTTP路径与JSON保持，无数据库迁移或前端改动。

规范见[后端入口边界](../standards/backend.md#入口授权与业务服务边界)。
