# 入口事实与访问策略拆分复查

> 历史验证记录：其中操作策略/封闭事实注册部分现已由 [ADR-0030](../adr/0030-unified-permission-resource-data.md) 替代，不作为恢复旧实现的规范。

日期：2026-12-08。

## 实现范围

- 移除跨业务 ManagementEntryFactsResolver 和 ManagementEntryPolicyEvaluator。
- system 按角色、菜单、数据范围分别提供事实适配器；access 对应提供类型明确的访问策略。
- EntryPolicyDispatcher 通过 supportedPolicies 建立不可变映射，启动时拒绝空声明、重复注册、认领 NONE 和缺失任何非 NONE 声明；运行时拒绝空事实及类型不匹配。
- EntryRequestArguments 读取明确的 PathVariable 名称及唯一 VO 声明类型；不使用固定实参下标或反射请求字段，不根据路径或方法名猜测权限。
- 功能权限优先、可信元数据隔离、finally 嵌套恢复、目标版本前置条件、委派限制、管理员与身份源限制保留。业务 Service、事务、并发控制与数据库结构未改变。

设计：[事实适配与策略注册](../design/access-services.md#统一功能权限与数据权限)；规范：[入口扩展要求](../standards/backend.md#requirespermission-的目标参数与数据范围)。

## 复查与修复

首次完整回归发现独立菜单装配缺少角色事实适配器。三个解析器原注册于角色管理配置，严格注册检查因此拒绝启动。修复为独立 SystemEntryFactsConfiguration，由角色和菜单配置共同引入；该配置没有业务服务或仓储依赖，Spring 合并重复引入。没有关闭注册检查或修改原菜单测试配置绕过问题。

## 验证证据

| 检查 | 结果 |
|---|---|
| 定向 EntryPolicyDispatchTest / PermissionInterceptionTest | 通过；新分发测试 11 项，原入口代理测试 11 项 |
| 新分发边界 | 角色、菜单、范围参数换位；缺失/歧义/数量或类型不符；重复解析/执行注册、缺失注册、NONE/空声明；实际 Spring 启动拒绝、空/错误事实在目标查询前拒绝 |
| 原拦截行为 | 实时撤权、接口注解、缺失授权能力拒绝、事实类型不匹配、嵌套异常恢复及入口结束清理继续通过 |
| 独立菜单管理 | 原 17 项 PG 测试通过，包含无数据源能力目录与独立菜单装配 |
| 最终完整 clean verify | 通过，164 项测试，0 失败、0 错误、0 跳过 |
| 真实登录/管理联调 | 最新 Jar、真实 Keycloak、独立 Nginx、临时 PG；登录、角色 CRUD/授权/成员、CSRF/版本/内置保护、菜单 CRUD/停用父级导航、刷新、退出通过；重启后再次登录及初始化状态验证通过 |
| 架构与源代码检查 | check-boundaries.py、未使用导入、Spring Java Format、git diff --check 通过；防止恢复聚合解析/执行器、固定位置取参及角色业务装配耦合 |
| 数据库与契约 | check-migrations.py 通过，18 个版本唯一；本次未改 SQL、HTTP URL、JSON 或生成客户端 |

真实联调仅使用自有临时后端、数据库和 Nginx，结束后清理；未修改真实业务库或 Keycloak 配置。未改前端，无需重建前端资源。当前工作区此前改动保留，本次未提交代码；运行中后端需重启或使用新构建产物。
