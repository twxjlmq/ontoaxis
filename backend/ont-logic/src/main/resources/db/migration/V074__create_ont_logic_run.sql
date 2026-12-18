CREATE TABLE ont_logic_run (
    id uuid PRIMARY KEY,
    function_id uuid NOT NULL REFERENCES ont_logic_function(id),
    version bigint NOT NULL CHECK (version > 0),
    release_no bigint NOT NULL CHECK (release_no >= 0),
    mode varchar(12) NOT NULL CHECK (mode IN ('EXECUTE','PREVIEW','TEST')),
    caller varchar(20) NOT NULL,
    policy_version varchar(80) NOT NULL,
    status varchar(12) NOT NULL CHECK (status IN ('SUCCEEDED','FAILED','TIMED_OUT')),
    message varchar(256) NOT NULL,
    elapsed_us bigint NOT NULL CHECK (elapsed_us >= 0),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    CHECK ((mode = 'EXECUTE') = (release_no > 0))
);
CREATE INDEX ont_logic_run_history ON ont_logic_run(function_id,create_time DESC,id);
COMMENT ON TABLE ont_logic_run IS '函数运行摘要，不保存业务输入、输出或完整异常';
COMMENT ON COLUMN ont_logic_run.id IS '运行标识';
COMMENT ON COLUMN ont_logic_run.function_id IS '所属函数';
COMMENT ON COLUMN ont_logic_run.version IS '草稿基线版本';
COMMENT ON COLUMN ont_logic_run.release_no IS '发布版本，试算与测试为零';
COMMENT ON COLUMN ont_logic_run.mode IS '执行、试算或测试';
COMMENT ON COLUMN ont_logic_run.caller IS '服务端确定的调用入口';
COMMENT ON COLUMN ont_logic_run.policy_version IS '运行时的有效授权策略指纹';
COMMENT ON COLUMN ont_logic_run.status IS '运行结论';
COMMENT ON COLUMN ont_logic_run.message IS '受控的结果或错误摘要';
COMMENT ON COLUMN ont_logic_run.elapsed_us IS '计算及校验耗时（微秒）';
COMMENT ON COLUMN ont_logic_run.creator_id IS '执行主体标识';
COMMENT ON COLUMN ont_logic_run.creator IS '执行人';
COMMENT ON COLUMN ont_logic_run.create_time IS '记录时间';
