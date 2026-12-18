CREATE TABLE sys_role_group (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    role_id varchar(50) NOT NULL REFERENCES sys_role(id) ON DELETE CASCADE,
    issuer varchar(512) NOT NULL,
    group_id varchar(255) NOT NULL,
    group_path text NOT NULL,
    UNIQUE (issuer, group_id, role_id)
);
CREATE INDEX idx_role_group_role ON sys_role_group(role_id);

COMMENT ON TABLE sys_role_group IS '业务角色与可信身份平台直属群组的映射';
COMMENT ON COLUMN sys_role_group.id IS '映射主键';
COMMENT ON COLUMN sys_role_group.creator_id IS '创建者标识';
COMMENT ON COLUMN sys_role_group.creator IS '创建者名称';
COMMENT ON COLUMN sys_role_group.create_time IS '创建时间';
COMMENT ON COLUMN sys_role_group.role_id IS '本枢业务角色标识';
COMMENT ON COLUMN sys_role_group.issuer IS '可信身份签发者';
COMMENT ON COLUMN sys_role_group.group_id IS '直属群组稳定标识';
COMMENT ON COLUMN sys_role_group.group_path IS '绑定时群组路径，仅供目录不可用时展示';
