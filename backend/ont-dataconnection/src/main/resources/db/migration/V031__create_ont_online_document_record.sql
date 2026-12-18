CREATE TABLE ont_online_document_record (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id),
    source_version bigint NOT NULL,
    scheduled boolean NOT NULL,
    success boolean NOT NULL,
    changed boolean NOT NULL,
    content_type varchar(64) NOT NULL,
    size_bytes integer NOT NULL CHECK (size_bytes BETWEEN 0 AND 4194304),
    sha256 varchar(64) NOT NULL,
    message varchar(128) NOT NULL,
    actor varchar(512) NOT NULL,
    elapsed_ms bigint NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    synced_at timestamptz NOT NULL
);
CREATE INDEX ont_online_document_record_page ON ont_online_document_record(source_id, synced_at DESC, id DESC);
COMMENT ON TABLE ont_online_document_record IS '在线文档同步历史，仅保留摘要和受控结果';
COMMENT ON COLUMN ont_online_document_record.id IS '记录标识';
COMMENT ON COLUMN ont_online_document_record.source_id IS '所属数据源';
COMMENT ON COLUMN ont_online_document_record.source_version IS '来源配置版本';
COMMENT ON COLUMN ont_online_document_record.scheduled IS '是否定时触发';
COMMENT ON COLUMN ont_online_document_record.success IS '是否成功';
COMMENT ON COLUMN ont_online_document_record.changed IS '是否产生新版本内容';
COMMENT ON COLUMN ont_online_document_record.content_type IS '内容类型，失败时为空';
COMMENT ON COLUMN ont_online_document_record.size_bytes IS '文件字节数，失败时为零';
COMMENT ON COLUMN ont_online_document_record.sha256 IS '内容摘要，失败时为空';
COMMENT ON COLUMN ont_online_document_record.message IS '受控结果描述';
COMMENT ON COLUMN ont_online_document_record.actor IS '触发人';
COMMENT ON COLUMN ont_online_document_record.elapsed_ms IS '读取耗时（毫秒）';
COMMENT ON COLUMN ont_online_document_record.synced_at IS '记录时间';
COMMENT ON COLUMN ont_online_document_record.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_online_document_record.creator IS '创建人';
COMMENT ON COLUMN ont_online_document_record.create_time IS '创建时间';
