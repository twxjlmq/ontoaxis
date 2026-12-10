CREATE TABLE sys_role_permission (
    role_id varchar(50) NOT NULL REFERENCES sys_role(id),
    permission_id varchar(50) NOT NULL REFERENCES sys_permission(id),
    PRIMARY KEY (role_id, permission_id)
);

COMMENT ON TABLE sys_role_permission IS '业务角色与功能权限的多对多关联';

COMMENT ON COLUMN sys_role_permission.role_id IS '被授权的业务角色UUID格式字符串主键';

COMMENT ON COLUMN sys_role_permission.permission_id IS '授予角色的功能权限UUID格式字符串主键';
