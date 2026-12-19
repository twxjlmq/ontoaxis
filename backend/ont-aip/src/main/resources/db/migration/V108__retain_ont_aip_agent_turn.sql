ALTER TABLE ont_aip_agent_run
    ADD COLUMN keep_history boolean NOT NULL DEFAULT false,
    ADD COLUMN retained_question varchar(2000),
    ADD COLUMN retained_answer varchar(8192),
    ADD CONSTRAINT ont_aip_agent_run_retention CHECK (
        (NOT keep_history OR release_no > 0) AND
        ((retained_question IS NULL AND retained_answer IS NULL) OR
            (keep_history AND status='SUCCEEDED' AND action_id IS NULL
                AND retained_question IS NOT NULL AND retained_answer IS NOT NULL))
    );
CREATE INDEX ont_aip_agent_run_session ON ont_aip_agent_run(agent_id,release_no,session_id,create_time DESC,request_id)
    WHERE release_no>0;
COMMENT ON TABLE ont_aip_agent_run IS '助手调用状态、反馈及用户单次明确选择保留的正式问答';
COMMENT ON COLUMN ont_aip_agent_run.keep_history IS '本次正式问答允许保存，清除后在途请求亦不得回填';
COMMENT ON COLUMN ont_aip_agent_run.retained_question IS '本人选择保留的本轮问题，其他情况为空';
COMMENT ON COLUMN ont_aip_agent_run.retained_answer IS '本轮正式答复，默认不保留，不含工具和应用变量';
