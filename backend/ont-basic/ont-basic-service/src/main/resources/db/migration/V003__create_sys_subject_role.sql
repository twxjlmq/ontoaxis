CREATE TABLE sys_subject_role (
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    role_id varchar(50) NOT NULL REFERENCES sys_role(id),
    creator_id varchar(50),
    creator varchar(255),
    granted_at timestamp with time zone NOT NULL,
    PRIMARY KEY (issuer, subject, role_id)
);

COMMENT ON TABLE sys_subject_role IS '外部可信身份与本枢业务角色的关联，不复制身份平台用户账号';

COMMENT ON COLUMN sys_subject_role.issuer IS '已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份';

COMMENT ON COLUMN sys_subject_role.subject IS '身份源内不可变主体标识 sub，不使用可修改的用户名';

COMMENT ON COLUMN sys_subject_role.role_id IS '关联的本枢业务角色UUID格式字符串主键';

COMMENT ON COLUMN sys_subject_role.granted_at IS '角色关联建立时间，存储带时区时间点';
COMMENT ON COLUMN sys_subject_role.creator_id IS '授予角色的操作人标识，系统初始化授权可为空';
COMMENT ON COLUMN sys_subject_role.creator IS '授予角色的操作人，系统初始化授权可为空';
