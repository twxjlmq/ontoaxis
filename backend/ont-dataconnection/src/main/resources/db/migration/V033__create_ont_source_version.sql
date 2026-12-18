CREATE TABLE ont_source_version (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id) ON DELETE CASCADE,
    endpoint_id varchar(50) REFERENCES ont_api_endpoint(id) ON DELETE CASCADE,
    source_version bigint NOT NULL,
    generation bigint NOT NULL,
    version_number bigint NOT NULL,
    content_type varchar(64) NOT NULL,
    content bytea NOT NULL,
    size_bytes integer NOT NULL CHECK (size_bytes BETWEEN 1 AND 4194304 AND size_bytes=octet_length(content)),
    record_count integer NOT NULL CHECK (record_count BETWEEN 0 AND 10000),
    sha256 varchar(64) NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    created_at timestamptz NOT NULL,
    actor varchar(512) NOT NULL,
    restored_from bigint NOT NULL,
    UNIQUE NULLS NOT DISTINCT (source_id,endpoint_id,version_number)
);
COMMENT ON TABLE ont_source_version IS '接口和在线文档的成功内容版本，每项保留最近二十次变更';
COMMENT ON COLUMN ont_source_version.id IS '不可变版本标识';
COMMENT ON COLUMN ont_source_version.source_id IS '归属数据源';
COMMENT ON COLUMN ont_source_version.endpoint_id IS '所属接口，在线文档为空';
COMMENT ON COLUMN ont_source_version.source_version IS '同步时的来源版本，换绑后旧版本不可读';
COMMENT ON COLUMN ont_source_version.generation IS '接口请求和提取规则所属代次，文档固定为零';
COMMENT ON COLUMN ont_source_version.version_number IS '条目内递增版本号';
COMMENT ON COLUMN ont_source_version.content_type IS '已校验的文档类型或 JSON';
COMMENT ON COLUMN ont_source_version.content IS '在线文档原文或提取结果的 UTF-8 编码';
COMMENT ON COLUMN ont_source_version.size_bytes IS '结果字节数';
COMMENT ON COLUMN ont_source_version.record_count IS '接口记录数量，文档为零';
COMMENT ON COLUMN ont_source_version.sha256 IS '内容摘要，用于识别相邻重复内容';
COMMENT ON COLUMN ont_source_version.created_at IS '创建或恢复版本的时间';
COMMENT ON COLUMN ont_source_version.actor IS '创建版本的操作人';
COMMENT ON COLUMN ont_source_version.restored_from IS '从历史恢复的版本号，直接同步为零';
COMMENT ON COLUMN ont_source_version.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_source_version.creator IS '创建人';
COMMENT ON COLUMN ont_source_version.create_time IS '创建时间';
