CREATE TABLE ont_aip_execution_span (
    id uuid PRIMARY KEY,
    trace_id uuid NOT NULL,
    parent_id uuid,
    issuer text NOT NULL,
    kind varchar(24) NOT NULL,
    resource_id varchar(128) NOT NULL,
    release_no bigint NOT NULL,
    request_id varchar(128) NOT NULL,
    model varchar(256) NOT NULL,
    elapsed_ms bigint,
    error_code varchar(128) NOT NULL DEFAULT '',
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT clock_timestamp(),
    updater_id varchar(255),
    updater varchar(25),
    update_time timestamptz
);
COMMENT ON TABLE ont_aip_execution_span IS '跨模块实际执行轨迹，按执行人和资源重新授权';
COMMENT ON COLUMN ont_aip_execution_span.id IS '执行段标识';
COMMENT ON COLUMN ont_aip_execution_span.trace_id IS '链路标识';
COMMENT ON COLUMN ont_aip_execution_span.parent_id IS '上游执行段';
COMMENT ON COLUMN ont_aip_execution_span.issuer IS '身份签发方';
COMMENT ON COLUMN ont_aip_execution_span.kind IS '执行类型';
COMMENT ON COLUMN ont_aip_execution_span.resource_id IS '资源标识';
COMMENT ON COLUMN ont_aip_execution_span.release_no IS '执行版本';
COMMENT ON COLUMN ont_aip_execution_span.request_id IS '业务请求标识';
COMMENT ON COLUMN ont_aip_execution_span.model IS '直接模型请求名称';
COMMENT ON COLUMN ont_aip_execution_span.elapsed_ms IS '结束后的耗时毫秒';
COMMENT ON COLUMN ont_aip_execution_span.error_code IS '受控错误码';
COMMENT ON COLUMN ont_aip_execution_span.creator_id IS '执行人主体';
COMMENT ON COLUMN ont_aip_execution_span.creator IS '执行人名称';
COMMENT ON COLUMN ont_aip_execution_span.create_time IS '开始时间';
COMMENT ON COLUMN ont_aip_execution_span.updater_id IS '更新人主体';
COMMENT ON COLUMN ont_aip_execution_span.updater IS '更新人名称';
COMMENT ON COLUMN ont_aip_execution_span.update_time IS '完成时间';

CREATE INDEX ont_aip_execution_recent ON ont_aip_execution_span(issuer,creator_id,create_time DESC);
CREATE INDEX ont_aip_execution_trace ON ont_aip_execution_span(trace_id,create_time,id);
CREATE INDEX ont_aip_execution_request ON ont_aip_execution_span(issuer,creator_id,kind,resource_id,request_id,create_time);
