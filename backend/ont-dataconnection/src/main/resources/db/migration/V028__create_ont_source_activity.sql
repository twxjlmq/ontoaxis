CREATE TABLE ont_source_activity (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id),
    category varchar(16) NOT NULL CHECK (category IN ('CHANGE','HEALTH','TABLE')),
    action varchar(64) NOT NULL,
    actor varchar(512) NOT NULL,
    detail varchar(1024) NOT NULL,
    success boolean NOT NULL,
    elapsed_ms bigint NOT NULL,
    source_version bigint NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    occurred_at timestamptz NOT NULL
);
CREATE INDEX ont_source_activity_page ON ont_source_activity(source_id, category, occurred_at DESC, id DESC);
COMMENT ON TABLE ont_source_activity IS '数据源操作与连接检查历史';
COMMENT ON COLUMN ont_source_activity.id IS '记录标识';
COMMENT ON COLUMN ont_source_activity.source_id IS '数据源标识';
COMMENT ON COLUMN ont_source_activity.category IS '来源变更、健康检查或原始表变更';
COMMENT ON COLUMN ont_source_activity.action IS '操作名称';
COMMENT ON COLUMN ont_source_activity.actor IS '操作人';
COMMENT ON COLUMN ont_source_activity.detail IS '操作摘要或受控失败分类';
COMMENT ON COLUMN ont_source_activity.success IS '是否成功';
COMMENT ON COLUMN ont_source_activity.elapsed_ms IS '检查耗时（毫秒）';
COMMENT ON COLUMN ont_source_activity.source_version IS '操作对应的数据源版本';
COMMENT ON COLUMN ont_source_activity.occurred_at IS '发生时间';
COMMENT ON COLUMN ont_source_activity.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_source_activity.creator IS '创建人';
COMMENT ON COLUMN ont_source_activity.create_time IS '创建时间';
