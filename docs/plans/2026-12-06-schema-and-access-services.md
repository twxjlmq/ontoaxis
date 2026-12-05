# 建表脚本与访问管理职责拆分实施计划

**目标：** 初始结构一表一文件；删除万能AccessManagementService，将现有行为迁移到明确业务服务，不改变HTTP契约。

**架构：** 角色定义、角色权限、角色成员分别采用Service接口与Default实现；实时鉴权实现AuthorizationService；身份目录实现IdentityObservationService；可信OIDC主体解析、权限目录同步和角色委派规则各自独立。RoleService保留登录准入/可信初始化职责。复用RoleAuditService保存审计与提交后日志，不复制SQL或另建门面。

**约束：** public Schema、ont_前缀、JDK25/PG18/jOOQ、Spring格式；作者乌草坡及@since 0.1.0-SNAPSHOT；独立config包；不改已发布接口或前端；不自动清空现有库、不提交代码；新服务保持原写锁顺序、CAS、幂等、最后管理员保护及同事务审计。

## SQL映射（全局唯一版本）

V001 create_ont_role；V002 create_ont_permission；V003 create_ont_subject_role；V004 create_ont_role_permission；V005 create_ont_identity；V006 create_ont_initialization_state；V007 create_ont_menu；V008 create_ont_menu_write_lock；V009 create_ont_operation_audit；V010 initialize_access_data；V011 initialize_system_data。所有字段、约束、索引、中文COMMENT随表；内置数据单独初始化。各模块jOOQ仍只解析本模块脚本，运行时Flyway汇总排序。

## 服务边界

- RoleManagementService/DefaultRoleManagementService：findRoles/createRole/updateRole/deleteRole，使用RoleRepository、SubjectRoleRepository、RolePermissionRepository及通用鉴权/委派/审计。
- RolePermissionService/DefaultRolePermissionService：目录读取、目标角色权限读取、grant/revoke/change/replace；仅显式replace需要客户端版本。
- RoleMemberService/DefaultRoleMemberService：成员查询、assignRoleMember/revokeRoleMember，保护最后管理员且不推进角色版本。
- DefaultAuthorizationService：当前有效权限、读鉴权、已有事务下加锁再鉴权。
- OidcIdentityProvider：当前可信会话身份及配置issuer匹配，不保存账号。
- IdentityDirectoryService：已验证身份映射登记及受保护分页检索，不管理Keycloak用户。
- PermissionCatalogService：代码声明目录与启动同步；DefaultAuthorizationService使用此目录过滤实时权限。
- RoleDelegationPolicy：权限列表形状、代码注册及委派范围校验；不同调用方共享同一规则。
- RoleAuditService：仍组装白名单统一事件；接收可信actor与已有快照，在审计保存后注册提交日志。业务服务直接取目标快照，不重新聚合成万能服务。

## 执行与验收

- [x] 拆分9张表与2个数据脚本；新增一表一脚本及唯一版本静态检查、真实PG中文元数据检查，clean verify验证空库、外键顺序和jOOQ重建。
- [x] 将已有真实PG测试改为直接调用对应服务接口；保留原鉴权、并发增量、CAS、审计失败回滚、成员幂等及初始化场景，明确旧服务不再存在。
- [x] 实现上述服务及配置，控制器直接调用对应服务，移除旧聚合类；补充新服务直接调用鉴权回归。
- [x] 更新详细设计、规范与ADR，执行格式化、后端clean verify、边界/部署检查、真实Keycloak管理回归，记录逐项复查。

交付证据见[复查记录](../reviews/2026-12-06-schema-and-access-services-review.md)。
