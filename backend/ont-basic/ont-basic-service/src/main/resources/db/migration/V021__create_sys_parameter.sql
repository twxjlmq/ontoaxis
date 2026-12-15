CREATE TABLE sys_parameter (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    creator_id varchar(50),
    creator varchar(25),
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    code varchar(64) NOT NULL UNIQUE,
    configured_value integer,
    version integer NOT NULL DEFAULT 0 CHECK (version >= 0)
);

COMMENT ON TABLE sys_parameter IS '已声明的非敏感系统参数';
COMMENT ON COLUMN sys_parameter.id IS '稳定记录标识';
COMMENT ON COLUMN sys_parameter.create_time IS '创建时间';
COMMENT ON COLUMN sys_parameter.creator_id IS '创建人标识';
COMMENT ON COLUMN sys_parameter.creator IS '创建人名称';
COMMENT ON COLUMN sys_parameter.update_time IS '最后修改时间';
COMMENT ON COLUMN sys_parameter.updater_id IS '修改人标识';
COMMENT ON COLUMN sys_parameter.updater IS '修改人名称';
COMMENT ON COLUMN sys_parameter.code IS '参数声明编码';
COMMENT ON COLUMN sys_parameter.configured_value IS '配置整数值，空值使用声明的默认值';
COMMENT ON COLUMN sys_parameter.version IS '参数乐观锁版本';
