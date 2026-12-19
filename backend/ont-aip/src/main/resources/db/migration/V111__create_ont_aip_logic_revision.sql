CREATE TABLE ont_aip_logic_revision (
    logic_id uuid NOT NULL REFERENCES ont_aip_logic(id),
    version bigint NOT NULL CHECK (version > 0),
    definition jsonb NOT NULL CHECK(jsonb_typeof(definition) = 'object'),
    note varchar(200) NOT NULL,
    creator_id varchar(255) NOT NULL,
    creator varchar(25),
    create_time timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    publisher_id varchar(255),
    publisher varchar(25),
    PRIMARY KEY(logic_id,version),
    CHECK ((published_at IS NULL) = (publisher_id IS NULL))
);
COMMENT ON TABLE ont_aip_logic_revision IS '个人 AI 函数每次保存的固定配置与首次发布事实';
COMMENT ON COLUMN ont_aip_logic_revision.logic_id IS '所属 AI 函数';
COMMENT ON COLUMN ont_aip_logic_revision.version IS '从一开始的修订号，发布后也作为正式版本号';
COMMENT ON COLUMN ont_aip_logic_revision.definition IS '输入、步骤、固定资源版本和输出，不含模型凭据';
COMMENT ON COLUMN ont_aip_logic_revision.note IS '保存说明，未填写为空字符串';
COMMENT ON COLUMN ont_aip_logic_revision.creator_id IS '创建人标识';
COMMENT ON COLUMN ont_aip_logic_revision.creator IS '创建人名称';
COMMENT ON COLUMN ont_aip_logic_revision.create_time IS '创建时间';
COMMENT ON COLUMN ont_aip_logic_revision.published_at IS '发布时刻，未发布为空';
COMMENT ON COLUMN ont_aip_logic_revision.publisher_id IS '发布人标识，未发布为空';
COMMENT ON COLUMN ont_aip_logic_revision.publisher IS '发布人名称，未发布或名称不可用时为空';
