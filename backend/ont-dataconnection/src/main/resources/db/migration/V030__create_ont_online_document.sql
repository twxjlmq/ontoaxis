CREATE TABLE ont_online_document (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL UNIQUE REFERENCES ont_data_source(id),
    source_version bigint NOT NULL,
    content_type varchar(64) NOT NULL CHECK (content_type IN ('text/plain','text/markdown','text/csv','application/pdf')),
    content bytea NOT NULL CHECK (octet_length(content) BETWEEN 1 AND 4194304),
    sha256 varchar(64) NOT NULL,
    fetched_at timestamptz NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL
);
COMMENT ON TABLE ont_online_document IS '每个在线文档来源的最新成功预览快照，不作为构建输入批次';
COMMENT ON COLUMN ont_online_document.id IS '快照标识';
COMMENT ON COLUMN ont_online_document.source_id IS '所属数据源';
COMMENT ON COLUMN ont_online_document.source_version IS '同步时的来源配置版本';
COMMENT ON COLUMN ont_online_document.content_type IS '校验后的内容类型';
COMMENT ON COLUMN ont_online_document.content IS '最近成功同步的内容，最多 4 MiB';
COMMENT ON COLUMN ont_online_document.sha256 IS '内容 SHA-256';
COMMENT ON COLUMN ont_online_document.fetched_at IS '成功读取时间';
COMMENT ON COLUMN ont_online_document.version IS '快照乐观锁版本';
COMMENT ON COLUMN ont_online_document.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_online_document.creator IS '创建人';
COMMENT ON COLUMN ont_online_document.create_time IS '创建时间';
COMMENT ON COLUMN ont_online_document.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_online_document.updater IS '修改人';
COMMENT ON COLUMN ont_online_document.update_time IS '最近修改时间';
