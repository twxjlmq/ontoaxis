CREATE TABLE ont_pipeline_run (
    id uuid PRIMARY KEY,
    flow_id uuid NOT NULL,
    release_no bigint NOT NULL,
    started_at timestamptz NOT NULL,
    finished_at timestamptz NOT NULL DEFAULT now(),
    row_count integer NOT NULL,
    outcome varchar(48) NOT NULL,
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz GENERATED ALWAYS AS (started_at) STORED,
    FOREIGN KEY(flow_id,release_no) REFERENCES ont_pipeline_release(flow_id,release_no)
);
CREATE INDEX ont_pipeline_run_version ON ont_pipeline_run(flow_id,release_no,started_at DESC);
COMMENT ON TABLE ont_pipeline_run IS '固定规则的按需执行记录，不含业务行';
COMMENT ON COLUMN ont_pipeline_run.id IS '运行标识';
COMMENT ON COLUMN ont_pipeline_run.flow_id IS '管道标识';
COMMENT ON COLUMN ont_pipeline_run.release_no IS '固定的规则版本';
COMMENT ON COLUMN ont_pipeline_run.started_at IS '读取开始时间';
COMMENT ON COLUMN ont_pipeline_run.finished_at IS '执行结束时间';
COMMENT ON COLUMN ont_pipeline_run.row_count IS '本次返回行数';
COMMENT ON COLUMN ont_pipeline_run.outcome IS '完成、截断或失败状态码';
COMMENT ON COLUMN ont_pipeline_run.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_pipeline_run.creator IS '创建人名称';
COMMENT ON COLUMN ont_pipeline_run.create_time IS '创建时间';
