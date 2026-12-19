CREATE TABLE ont_aip_eval_suite_run (
    id uuid PRIMARY KEY,
    suite_id uuid NOT NULL REFERENCES ont_aip_eval_suite(id),
    version bigint NOT NULL CHECK (version > 0),
    started_at timestamptz NOT NULL,
    results jsonb NOT NULL CHECK (jsonb_typeof(results)='array' AND jsonb_array_length(results) BETWEEN 1 AND 24),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_aip_eval_suite_run_recent ON ont_aip_eval_suite_run(suite_id,started_at DESC,id DESC);
COMMENT ON TABLE ont_aip_eval_suite_run IS '多目标评估历史';
COMMENT ON COLUMN ont_aip_eval_suite_run.id IS '运行标识';
COMMENT ON COLUMN ont_aip_eval_suite_run.suite_id IS '关联评估套件';
COMMENT ON COLUMN ont_aip_eval_suite_run.version IS '执行时的修订号';
COMMENT ON COLUMN ont_aip_eval_suite_run.started_at IS '开始时间';
COMMENT ON COLUMN ont_aip_eval_suite_run.results IS '各次执行的目标版本、独立指标与变更摘要';
COMMENT ON COLUMN ont_aip_eval_suite_run.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_eval_suite_run.creator IS '创建人';
COMMENT ON COLUMN ont_aip_eval_suite_run.create_time IS '创建时间';
