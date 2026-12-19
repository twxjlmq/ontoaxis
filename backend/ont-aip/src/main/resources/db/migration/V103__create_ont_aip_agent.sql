CREATE TABLE ont_aip_agent (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL,
    subject varchar(255) NOT NULL,
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    release_no bigint NOT NULL DEFAULT 0 CHECK (release_no BETWEEN 0 AND version),
    opened_at timestamptz,
    deleted_at timestamptz,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ont_aip_agent_owner ON ont_aip_agent(issuer,subject,update_time DESC,id) WHERE deleted_at IS NULL;
CREATE INDEX ont_aip_agent_recent ON ont_aip_agent(issuer,subject,opened_at DESC,id)
    WHERE deleted_at IS NULL AND opened_at IS NOT NULL;
COMMENT ON TABLE ont_aip_agent IS 'Chatbot Studio 个人助手与最新版本指针';
COMMENT ON COLUMN ont_aip_agent.id IS '助手标识';
COMMENT ON COLUMN ont_aip_agent.issuer IS '所属用户身份签发方';
COMMENT ON COLUMN ont_aip_agent.subject IS '所属用户主体标识';
COMMENT ON COLUMN ont_aip_agent.version IS '最新保存的修订号，更新时用于乐观锁校验';
COMMENT ON COLUMN ont_aip_agent.release_no IS '最新正式发布的修订号，未发布为零';
COMMENT ON COLUMN ont_aip_agent.opened_at IS '最近打开的时间，未打开为空，不影响编辑版本';
COMMENT ON COLUMN ont_aip_agent.deleted_at IS '删除时间，未删除为空';
COMMENT ON COLUMN ont_aip_agent.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_agent.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_agent.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_agent.updater_id IS '更新人标识';
COMMENT ON COLUMN ont_aip_agent.updater IS '更新人名称';
COMMENT ON COLUMN ont_aip_agent.update_time IS '更新时间';
