# 统一管理操作审计

[详细设计索引](README.md) · [访问管理持久化](access-persistence.md) · [ADR-0018](../adr/0018-unified-operation-audit.md)

## 解决的问题与范围

角色、菜单、字典和系统参数等普通管理操作共用public.ont_operation_audit。每增加一个业务表，无需再新增一张结构类似的审计表。当前已接入角色、权限及成员变更、首次管理员授权和菜单增删改；字典与参数尚未实现，后续复用此能力。

对象动作执行、数据管道运行等具有独立生命周期的业务事实仍由所属模块保存；Keycloak保留身份平台认证和账户管理事件。统一管理审计不能代替这些记录，也不是用户登录日志。

## 职责与依赖

- platform定义OperationAuditEvent与OperationAuditService公共契约，不依赖业务模块。
- system提供DefaultOperationAuditService、OperationAuditRepository和jOOQ实现，拥有审计表及生成类型。
- access的RoleAuditService通过本模块仓储读取当前角色/权限并生成白名单快照，只调用platform接口；菜单服务通过同一接口提交菜单事件。业务模块不直接查询或写入system审计表。
- 独立OperationAuditConfiguration只依赖数据库与框架，不依赖角色或菜单服务，避免循环装配。独立只读配置可缺省审计提供者，实际写操作必须失败关闭，不得静默丢弃审计。

## 统一字段

| 字段 | 含义 |
|---|---|
| id | 审计事件UUID，与资源ID独立 |
| resource_type、resource_id | 稳定资源类型与目标ID，例如ROLE及角色ID、MENU及菜单ID |
| operation | 模块声明的操作编码，不能直接使用Controller方法名作为权限或审计编码 |
| actor_issuer、actor_subject | 经过认证的操作者稳定身份，不使用用户名作为关联主键 |
| target_issuer、target_subject | 成员分配等操作涉及的目标身份，两者同时存在或同时为空 |
| summary | 不含秘密信息的有限摘要 |
| resource_version | 资源版本快照，可为空；不是写审计时的客户端版本条件 |
| previous_state、resulting_state | 可为空的JSONB根对象，保留经过筛选的业务字段 |
| occurred_at | UTC时间点，界面按用户时区展示 |

不设置指向资源或身份表的外键，防止资源删除或身份映射缺失导致历史丢失。资源查询使用resource_type、resource_id、occurred_at索引；操作者查询使用issuer、subject、occurred_at索引。普通业务入口不提供审计修改或删除功能。

## 当前事件与快照

角色事件resource_type固定为ROLE，覆盖ROLE_CREATED、ROLE_UPDATED、ROLE_DELETED、ROLE_PERMISSIONS_GRANTED、ROLE_PERMISSIONS_REVOKED、ROLE_PERMISSIONS_CHANGED、ROLE_PERMISSIONS_UPDATED、ROLE_MEMBER_ASSIGNED、ROLE_MEMBER_REVOKED及首次ROLE_ASSIGNED。资源ID是角色ID。白名单包含roleId、code、name、enabled、builtin、version、permissionCodes。删除记录previous_state，其他操作记录resulting_state；未采集的状态为空，不宣称已有全部前后差异或历史恢复能力。

首次ROLE_ASSIGNED只写一条统一审计，操作者和目标均为完成初始化的可信身份；不再额外写首次授权专用审计。

菜单事件resource_type为MENU，operation为CREATE、UPDATE、DELETE；保存对应菜单字段的前后状态，包括允许为空的parentId、entryCode。菜单操作与角色授权操作分别记录，不为一次菜单变更额外写一条角色审计。

后续字典可使用DICTIONARY资源类型、字典ID及新增/修改/删除编码，经同一接口记录。业务字段由所属模块显式选择，不传完整HTTP请求、身份claims、密码、token或secret。

## 事务、容量与错误

recordOperation是完整审计持久化用例，使用@Transactional默认REQUIRED；由业务修改用例声明覆盖修改与审计的外层事务，审计自动参与。审计失败回滚业务，禁止REQUIRES_NEW、异步或提交后另写成功审计。审计用例独立调用时按自身原子性建立事务，不通过MANDATORY或手工判断断言上游环境；数据库或提供者缺失时不能降级为空实现。

快照各自按UTF-8序列化后的字节数限制为131072字节，超限返回受控错误并回滚，不静默截断。JSON必须为根对象，保留null属性；调用方仅提供白名单字段。资源类型和操作编码采用大写字母、数字与下划线，长度最多64；资源ID最多255、摘要最多512，稳定身份字段有长度与控制字符校验。

无实际变更的幂等增量命令不写重复成功审计。失败或拒绝事件若需持久保存，必须设计独立事务及安全策略，不能冒充本次成功审计。

## 建表与当前限制

统一表在system的V009__create_ont_operation_audit.sql定义，表及字段保留中文COMMENT。原有三张独立审计表定义已移除，现按一表一文件组织，符合首次发布前开发阶段直接整理初始DDL的约定。jOOQ由system生成，显式指定两列JSONB类型以避免DDL元数据类型差异。

不提供兼容旧结构的迁移、自动重建开发库或Flyway repair；已执行旧脚本的开发数据库需按开发环境重建约定处理。此次实现未操作用户原有数据库。当前不含审计检索页面、历史恢复、失败安全审计或防数据库管理员篡改设施。

建表及初始化脚本编号以[数据库脚本组织](database-scripts.md)为准；角色写服务分工见[访问管理服务职责](access-services.md)。
