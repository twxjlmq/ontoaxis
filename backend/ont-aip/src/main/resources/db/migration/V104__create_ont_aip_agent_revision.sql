CREATE TABLE ont_aip_agent_revision (
    agent_id uuid NOT NULL REFERENCES ont_aip_agent(id),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL CHECK(jsonb_typeof(definition) = 'object'),
    note varchar(500) NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    publisher_id varchar(255),
    publisher varchar(25),
    PRIMARY KEY(agent_id,version),
    CHECK ((published_at IS NULL) = (publisher_id IS NULL))
);
COMMENT ON TABLE ont_aip_agent_revision IS '个人助手每次保存的固定配置与首次发布事实';
COMMENT ON COLUMN ont_aip_agent_revision.agent_id IS '所属助手';
COMMENT ON COLUMN ont_aip_agent_revision.version IS '从一开始的修订号，发布后也作为正式版本号';
COMMENT ON COLUMN ont_aip_agent_revision.definition IS '指令与模型、工具及变量引用，不含模型凭据';
COMMENT ON COLUMN ont_aip_agent_revision.note IS '保存说明，未填写为空字符串';
COMMENT ON COLUMN ont_aip_agent_revision.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_agent_revision.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_agent_revision.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_agent_revision.published_at IS '发布时刻，未发布为空';
COMMENT ON COLUMN ont_aip_agent_revision.publisher_id IS '发布人标识，未发布为空';
COMMENT ON COLUMN ont_aip_agent_revision.publisher IS '发布人名称，未发布或名称不可用时为空';
