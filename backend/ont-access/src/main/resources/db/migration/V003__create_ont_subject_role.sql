CREATE TABLE public.ont_subject_role (
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    role_id uuid NOT NULL REFERENCES public.ont_role(id),
    granted_at timestamp with time zone NOT NULL,
    PRIMARY KEY (issuer, subject, role_id)
);

COMMENT ON TABLE public.ont_subject_role IS '外部可信身份与本枢业务角色的关联，不复制身份平台用户账号';

COMMENT ON COLUMN public.ont_subject_role.issuer IS '已验证的 OIDC 身份签发者，与 subject 共同确定稳定身份';

COMMENT ON COLUMN public.ont_subject_role.subject IS '身份源内不可变主体标识 sub，不使用可修改的用户名';

COMMENT ON COLUMN public.ont_subject_role.role_id IS '关联的本枢业务角色UUID主键';

COMMENT ON COLUMN public.ont_subject_role.granted_at IS '角色关联建立时间，存储带时区时间点';
