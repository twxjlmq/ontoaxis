CREATE TABLE ont_aip_logic_eval_run (
    id uuid PRIMARY KEY,
    logic_id uuid NOT NULL REFERENCES ont_aip_logic_eval(logic_id) ON DELETE CASCADE,
    version bigint NOT NULL CHECK (version > 0),
    release_no bigint NOT NULL CHECK (release_no > 0),
    started_at timestamptz NOT NULL,
    price_per_call numeric NOT NULL CHECK (price_per_call >= 0),
    results jsonb NOT NULL CHECK (jsonb_typeof(results) = 'array' AND jsonb_array_length(results) BETWEEN 1 AND 24),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (logic_id, release_no) REFERENCES ont_aip_logic_revision(logic_id, version)
);
CREATE INDEX ont_aip_logic_eval_recent ON ont_aip_logic_eval_run(logic_id,started_at DESC,id DESC);
COMMENT ON TABLE ont_aip_logic_eval_run IS '个人AI 函数历次评估的度量和检查状态';
COMMENT ON COLUMN ont_aip_logic_eval_run.id IS '评估执行标识';
COMMENT ON COLUMN ont_aip_logic_eval_run.logic_id IS '评估集所属AI 函数标识';
COMMENT ON COLUMN ont_aip_logic_eval_run.version IS '执行使用的评估集版本';
COMMENT ON COLUMN ont_aip_logic_eval_run.release_no IS '执行使用的正式AI 函数版本';
COMMENT ON COLUMN ont_aip_logic_eval_run.started_at IS '本次评估开始时间';
COMMENT ON COLUMN ont_aip_logic_eval_run.price_per_call IS '用户提供的单次模型调用估算单价，不代表实际账单';
COMMENT ON COLUMN ont_aip_logic_eval_run.results IS '按用例顺序记录的度量与状态，不含问题、回答或参数';
COMMENT ON COLUMN ont_aip_logic_eval_run.creator_id IS '运行发起人标识';
COMMENT ON COLUMN ont_aip_logic_eval_run.creator IS '运行发起人名称';
COMMENT ON COLUMN ont_aip_logic_eval_run.create_time IS '运行结果写入时间';
