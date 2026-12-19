CREATE TABLE ont_llm_provider (
    id varchar(50) PRIMARY KEY,
    name varchar(80) NOT NULL,
    preset varchar(64),
    endpoint varchar(1024) NOT NULL,
    encrypted_api_key text,
    models varchar(4096) NOT NULL,
    enabled boolean NOT NULL,
    version bigint NOT NULL,
    creator_id varchar(50),
    creator varchar(25),
    create_time timestamp NOT NULL,
    updater_id varchar(50),
    updater varchar(25),
    update_time timestamp
);
COMMENT ON TABLE ont_llm_provider IS '大语言模型提供商';
COMMENT ON COLUMN ont_llm_provider.id IS '提供商标识';
COMMENT ON COLUMN ont_llm_provider.name IS '显示名称';
COMMENT ON COLUMN ont_llm_provider.preset IS '注册时选用的服务商模板，自定义模式为空';
COMMENT ON COLUMN ont_llm_provider.endpoint IS '模型服务完整请求地址，不含认证参数';
COMMENT ON COLUMN ont_llm_provider.encrypted_api_key IS '绑定提供商和地址的 API 密钥密文';
COMMENT ON COLUMN ont_llm_provider.models IS '逗号分隔的模型标识';
COMMENT ON COLUMN ont_llm_provider.enabled IS '是否启用';
COMMENT ON COLUMN ont_llm_provider.version IS '注册配置版本';
COMMENT ON COLUMN ont_llm_provider.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_llm_provider.creator IS '创建人';
COMMENT ON COLUMN ont_llm_provider.create_time IS '创建时间';
COMMENT ON COLUMN ont_llm_provider.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_llm_provider.updater IS '更新人';
COMMENT ON COLUMN ont_llm_provider.update_time IS '更新时间';
