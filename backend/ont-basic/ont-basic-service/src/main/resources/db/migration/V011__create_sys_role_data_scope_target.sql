CREATE TABLE sys_role_data_scope_target (
    update_time timestamp,
    updater_id varchar(50),
    updater varchar(25),
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    role_id varchar(50) NOT NULL REFERENCES sys_role_data_scope(role_id) ON DELETE CASCADE,
    target_type varchar(16) NOT NULL CHECK (target_type IN ('USER','DEPARTMENT')),
    target_id varchar(255) NOT NULL,
    username varchar(255) NOT NULL DEFAULT '',
    display_name varchar(255) NOT NULL DEFAULT '',
    enabled boolean NOT NULL DEFAULT true,
    parent_id varchar(255),
    path varchar(2048) NOT NULL DEFAULT '',
    has_children boolean NOT NULL DEFAULT false,
    UNIQUE (role_id, target_type, target_id)
);
COMMENT ON TABLE sys_role_data_scope_target IS '角色自定义数据范围目标及配置时展示快照，不是本地用户或部门目录';
COMMENT ON COLUMN sys_role_data_scope_target.id IS '数据范围目标UUID格式字符串主键';
COMMENT ON COLUMN sys_role_data_scope_target.role_id IS '所属角色范围，定义删除时级联移除';
COMMENT ON COLUMN sys_role_data_scope_target.target_type IS '目标为身份平台用户USER或部门群组DEPARTMENT';
COMMENT ON COLUMN sys_role_data_scope_target.target_id IS '身份平台稳定用户主体或群组ID，不使用用户名关联';
COMMENT ON COLUMN sys_role_data_scope_target.username IS '配置时用户名显示快照，仅用户目标使用';
COMMENT ON COLUMN sys_role_data_scope_target.display_name IS '配置时姓名或部门名称快照';
COMMENT ON COLUMN sys_role_data_scope_target.enabled IS '配置时用户启用状态快照，运行时仍核实目录';
COMMENT ON COLUMN sys_role_data_scope_target.parent_id IS '配置时部门父节点ID快照';
COMMENT ON COLUMN sys_role_data_scope_target.path IS '配置时部门完整路径快照，用于显示而非授权匹配';
COMMENT ON COLUMN sys_role_data_scope_target.has_children IS '配置时部门是否存在下级的显示快照';

COMMENT ON COLUMN sys_role_data_scope_target.create_time IS '创建时间';

COMMENT ON COLUMN sys_role_data_scope_target.creator IS '创建人';

COMMENT ON COLUMN sys_role_data_scope_target.creator_id IS '创建人ID';

COMMENT ON COLUMN sys_role_data_scope_target.updater IS '更新人';

COMMENT ON COLUMN sys_role_data_scope_target.updater_id IS '更新人ID';

COMMENT ON COLUMN sys_role_data_scope_target.update_time IS '更新时间';
