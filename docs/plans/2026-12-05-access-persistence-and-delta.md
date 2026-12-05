# 授权增量接口、仓储职责与String ID实施计划

用户确认：授权新增撤销分开；仓储按明确持久化职责拆分；公开ID参数String，数据库仍uuid。保留当前所有未提交改动，不做兼容迁移。

## HTTP契约
- 所有角色路径roleId为String，形状仍UUID；Role.id为String。数据库UUID转换只在jOOQ实现内部，非法ID受控400。
- GET /api/access/roles/{roleId}/permissions 仍返回string[]。
- POST .../permissions/grant {permissionCodes:string[]}：增量新增。
- POST .../permissions/revoke {permissionCodes:string[]}：增量撤销。
- POST .../permissions/change {grantedPermissionCodes:string[],revokedPermissionCodes:string[]}：一次事务原子应用页面差量，无客户端version；两集合不得重叠。返回Role。
- POST .../permissions/replace {permissionCodes:string[],version:number}：显式完整替换（可供确需全量覆盖的调用），保留版本校验；移除旧语义含糊的POST .../permissions。
- 前端勾选页保存读取时的initialCodes，与当前selected计算增加和撤销，调用change；未变化不发写请求。
- 权限集合真实变化均递增角色version，防止旧replace覆盖增量结果；增量请求本身不要求version。成员增量继续不推进角色版本。属性编辑继续version。
- grant/revoke/change幂等：无实际变化不推进版本、不新增成功审计。短事务统一授权锁、委派范围、内置角色保护仍执行。

## 持久化职责
移除AccessManagementRepository/JooqAccessManagementRepository，不以新代理壳保留万能仓储。RoleRepository只负责角色表CRUD与code/ID查找，复用现有类型；PermissionRepository只管理权限定义；SubjectRoleRepository负责身份角色关联；RolePermissionRepository负责角色权限关联与按关联查询有效权限；IdentityMappingRepository管理最小身份引用；AuthorizationAuditRepository保存两类授权/管理成功审计。必要的跨表只读join属于拥有模块内明确查询职责，不机械为每个查询造类。
统一事务锁由专门JooqAuthorizationWriteLock（非万能Repository）承担；最小构造器注入，Service编排事务和鉴权，公开接口及手写DTO ID使用String。
bootstrap DefaultRoleService统一调用相同的角色、关联和审计仓储，不保留另一套重复持久化实现；AccessConfiguration独立无数据源测试仍可启动。

## 术语
最小身份映射=issuer+sub稳定引用及最近验证用户名，不存密码、token，不创建本地账号体系。
授权/管理审计=谁在何时对哪个角色/成员执行何种操作以及结果快照，包括权限历史、成员历史和角色CRUD历史；不是只有授权列表，也不是SLF4J调试日志。当前仅成功审计与业务同事务，失败安全事件另行建设，不宣称已有审计查询页面。

## 任务与证据
- [x] 仓储拆分及String边界，配置/Service/Bootstrap/相关PG测试。
- [x] 增量授权后端接口与并发/幂等/审计回滚测试。
- [x] OpenAPI/前端差量提交、模拟与真实E2E。
- [x] 文档定义、全量clean verify、构建、边界/生成/真实Keycloak闭环。
