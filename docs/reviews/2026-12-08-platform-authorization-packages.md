# 平台授权契约职责与 DTO 分包复查

> 历史验证记录：其中操作策略/封闭事实注册部分现已由 [ADR-0030](../adr/0030-unified-permission-resource-data.md) 替代，不作为恢复旧实现的规范。

日期：2026-12-08。

## 变更范围

- security.authorization 保留 AuthorizationService、AuthorizationDataProvider、AuthorizationTargetDataProvider、NavigationDataProvider 四个核心接口。
- AuthorizationContextInitializer、CheckedEntryContext 进入 security.context；EntryPolicy、DataScopeMode、EntryPolicyFactsResolver 进入 security.policy。
- 授权快照、可信入口结果、目标及输入事实、导航、菜单操作绑定、数据范围统一进入扁平的 platform.dto，统一 DTO 后缀。
- EntrySecurityFactsDTO 与三个允许实现同包，保留 sealed 限制；不引入开放事实类型。
- InternalRoutePathUtils 进入 platform.web。平台 RoleDataScopeDTO 与系统 RoleDataScopeDetailsDTO 区分；已解析的 MenuOperationBindingDTO 与系统写入输入 MenuOperationDTO 区分。
- 同步 access、system、app 及测试的类型引用。原始文件逐一备份在忽略目录，保留此前工作区改动，未提交代码。

规则：[后端分包规范](../standards/backend.md#平台授权契约的分包)；协作位置：[平台契约](../design/access-system-boundary.md#platform-契约位置)。

## 验证证据

| 检查 | 结果 |
|---|---|
| 移动预检 | 20 个类型移动，76 个直接影响文件；无目标覆盖、导入冲突或字符串字面值变化 |
| 完整调用方 test-compile | 通过，全部后端模块重新编译 |
| 完整后端 clean verify | 通过，153 项测试，0 失败、0 错误、0 跳过 |
| 原有行为回归 | 既有登录、HTTP 绑定、JSON 契约、功能及目标授权、上下文清理、数据范围、PG 业务与审计回滚测试通过 |
| check-boundaries.py | 通过；新增平台接口/上下文/策略/DTO 分离及 sealed 事实约束检查；全模块扁平包检查覆盖 39 个类型 |
| check-migrations.py | 通过，18 个版本唯一，本次没有 SQL 修改 |
| 旧路径/引用及导入检查 | 通过；已移动原路径不存在，无旧完整限定类型引用、无未使用导入 |
| 格式与差异 | Spring Java Format 验证及 git diff --check 通过 |

## 边界

本次仅整理类型职责、名称与引用，未改变依赖方向、权限编码、接口路径、JSON 字段、事务锁或会话规则。没有前端或数据库结构变更，未重复浏览器 UI 测试；运行中后端需使用新构建产物或重启，无需重建数据库。非 HTTP 授权继续由具体调用实现根据数据决定，本次未引入相关框架。
