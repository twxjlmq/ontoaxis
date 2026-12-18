CREATE TABLE sys_role_data_scope (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    role_id varchar(50) NOT NULL UNIQUE REFERENCES sys_role(id) ON DELETE CASCADE,
    issuer varchar(512) NOT NULL,
    mode varchar(32) NOT NULL CHECK (mode IN ('SELF','DEPARTMENT','DEPARTMENT_AND_DESCENDANTS','ALL','CUSTOM')),
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0)
);
COMMENT ON TABLE sys_role_data_scope IS '角色数据范围定义，不授予功能权限；未配置时个人可见';
COMMENT ON COLUMN sys_role_data_scope.id IS '数据范围定义UUID格式字符串主键';
COMMENT ON COLUMN sys_role_data_scope.role_id IS '所属角色，角色删除时级联移除范围';
COMMENT ON COLUMN sys_role_data_scope.issuer IS '数据范围绑定的可信身份平台签发者';
COMMENT ON COLUMN sys_role_data_scope.mode IS '个人、部门、部门及下级、全部或自定义数据可见范围';
COMMENT ON COLUMN sys_role_data_scope.version IS '独立并发版本，防止范围整体保存时覆盖他人修改';

COMMENT ON COLUMN sys_role_data_scope.create_time IS '创建时间';

COMMENT ON COLUMN sys_role_data_scope.creator IS '创建人';

COMMENT ON COLUMN sys_role_data_scope.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_role_data_scope.updater IS '更新人';

COMMENT ON COLUMN sys_role_data_scope.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_role_data_scope.update_time IS '更新时间';
