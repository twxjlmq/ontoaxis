# 系统表主键、命名与增量授权调整

用户已确认：角色和权限独立ID；所有业务表ont_前缀；删除仅按ID；修改与整批权限保存校验版本。

## 共享契约
- 表名映射：access_role→ont_role，access_permission→ont_permission，access_subject_role→ont_subject_role，access_role_permission→ont_role_permission，access_identity→ont_identity，access_management_audit→ont_management_audit，access_security_audit_event→ont_security_audit_event；system_initialization_state→ont_initialization_state，system_menu→ont_menu，system_menu_write_lock→ont_menu_write_lock，system_menu_audit_event→ont_menu_audit_event。
- 角色/权限ID为UUID，code保留唯一约束作为代码声明业务编码。关联表外键role_id/permission_id，组合主键；身份仍issuer+sub。
- Role响应增加必填id:string(UUID)。角色管理所有{code}路径参数改{roleId}，路径结构其余不变；JavaService/Repository按UUID查询。bootstrap RoleService保持以稳定code找角色，内部关联使用ID。
- POST /api/access/roles/{roleId}/delete 不需要body/version；前端可发送{}以触发既有CSRF写入调用器。
- POST /api/access/roles/{roleId}/members/assign及revoke只需{issuer,subject}，不传version，不推进角色版本；幂等、真实鉴权和最后管理员保护保留。
- POST /api/access/roles/{roleId}/permissions保留{permissionCodes,version}，其语义是完整替换（含取消授权），不是单条新增。修改角色同样保留version。
- POST /api/system/menus/{id}/delete不传version；菜单编辑仍校验version。
- 从初始DDL直接修改，不做兼容升级、不清空用户实际数据库。jOOQ生成表常量同步ONT_并限定各模块自己表；审计历史快照role_code保留。

## 执行与验证
- [x] Access后端：DDL、jOOQ、角色查询、接口与对应AccessManagementTest。
- [x] System后端：表名、菜单按ID删除与对应MenuManagementTest、SystemInitializationTest原始SQL夹具（按新外键修正）。
- [x] 前端：OpenAPI生成、Role.id定位、删除/成员移除version、编辑授权保留version、模拟及真实E2E同步。
- [x] 根任务：文档规范与源码扫描、全量verify、前端构建、隔离真实登录与管理验收，复查后交付。
