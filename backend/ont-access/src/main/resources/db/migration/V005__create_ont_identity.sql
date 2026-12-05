CREATE TABLE public.ont_identity (
 issuer varchar(512) NOT NULL,
 subject varchar(255) NOT NULL,
 username varchar(255) NOT NULL DEFAULT '',
 PRIMARY KEY (issuer, subject)
);

COMMENT ON TABLE public.ont_identity IS '可信登录验证后的最小身份目录，不保存密码或令牌';

COMMENT ON COLUMN public.ont_identity.issuer IS '经过验证的可信身份签发者';

COMMENT ON COLUMN public.ont_identity.subject IS '身份源内稳定主体标识，与签发者组合唯一';

COMMENT ON COLUMN public.ont_identity.username IS '最近验证的显示用户名，缺失时为空字符串';
