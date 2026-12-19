CREATE TABLE ont_aip_agent_run (
    agent_id uuid NOT NULL REFERENCES ont_aip_agent(id),
    request_id uuid NOT NULL,
    session_id uuid NOT NULL,
    release_no bigint NOT NULL CHECK (release_no>=0),
    status varchar(16) NOT NULL DEFAULT 'RUNNING' CHECK (status IN ('RUNNING','SUCCEEDED','FAILED')),
    elapsed_ms bigint NOT NULL DEFAULT 0 CHECK (elapsed_ms>=0),
    steps jsonb NOT NULL DEFAULT '[]'::jsonb CHECK (jsonb_typeof(steps)='array'),
    helpful boolean,
    action_id uuid,
    action_version bigint CHECK (action_version>0),
    chat_id uuid,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY(agent_id,request_id),
    CHECK ((action_id IS NULL) = (action_version IS NULL)),
    CHECK (chat_id IS NULL OR action_id IS NOT NULL),
    CHECK ((release_no>0 AND status='SUCCEEDED') OR (helpful IS NULL AND action_id IS NULL))
);
CREATE INDEX ont_aip_agent_run_recent ON ont_aip_agent_run(agent_id,create_time DESC,request_id);
COMMENT ON TABLE ont_aip_agent_run IS '助手调用状态与本人反馈，不保存输入、回复正文或工具参数';
COMMENT ON COLUMN ont_aip_agent_run.agent_id IS '助手标识，随助手校验本人归属';
COMMENT ON COLUMN ont_aip_agent_run.request_id IS '同一助手下单次请求的唯一标识';
COMMENT ON COLUMN ont_aip_agent_run.session_id IS '会话分组标识，仅用于监控统计';
COMMENT ON COLUMN ont_aip_agent_run.release_no IS '固定发布版本，零为编辑器试聊';
COMMENT ON COLUMN ont_aip_agent_run.status IS '运行状态，执行中、已成功或已失败';
COMMENT ON COLUMN ont_aip_agent_run.elapsed_ms IS '运行耗时毫秒，执行中为零';
COMMENT ON COLUMN ont_aip_agent_run.steps IS '最小步骤摘要，限类别、名称和耗时';
COMMENT ON COLUMN ont_aip_agent_run.helpful IS '用户对正式答复的反馈，空为未提交';
COMMENT ON COLUMN ont_aip_agent_run.action_id IS '建议动作标识，试聊或无建议时为空';
COMMENT ON COLUMN ont_aip_agent_run.action_version IS '建议动作版本，无建议时为空';
COMMENT ON COLUMN ont_aip_agent_run.chat_id IS '转入的本人会话标识，删除会话后不自动重建';
COMMENT ON COLUMN ont_aip_agent_run.creator_id IS '运行发起人标识';
COMMENT ON COLUMN ont_aip_agent_run.creator IS '运行发起人名称';
COMMENT ON COLUMN ont_aip_agent_run.create_time IS '请求受理时间';
COMMENT ON COLUMN ont_aip_agent_run.updater_id IS '最近更新人标识';
COMMENT ON COLUMN ont_aip_agent_run.updater IS '最近更新人名称';
COMMENT ON COLUMN ont_aip_agent_run.update_time IS '最近更新或反馈时间';
