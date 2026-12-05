# 统一普通管理操作审计实施计划

用户确认：角色、菜单、字典及系统参数等普通管理操作共用ont_operation_audit，不按业务表各建审计表。当前开发阶段直接修改初始DDL，无兼容升级、无真实数据库重建。

## 依赖与契约
platform仅定义 io.ontoaxis.platform.audit.OperationAuditService.recordOperation(OperationAuditEvent event)；system实现通用服务及Repository并拥有审计表。access只依赖platform接口，经业务适配RoleAuditService生成角色审计快照，不再持有审计表/SQL。避免access→system依赖及跨模块查表。
OperationAuditEvent record按此顺序：String resourceType,String resourceId,String operation,AuthenticatedIdentity actor,String summary,Map<String,Object> previousState,Map<String,Object> resultingState,AuthenticatedIdentity targetIdentity,Long resourceVersion。
快照可null，Map可含null值，生产者只提供经过筛选的业务字段，不传密码/token/完整请求。接口同步写入调用方已有Spring事务，MANDATORY；禁止REQUIRES_NEW或异步/提交后写入，审计失败回滚业务。缺provider或缺DB失败关闭，禁止noop。

## 存储
system新增V005__operation_audit.sql，表public.ont_operation_audit：id UUID PK；resource_type varchar64、resource_id varchar255、operation varchar64；actor_issuer varchar512、actor_subject varchar255；target_issuer varchar512 nullable、target_subject varchar255 nullable（同时为空或同时存在）；summary varchar512；resource_version bigint nullable；previous_state/resulting_state JSONB nullable；occurred_at timestamptz NOT NULL。JSON快照根对象、按UTF8每份上限131072字节，超限拒绝不得静默截断。索引按resource_type/resource_id/occurred_at、actor_issuer/actor_subject/occurred_at；无业务外键以保留删除历史；全部表列中文COMMENT。
移除V001内ont_security_audit_event、V003内ont_role_change_audit、V004内ont_menu_audit_event（CREATE及COMMENT），各jOOQ包括仅自己表，审计统一由system生成。

## 业务事件
resourceType ROLE：保留ROLE_CREATED/UPDATED/DELETED、ROLE_PERMISSIONS_GRANTED/REVOKED/CHANGED/UPDATED、ROLE_MEMBER_ASSIGNED/REVOKED、首次ROLE_ASSIGNED。resourceId=角色ID；actor/target稳定identity；snapshot含roleId/code/name/enabled/builtin/version/permissionCodes等白名单字段。删除用previousState，其余用resultingState；未采集的before不能伪造。
resourceType MENU：保留CREATE/UPDATE/DELETE，resourceId=menu.id；before/after以JSON对象记录9个菜单字段（允许parentId/entryCode为null）。MenuRepository去掉audit方法，DefaultMenuService调用platform公共审计Service，内部从可信OidcUser取得actor。
菜单操作只写MENU一条，角色操作只写ROLE一条；首次授权并入通用表，不再额外写旧security表。无重复增量变更不写审计。

## 配置
system OperationAuditConfiguration独立只依赖Optional DSLContext和框架，不依赖MenuService/AuthorizationService，防Bean循环。无DB保留Bean但写入受控失败。
access RoleAuditService可Optional<OperationAuditService>由config注入，独立属性/只读测试无provider仍可启动，实际写审计缺provider必须失败。真实PG测试fixture须import OperationAuditConfiguration。

## 任务
- [x] platform公共契约与输入验证（root）；文档、初始化测试及真实闭环（root）。
- [x] system统一表/服务/仓储、菜单接入及MenuManagementTest（system代理）。
- [x] access角色/首次授权适配、移除旧仓储/DDL、AccessManagementTest与AuthorizationDeltaTest（access代理）。
- [x] 新OperationAuditIntegrationTest真实PG跨资源/事务/容量测试（独立测试代理）。
- [x] clean verify、前端已有界面回归、生成/边界及真实Keycloak验证，复查交付。

验证结果见[交付复查](../reviews/2026-12-05-unified-operation-audit-review.md)。
