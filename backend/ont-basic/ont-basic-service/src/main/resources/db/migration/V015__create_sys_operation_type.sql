CREATE TABLE sys_operation_type (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
 id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
 code varchar(64) NOT NULL UNIQUE,
 name varchar(80) NOT NULL,
 description varchar(500) NOT NULL DEFAULT '',
 builtin boolean NOT NULL DEFAULT false,
 enabled boolean NOT NULL DEFAULT true,
 sort_order integer NOT NULL DEFAULT 0,
 version integer NOT NULL DEFAULT 0 CHECK (version >= 0)
);

COMMENT ON TABLE sys_operation_type IS '统一操作类型语义目录，停用仅阻止新增菜单引用';

COMMENT ON COLUMN sys_operation_type.id IS '操作类型稳定标识';

COMMENT ON COLUMN sys_operation_type.code IS '不可变稳定语义编码';

COMMENT ON COLUMN sys_operation_type.name IS '操作类型展示名称';

COMMENT ON COLUMN sys_operation_type.description IS '操作语义说明';

COMMENT ON COLUMN sys_operation_type.builtin IS '是否系统内置，内置不可删除';

COMMENT ON COLUMN sys_operation_type.enabled IS '是否允许新增引用，停用不改变已有绑定';

COMMENT ON COLUMN sys_operation_type.sort_order IS '稳定列表排序值';

COMMENT ON COLUMN sys_operation_type.version IS '乐观锁版本';

COMMENT ON COLUMN sys_operation_type.create_time IS '创建时间';

COMMENT ON COLUMN sys_operation_type.creator IS '创建人';

COMMENT ON COLUMN sys_operation_type.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_operation_type.updater IS '更新人';

COMMENT ON COLUMN sys_operation_type.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_operation_type.update_time IS '更新时间';
