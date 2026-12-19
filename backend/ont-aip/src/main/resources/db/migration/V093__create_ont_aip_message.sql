CREATE TABLE ont_aip_message (
    id uuid PRIMARY KEY,
    chat_id uuid NOT NULL REFERENCES ont_aip_chat(id) ON DELETE CASCADE,
    turn_no bigint NOT NULL CHECK (turn_no BETWEEN 1 AND 50),
    question varchar(2000) NOT NULL,
    answer varchar(8192) NOT NULL,
    evidence jsonb NOT NULL,
    provider_id varchar(64) NOT NULL,
    provider_version bigint NOT NULL,
    model varchar(128) NOT NULL,
    prompt_version integer NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    UNIQUE (chat_id,turn_no)
);
COMMENT ON TABLE ont_aip_message IS '本人会话的历史问答与依据';
COMMENT ON COLUMN ont_aip_message.id IS '消息标识';
COMMENT ON COLUMN ont_aip_message.chat_id IS '所属会话标识';
COMMENT ON COLUMN ont_aip_message.turn_no IS '轮次';
COMMENT ON COLUMN ont_aip_message.question IS '本轮问题';
COMMENT ON COLUMN ont_aip_message.answer IS '模型回复，检索模式根据引用重建';
COMMENT ON COLUMN ont_aip_message.evidence IS '授权知识标识及固定的发布序号';
COMMENT ON COLUMN ont_aip_message.provider_id IS '注册提供商标识，空串表示本地检索';
COMMENT ON COLUMN ont_aip_message.provider_version IS '注册配置版本';
COMMENT ON COLUMN ont_aip_message.model IS '模型名称';
COMMENT ON COLUMN ont_aip_message.prompt_version IS '提示版本，本地检索为零';
COMMENT ON COLUMN ont_aip_message.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_message.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_message.create_time IS '创建时间';
