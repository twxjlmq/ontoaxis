CREATE TABLE public.access_role (
    code varchar(64) PRIMARY KEY,
    name varchar(128) NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    builtin boolean NOT NULL DEFAULT false
);
CREATE TABLE public.access_permission (
    code varchar(128) PRIMARY KEY,
    name varchar(128) NOT NULL,
    enabled boolean NOT NULL DEFAULT true
);
CREATE TABLE public.access_subject_role (
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    role_code varchar(64) NOT NULL REFERENCES public.access_role(code),
    granted_at timestamp with time zone NOT NULL,
    PRIMARY KEY (issuer, subject, role_code)
);
CREATE TABLE public.access_role_permission (
    role_code varchar(64) NOT NULL REFERENCES public.access_role(code),
    permission_code varchar(128) NOT NULL REFERENCES public.access_permission(code),
    PRIMARY KEY (role_code, permission_code)
);
CREATE TABLE public.access_security_audit_event (
    id uuid PRIMARY KEY,
    event_type varchar(64) NOT NULL,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    role_code varchar(64) NOT NULL,
    occurred_at timestamp with time zone NOT NULL
);
INSERT INTO public.access_role (code, name, builtin) VALUES ('system_admin', '系统管理员', true);
INSERT INTO public.access_permission (code, name) VALUES ('system:authorization:manage', '管理系统角色授权');
INSERT INTO public.access_role_permission (role_code, permission_code)
VALUES ('system_admin', 'system:authorization:manage');

COMMENT ON TABLE public.access_role IS '本枢业务角色定义，系统管理员与普通角色共用此表';
COMMENT ON COLUMN public.access_role.code IS '稳定角色编码，system_admin 为预置系统管理员角色';
COMMENT ON COLUMN public.access_role.name IS '角色中文显示名称';
COMMENT ON COLUMN public.access_role.enabled IS '角色是否启用，停用后角色及其权限不参与有效授权判定';
COMMENT ON COLUMN public.access_role.builtin IS '是否为系统预置角色，不代表自动拥有全部权限';

COMMENT ON TABLE public.access_permission IS '本枢功能权限定义，不替代对象、字段、动作和数据范围校验';
COMMENT ON COLUMN public.access_permission.code IS '稳定功能权限编码，如 system:authorization:manage';
COMMENT ON COLUMN public.access_permission.name IS '权限中文显示名称';
COMMENT ON COLUMN public.access_permission.enabled IS '权限是否启用，停用后关联角色不再提供该权限';

COMMENT ON TABLE public.access_subject_role IS '外部可信身份与本枢业务角色的关联，不复制身份平台用户账号';
COMMENT ON COLUMN public.access_subject_role.issuer IS '已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份';
COMMENT ON COLUMN public.access_subject_role.subject IS '身份源内不可变主体标识 sub，不使用可修改的用户名';
COMMENT ON COLUMN public.access_subject_role.role_code IS '关联的本枢业务角色编码';
COMMENT ON COLUMN public.access_subject_role.granted_at IS '角色关联建立时间，存储带时区时间点';

COMMENT ON TABLE public.access_role_permission IS '业务角色与功能权限的多对多关联';
COMMENT ON COLUMN public.access_role_permission.role_code IS '被授权的业务角色编码';
COMMENT ON COLUMN public.access_role_permission.permission_code IS '授予角色的功能权限编码';

COMMENT ON TABLE public.access_security_audit_event IS '角色授权安全审计，保留历史角色编码以便追溯';
COMMENT ON COLUMN public.access_security_audit_event.id IS '审计事件唯一标识，由应用生成 UUID';
COMMENT ON COLUMN public.access_security_audit_event.event_type IS '稳定事件类型编码，ROLE_ASSIGNED 表示新增角色关联';
COMMENT ON COLUMN public.access_security_audit_event.issuer IS '被授权身份的可信 OIDC 签发者';
COMMENT ON COLUMN public.access_security_audit_event.subject IS '被授权身份的稳定主体标识 sub';
COMMENT ON COLUMN public.access_security_audit_event.role_code IS '本次授权涉及的角色编码快照，不因角色删除而清除审计';
COMMENT ON COLUMN public.access_security_audit_event.occurred_at IS '审计事件发生时间，与角色关联在同一事务中写入';
