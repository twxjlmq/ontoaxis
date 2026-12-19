CREATE TABLE ont_aip_agent_eval (
    agent_id uuid PRIMARY KEY REFERENCES ont_aip_agent(id),
    version bigint NOT NULL CHECK (version > 0),
    name varchar(255) NOT NULL CHECK (length(trim(name)) > 0),
    cases jsonb NOT NULL CHECK (jsonb_typeof(cases) = 'array' AND jsonb_array_length(cases) BETWEEN 1 AND 8),
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    updater_id varchar(255) NOT NULL,
    updater varchar(25),
    update_time timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE ont_aip_agent_eval IS '个人助手当前评估集，访问范围继承所属助手';
COMMENT ON COLUMN ont_aip_agent_eval.agent_id IS '所属助手标识，每个助手仅一个评估集';
COMMENT ON COLUMN ont_aip_agent_eval.version IS '评估集版本，保存时递增，与助手发布号独立';
COMMENT ON COLUMN ont_aip_agent_eval.name IS '评估集名称';
COMMENT ON COLUMN ont_aip_agent_eval.cases IS '有序测试问题及预期文本、工具和引用条件';
COMMENT ON COLUMN ont_aip_agent_eval.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_agent_eval.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_agent_eval.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_agent_eval.updater_id IS '最近修改人标识';
COMMENT ON COLUMN ont_aip_agent_eval.updater IS '最近修改人名称';
COMMENT ON COLUMN ont_aip_agent_eval.update_time IS '最近修改时间';
