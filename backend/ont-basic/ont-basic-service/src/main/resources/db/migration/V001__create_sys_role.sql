CREATE TABLE sys_role (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    code varchar(64) NOT NULL UNIQUE,
    name varchar(128) NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    builtin boolean NOT NULL DEFAULT false,
    version bigint NOT NULL DEFAULT 0
);

COMMENT ON TABLE sys_role IS '本枢业务角色定义，系统管理员与普通角色共用此表';

COMMENT ON COLUMN sys_role.code IS '稳定角色编码，system_admin 为预置系统管理员角色';

COMMENT ON COLUMN sys_role.name IS '角色中文显示名称';

COMMENT ON COLUMN sys_role.enabled IS '角色是否启用，停用后角色及其权限不参与有效授权判定';

COMMENT ON COLUMN sys_role.builtin IS '是否为系统预置角色，不代表自动拥有全部权限';

COMMENT ON COLUMN sys_role.version IS '角色属性编辑和整批权限替换的乐观并发版本，成员增量变更不推进';

COMMENT ON COLUMN sys_role.id IS '独立角色唯一标识，业务编码变更不改变关联';

COMMENT ON COLUMN sys_role.create_time IS '创建时间';

COMMENT ON COLUMN sys_role.creator IS '创建人';

COMMENT ON COLUMN sys_role.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_role.updater IS '更新人';

COMMENT ON COLUMN sys_role.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_role.update_time IS '更新时间';
