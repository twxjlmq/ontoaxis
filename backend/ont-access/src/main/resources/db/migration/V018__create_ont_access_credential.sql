CREATE TABLE ont_access_credential (
    id varchar(50) PRIMARY KEY DEFAULT gen_random_uuid()::text,
    creator_id varchar(50),
    creator varchar(25),
    updater_id varchar(50),
    updater varchar(25),
    update_time timestamp,
    create_time timestamp NOT NULL DEFAULT localtimestamp,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_subject varchar(255) NOT NULL,
    owner_name varchar(255) NOT NULL,
    name varchar(80) NOT NULL,
    scopes varchar(512) NOT NULL,
    digest varchar(64),
    client_id varchar(255),
    role_id varchar(50),
    purpose varchar(300),
    valid_after timestamp with time zone NOT NULL,
    expires_at timestamp with time zone,
    revoked_at timestamp with time zone,
    last_used_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    UNIQUE (digest),
    UNIQUE (issuer, client_id),
    CHECK (scopes <> ''),
    CHECK ((client_id IS NULL AND role_id IS NULL AND purpose IS NULL AND digest IS NOT NULL
        AND expires_at IS NOT NULL AND expires_at > valid_after AND expires_at <= valid_after + interval '720 hours'
        AND owner_subject = subject)
        OR (client_id IS NOT NULL AND role_id IS NOT NULL AND purpose IS NOT NULL
        AND digest IS NULL AND expires_at IS NULL))
);
CREATE INDEX ont_credential_owner_idx ON ont_access_credential(issuer, owner_subject, valid_after DESC);
CREATE UNIQUE INDEX ont_machine_subject_idx ON ont_access_credential(issuer, subject) WHERE client_id IS NOT NULL;

COMMENT ON TABLE ont_access_credential IS '个人令牌验证摘要和机器应用登记信息，机器密钥只由 Keycloak 管理';
COMMENT ON COLUMN ont_access_credential.id IS '凭据记录标识';
COMMENT ON COLUMN ont_access_credential.create_time IS '创建时间';
COMMENT ON COLUMN ont_access_credential.issuer IS '可信签发者';
COMMENT ON COLUMN ont_access_credential.subject IS '个人主体或已验证的服务账号主体';
COMMENT ON COLUMN ont_access_credential.owner_subject IS '个人所有者或应用负责人主体';
COMMENT ON COLUMN ont_access_credential.owner_name IS '登记时的负责人显示名';
COMMENT ON COLUMN ont_access_credential.name IS '凭据或应用名称';
COMMENT ON COLUMN ont_access_credential.scopes IS '允许访问的功能编码，逗号分隔';
COMMENT ON COLUMN ont_access_credential.digest IS '个人令牌的 SHA-256 摘要，机器应用为空';
COMMENT ON COLUMN ont_access_credential.client_id IS 'Keycloak 机密客户端标识，个人令牌为空';
COMMENT ON COLUMN ont_access_credential.role_id IS '普通业务角色稳定标识，个人令牌为空';
COMMENT ON COLUMN ont_access_credential.purpose IS '应用用途，个人令牌为空';
COMMENT ON COLUMN ont_access_credential.valid_after IS '生效时刻，早于此时签发的机器令牌被拒绝';
COMMENT ON COLUMN ont_access_credential.expires_at IS '个人令牌到期时刻，机器 JWT 由签发者限定';
COMMENT ON COLUMN ont_access_credential.revoked_at IS '个人令牌撤销或应用停用时间，生效时为空';
COMMENT ON COLUMN ont_access_credential.last_used_at IS '最后一次通过身份及授权校验的时刻';
COMMENT ON COLUMN ont_access_credential.version IS '管理变更版本';
COMMENT ON COLUMN ont_access_credential.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_access_credential.creator IS '创建人名称';
COMMENT ON COLUMN ont_access_credential.updater_id IS '最近管理操作人标识';
COMMENT ON COLUMN ont_access_credential.updater IS '最近管理操作人名称';
COMMENT ON COLUMN ont_access_credential.update_time IS '最近管理操作时间，不含凭据使用';
