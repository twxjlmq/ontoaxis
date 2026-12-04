ALTER TABLE public.access_role ADD COLUMN version bigint NOT NULL DEFAULT 0;
COMMENT ON COLUMN public.access_role.version IS '角色、权限及成员管理的乐观并发版本';
CREATE TABLE public.access_identity (
 issuer varchar(512) NOT NULL,
 subject varchar(255) NOT NULL,
 username varchar(255) NOT NULL DEFAULT '',
 PRIMARY KEY (issuer, subject)
);
COMMENT ON TABLE public.access_identity IS '可信登录验证后的最小身份目录，不保存密码或令牌';
COMMENT ON COLUMN public.access_identity.issuer IS '经过验证的可信身份签发者';
COMMENT ON COLUMN public.access_identity.subject IS '身份源内稳定主体标识，与签发者组合唯一';
COMMENT ON COLUMN public.access_identity.username IS '最近验证的显示用户名，缺失时为空字符串';
CREATE TABLE public.access_management_audit (
 id uuid PRIMARY KEY,
 actor_issuer varchar(512) NOT NULL,
 actor_subject varchar(255) NOT NULL,
 operation varchar(64) NOT NULL,
 role_code varchar(64) NOT NULL,
 target_issuer varchar(512),
 target_subject varchar(255),
 version bigint NOT NULL,
 permission_codes text NOT NULL,
 occurred_at timestamp with time zone NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE public.access_management_audit IS '角色管理成功审计，与业务写入保持同一事务并保留历史目标';
COMMENT ON COLUMN public.access_management_audit.id IS '应用生成的唯一审计事件编号';
COMMENT ON COLUMN public.access_management_audit.actor_issuer IS '操作者可信身份签发者';
COMMENT ON COLUMN public.access_management_audit.actor_subject IS '操作者稳定主体标识';
COMMENT ON COLUMN public.access_management_audit.operation IS '角色、权限或成员的稳定管理操作编码';
COMMENT ON COLUMN public.access_management_audit.role_code IS '目标角色稳定编码快照，删除后保留';
COMMENT ON COLUMN public.access_management_audit.target_issuer IS '成员操作的目标身份签发者，非成员操作为空';
COMMENT ON COLUMN public.access_management_audit.target_subject IS '成员操作的目标稳定主体，非成员操作为空';
COMMENT ON COLUMN public.access_management_audit.version IS '操作成功后的角色版本，删除时为删除前版本';
COMMENT ON COLUMN public.access_management_audit.occurred_at IS '审计提交事务内的带时区发生时间';

COMMENT ON COLUMN public.access_management_audit.permission_codes IS '操作提交时的角色权限编码集合快照，以逗号分隔';
