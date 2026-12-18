CREATE TABLE ont_data_source (
    id varchar(50) PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    owner_name varchar(255) NOT NULL,
    name varchar(80) NOT NULL,
    catalog_name varchar(128),
    purpose varchar(300) NOT NULL,
    enabled boolean NOT NULL,
    connector varchar(40),
    source_address varchar(1024),
    encrypted_credentials text,
    connection_parameters jsonb NOT NULL DEFAULT '{}'::jsonb,
    document_id varchar(50) REFERENCES ont_source_file(id),
    remote_auth_type varchar(16) NOT NULL DEFAULT 'NONE',
    remote_auth_ciphertext text,
    feishu_refresh_until timestamptz,
    content_version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    CONSTRAINT ck_source_parameters_object CHECK (jsonb_typeof(connection_parameters) = 'object'),
    CONSTRAINT ck_source_connection CHECK (
        (catalog_name IS NOT NULL AND document_id IS NULL AND (
            (connector IS NULL AND source_address IS NULL AND encrypted_credentials IS NULL)
            OR (connector IS NOT NULL AND connector NOT IN ('document','rest-api','online-document')
                AND source_address IS NOT NULL AND encrypted_credentials IS NOT NULL)))
        OR (catalog_name IS NULL AND connector IS NOT NULL AND encrypted_credentials IS NULL
            AND connection_parameters = '{}'::jsonb AND (
                (connector = 'document' AND document_id IS NOT NULL AND source_address IS NULL)
                OR (connector IN ('rest-api','online-document') AND document_id IS NULL AND source_address IS NOT NULL)))
    ),
    CONSTRAINT ck_remote_source_auth CHECK (
        (remote_auth_type = 'NONE' AND remote_auth_ciphertext IS NULL)
        OR (connector IS NOT NULL AND remote_auth_ciphertext IS NOT NULL AND (
            (connector IN ('rest-api','online-document') AND remote_auth_type IN ('BASIC','BEARER','API_KEY','OAUTH2','CUSTOM'))
            OR (connector = 'online-document' AND remote_auth_type = 'FEISHU')
        ))
    ),
    UNIQUE (issuer, subject, catalog_name)
);
CREATE INDEX ont_data_source_owner ON ont_data_source(issuer,subject,updated_at DESC,id DESC);
CREATE UNIQUE INDEX ont_dynamic_catalog ON ont_data_source(catalog_name) WHERE connector IS NOT NULL;
CREATE INDEX ont_source_document ON ont_data_source(document_id) WHERE document_id IS NOT NULL;
COMMENT ON TABLE ont_data_source IS '数据源登记与连接信息';
COMMENT ON COLUMN ont_data_source.id IS '数据源标识';
COMMENT ON COLUMN ont_data_source.issuer IS '身份源';
COMMENT ON COLUMN ont_data_source.subject IS '负责人主体';
COMMENT ON COLUMN ont_data_source.owner_name IS '负责人名称';
COMMENT ON COLUMN ont_data_source.name IS '数据源名称';
COMMENT ON COLUMN ont_data_source.catalog_name IS 'Trino目录';
COMMENT ON COLUMN ont_data_source.purpose IS '用途';
COMMENT ON COLUMN ont_data_source.enabled IS '是否启用';
COMMENT ON COLUMN ont_data_source.created_at IS '创建时间';
COMMENT ON COLUMN ont_data_source.updated_at IS '更新时间';
COMMENT ON COLUMN ont_data_source.version IS '版本';
COMMENT ON COLUMN ont_data_source.encrypted_credentials IS '与目录和连接目标绑定的加密认证信息';
COMMENT ON COLUMN ont_data_source.connection_parameters IS '按驱动校验的非敏感 JDBC 连接参数';
COMMENT ON COLUMN ont_data_source.document_id IS '本人管理的文档原件，移动或重命名不改变引用';
COMMENT ON COLUMN ont_data_source.source_address IS '不含认证信息的数据库或 HTTPS 地址';
COMMENT ON COLUMN ont_data_source.connector IS '来源类型，空值表示存量静态 Trino 目录';
COMMENT ON COLUMN ont_data_source.remote_auth_type IS '在线文档或接口的授权方式';
COMMENT ON COLUMN ont_data_source.remote_auth_ciphertext IS '绑定数据源身份、类型和目标的授权密文';
COMMENT ON COLUMN ont_data_source.feishu_refresh_until IS '单次飞书刷新令牌的独占截止时间，刷新不改变来源版本';
COMMENT ON COLUMN ont_data_source.content_version IS '内容所属的连接绑定版本，单独改名或启停不会切断历史';
COMMENT ON COLUMN ont_data_source.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_data_source.creator IS '创建人';
COMMENT ON COLUMN ont_data_source.create_time IS '创建时间';
COMMENT ON COLUMN ont_data_source.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_data_source.updater IS '修改人';
COMMENT ON COLUMN ont_data_source.update_time IS '最近修改时间';

-- 目录、文件、数据源相互引用，三张表就绪后再建立最后一条外键。
ALTER TABLE ont_source_folder ADD FOREIGN KEY (document_source_id) REFERENCES ont_data_source(id) ON DELETE SET NULL;
