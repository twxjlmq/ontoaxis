CREATE TABLE ont_aip_confirmation (
    request_id uuid PRIMARY KEY,
    chat_id uuid NOT NULL REFERENCES ont_aip_chat(id) ON DELETE CASCADE,
    chat_version bigint NOT NULL CHECK (chat_version > 0),
    action_id uuid NOT NULL,
    action_version bigint NOT NULL CHECK (action_version > 0),
    evidence jsonb NOT NULL CHECK (jsonb_typeof(evidence)='array'),
    digest varchar(64) NOT NULL CHECK (length(digest)=64),
    expires_at timestamptz NOT NULL,
    confirmed_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_aip_confirmation_expiry ON ont_aip_confirmation(expires_at) WHERE confirmed_at IS NULL;
CREATE INDEX ont_aip_confirmation_chat ON ont_aip_confirmation(chat_id, chat_version);
COMMENT ON TABLE ont_aip_confirmation IS '智能助手动作预检及用户确认凭据';
COMMENT ON COLUMN ont_aip_confirmation.request_id IS '动作幂等请求标识，关联动作执行或待审记录';
COMMENT ON COLUMN ont_aip_confirmation.chat_id IS '预检所属个人会话';
COMMENT ON COLUMN ont_aip_confirmation.chat_version IS '预检时的会话版本';
COMMENT ON COLUMN ont_aip_confirmation.action_id IS '预检动作标识';
COMMENT ON COLUMN ont_aip_confirmation.action_version IS '预检动作版本';
COMMENT ON COLUMN ont_aip_confirmation.evidence IS '依据的知识标识及发布版本，不含正文';
COMMENT ON COLUMN ont_aip_confirmation.digest IS '确认凭证、原始请求与知识引用的 SHA-256 摘要';
COMMENT ON COLUMN ont_aip_confirmation.expires_at IS '确认期限';
COMMENT ON COLUMN ont_aip_confirmation.confirmed_at IS '首次确认时间，不代表动作已执行成功';
COMMENT ON COLUMN ont_aip_confirmation.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_confirmation.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_confirmation.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_confirmation.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_aip_confirmation.updater IS '更新人名称';
COMMENT ON COLUMN ont_aip_confirmation.update_time IS '更新时间';
