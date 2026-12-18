CREATE TABLE ont_api_endpoint (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id),
    name varchar(80) NOT NULL,
    method varchar(8) NOT NULL CHECK (method IN ('GET','POST')),
    path varchar(512) NOT NULL,
    rules jsonb NOT NULL,
    enabled boolean NOT NULL,
    updated_at timestamptz NOT NULL,
    config_updater varchar(255) NOT NULL,
    history_generation bigint NOT NULL DEFAULT 0,
    config_version bigint NOT NULL,
    record_count integer NOT NULL CHECK (record_count BETWEEN 0 AND 10000),
    synced_at timestamptz,
    snapshot text CHECK (octet_length(snapshot) <= 4194304),
    snapshot_source_version bigint,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    UNIQUE (source_id, name)
);
COMMENT ON TABLE ont_api_endpoint IS 'REST 来源的接口配置和最近一次成功提取的结果';
COMMENT ON COLUMN ont_api_endpoint.id IS '接口标识';
COMMENT ON COLUMN ont_api_endpoint.source_id IS '所属数据源';
COMMENT ON COLUMN ont_api_endpoint.name IS '接口名称';
COMMENT ON COLUMN ont_api_endpoint.method IS '请求方法';
COMMENT ON COLUMN ont_api_endpoint.path IS '来源下的相对路径';
COMMENT ON COLUMN ont_api_endpoint.rules IS '非敏感请求参数及提取规则';
COMMENT ON COLUMN ont_api_endpoint.enabled IS '是否可调用';
COMMENT ON COLUMN ont_api_endpoint.updated_at IS '配置修改时间';
COMMENT ON COLUMN ont_api_endpoint.config_updater IS '配置修改人';
COMMENT ON COLUMN ont_api_endpoint.config_version IS '配置版本，定时同步按此版本核验';
COMMENT ON COLUMN ont_api_endpoint.record_count IS '最近提取记录数';
COMMENT ON COLUMN ont_api_endpoint.synced_at IS '上次成功同步时间';
COMMENT ON COLUMN ont_api_endpoint.snapshot IS '提取结果 JSON，非正式发布批次';
COMMENT ON COLUMN ont_api_endpoint.snapshot_source_version IS '提取时的数据源版本';
COMMENT ON COLUMN ont_api_endpoint.version IS '乐观锁版本';
COMMENT ON COLUMN ont_api_endpoint.history_generation IS '接口请求或提取规则变更时递增，名称和启停变更不切断历史';
COMMENT ON COLUMN ont_api_endpoint.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_api_endpoint.creator IS '创建人';
COMMENT ON COLUMN ont_api_endpoint.create_time IS '创建时间';
COMMENT ON COLUMN ont_api_endpoint.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_api_endpoint.updater IS '修改人';
COMMENT ON COLUMN ont_api_endpoint.update_time IS '最近修改时间';
