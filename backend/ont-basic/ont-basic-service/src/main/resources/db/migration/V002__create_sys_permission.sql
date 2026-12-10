CREATE TABLE sys_permission (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    code varchar(128) NOT NULL UNIQUE,
    name varchar(128) NOT NULL,
    enabled boolean NOT NULL DEFAULT true
);

COMMENT ON TABLE sys_permission IS '本枢功能权限定义，不替代对象、字段、动作和数据范围校验';

COMMENT ON COLUMN sys_permission.code IS '稳定功能权限编码，如 system:authorization:manage';

COMMENT ON COLUMN sys_permission.name IS '权限中文显示名称';

COMMENT ON COLUMN sys_permission.enabled IS '权限是否启用，停用后关联角色不再提供该权限';

COMMENT ON COLUMN sys_permission.id IS '独立权限唯一标识，关联通过此标识引用';

COMMENT ON COLUMN sys_permission.create_time IS '创建时间';

COMMENT ON COLUMN sys_permission.creator IS '创建人';

COMMENT ON COLUMN sys_permission.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_permission.updater IS '更新人';

COMMENT ON COLUMN sys_permission.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_permission.update_time IS '更新时间';
