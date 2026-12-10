INSERT INTO sys_role (code, name, builtin) VALUES ('system_admin', '系统管理员', true);

INSERT INTO sys_permission (code, name) VALUES ('system:authorization:manage', '管理系统角色授权');

INSERT INTO sys_role_permission (role_id, permission_id)
SELECT r.id,p.id FROM sys_role r CROSS JOIN sys_permission p WHERE r.code='system_admin' AND p.code='system:authorization:manage';
