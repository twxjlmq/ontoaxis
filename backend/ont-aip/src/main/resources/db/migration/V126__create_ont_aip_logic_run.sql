CREATE TABLE ont_aip_logic_run (
    logic_id uuid NOT NULL REFERENCES ont_aip_logic(id),
    request_id uuid NOT NULL,
    release_no bigint NOT NULL CHECK (release_no >= 0),
    status varchar(16) NOT NULL DEFAULT 'RUNNING' CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED')),
    expires_at timestamptz NOT NULL,
    elapsed_ms bigint NOT NULL DEFAULT 0 CHECK (elapsed_ms >= 0),
    error_code varchar(80) NOT NULL DEFAULT '',
    trace jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(trace) = 'array'),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (logic_id, request_id)
);
CREATE INDEX ont_aip_logic_run_history ON ont_aip_logic_run(logic_id, create_time DESC, request_id);
COMMENT ON TABLE ont_aip_logic_run IS 'AI 函数试跑和正式调用的节点级轨迹';
COMMENT ON COLUMN ont_aip_logic_run.logic_id IS '本人 AI 函数标识';
COMMENT ON COLUMN ont_aip_logic_run.request_id IS '本函数内唯一的请求标识';
COMMENT ON COLUMN ont_aip_logic_run.release_no IS '正式版本号，零表示试跑';
COMMENT ON COLUMN ont_aip_logic_run.status IS '运行状态，超过截止时间未结束按失败查询';
COMMENT ON COLUMN ont_aip_logic_run.expires_at IS '接受成功结果的截止时间';
COMMENT ON COLUMN ont_aip_logic_run.elapsed_ms IS '运行耗时毫秒';
COMMENT ON COLUMN ont_aip_logic_run.error_code IS '受控失败码，其他状态为空字符串';
COMMENT ON COLUMN ont_aip_logic_run.trace IS '按开始次序保留节点父子关系、耗时及安全摘要';
COMMENT ON COLUMN ont_aip_logic_run.creator_id IS '发起人标识';
COMMENT ON COLUMN ont_aip_logic_run.creator IS '发起人名称';
COMMENT ON COLUMN ont_aip_logic_run.create_time IS '开始时间';
COMMENT ON COLUMN ont_aip_logic_run.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_aip_logic_run.updater IS '更新人名称';
COMMENT ON COLUMN ont_aip_logic_run.update_time IS '最近状态更新时间';
