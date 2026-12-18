CREATE TABLE ont_source_sync_plan (
    id varchar(50) PRIMARY KEY,
    source_id varchar(50) NOT NULL REFERENCES ont_data_source(id) ON DELETE CASCADE,
    endpoint_id varchar(50) REFERENCES ont_api_endpoint(id) ON DELETE CASCADE,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    source_version bigint NOT NULL,
    endpoint_version bigint NOT NULL,
    interval_minutes integer NOT NULL CHECK (interval_minutes BETWEEN 5 AND 43200),
    enabled boolean NOT NULL,
    next_run timestamptz,
    last_run timestamptz,
    outcome varchar(120) NOT NULL,
    creator_id varchar(50),
    creator varchar(255),
    create_time timestamp,
    updater_id varchar(50),
    updater varchar(255),
    update_time timestamp,
    version bigint NOT NULL,
    UNIQUE NULLS NOT DISTINCT (source_id,endpoint_id)
);
CREATE INDEX ont_source_sync_due ON ont_source_sync_plan(next_run,id) WHERE enabled;
COMMENT ON TABLE ont_source_sync_plan IS '在线文档及只读接口的定时同步设置';
COMMENT ON COLUMN ont_source_sync_plan.id IS '同步计划标识';
COMMENT ON COLUMN ont_source_sync_plan.source_id IS '限定来源';
COMMENT ON COLUMN ont_source_sync_plan.endpoint_id IS 'GET 接口标识，在线文档为空';
COMMENT ON COLUMN ont_source_sync_plan.issuer IS '设置计划的身份签发者';
COMMENT ON COLUMN ont_source_sync_plan.subject IS '设置计划的负责人';
COMMENT ON COLUMN ont_source_sync_plan.source_version IS '预期来源版本';
COMMENT ON COLUMN ont_source_sync_plan.endpoint_version IS '预期接口配置版本，文档为零';
COMMENT ON COLUMN ont_source_sync_plan.interval_minutes IS '同步间隔分钟数';
COMMENT ON COLUMN ont_source_sync_plan.enabled IS '是否定时执行';
COMMENT ON COLUMN ont_source_sync_plan.next_run IS '下一次可领取时间';
COMMENT ON COLUMN ont_source_sync_plan.last_run IS '最近领取时间';
COMMENT ON COLUMN ont_source_sync_plan.outcome IS '最近一次执行的受控状态';
COMMENT ON COLUMN ont_source_sync_plan.version IS '计划版本，防止旧执行覆盖新计划';
COMMENT ON COLUMN ont_source_sync_plan.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_source_sync_plan.creator IS '创建人';
COMMENT ON COLUMN ont_source_sync_plan.create_time IS '创建时间';
COMMENT ON COLUMN ont_source_sync_plan.updater_id IS '修改人标识';
COMMENT ON COLUMN ont_source_sync_plan.updater IS '修改人';
COMMENT ON COLUMN ont_source_sync_plan.update_time IS '最近修改时间';
