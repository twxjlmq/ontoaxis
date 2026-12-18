CREATE TABLE ont_dataset_run (
    id uuid PRIMARY KEY,
    manifest_id uuid NOT NULL,
    revision bigint NOT NULL,
    purpose varchar(16) NOT NULL,
    status varchar(20) NOT NULL,
    scope varchar(512) NOT NULL,
    parameter_digest varchar(64) NOT NULL,
    retry_of uuid REFERENCES ont_dataset_run(id),
    started_at timestamptz NOT NULL DEFAULT now(),
    ended_at timestamptz,
    row_count integer NOT NULL DEFAULT 0,
    truncated boolean NOT NULL DEFAULT false,
    report varchar(2000) NOT NULL DEFAULT '',
    creator_id varchar(255),
    creator varchar(25),
    create_time timestamptz GENERATED ALWAYS AS (started_at) STORED,
    FOREIGN KEY (manifest_id,revision) REFERENCES ont_dataset_definition(manifest_id,revision)
);
CREATE INDEX ont_dataset_runs ON ont_dataset_run(manifest_id,started_at DESC,id);
COMMENT ON TABLE ont_dataset_run IS '数据集有界读取记录，不存储业务行';
COMMENT ON COLUMN ont_dataset_run.id IS '读取记录标识';
COMMENT ON COLUMN ont_dataset_run.manifest_id IS '数据集标识';
COMMENT ON COLUMN ont_dataset_run.revision IS '执行定义版本';
COMMENT ON COLUMN ont_dataset_run.purpose IS '读取用途';
COMMENT ON COLUMN ont_dataset_run.status IS '运行状态';
COMMENT ON COLUMN ont_dataset_run.scope IS '筛选字段和行数上限，不含筛选值';
COMMENT ON COLUMN ont_dataset_run.parameter_digest IS '用于原条件重试比对的参数摘要';
COMMENT ON COLUMN ont_dataset_run.retry_of IS '重试来源运行';
COMMENT ON COLUMN ont_dataset_run.started_at IS '读取开始时间';
COMMENT ON COLUMN ont_dataset_run.ended_at IS '结束时间';
COMMENT ON COLUMN ont_dataset_run.row_count IS '本次返回行数';
COMMENT ON COLUMN ont_dataset_run.truncated IS '是否截断';
COMMENT ON COLUMN ont_dataset_run.report IS '质量计数或受控错误码，不含业务行';
COMMENT ON COLUMN ont_dataset_run.creator_id IS '创建人身份标识';
COMMENT ON COLUMN ont_dataset_run.creator IS '创建人名称';
COMMENT ON COLUMN ont_dataset_run.create_time IS '创建时间';
